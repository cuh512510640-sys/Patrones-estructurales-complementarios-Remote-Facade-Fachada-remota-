package usuarios.fachada;

import usuarios.interno.Cuenta;
import usuarios.interno.ServicioCuentas;
import usuarios.interno.ServicioPermisos;
import usuarios.interno.ServicioSolicitudes;
import usuarios.interno.UsuarioNoEncontradoException;
import usuarios.red.FallaComunicacionException;
import usuarios.remoto.PerfilUsuarioDTO;
import usuarios.remoto.RespuestaRemota;
import usuarios.remoto.RespuestaRemota.Estado;
import usuarios.remoto.ServicioUsuariosRemoto;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;

/**
 * REMOTE FACADE.
 *
 * Implementa la interfaz remota de grano grueso. Por cada llamada del cliente:
 *  1. Coordina a los servicios internos de grano fino (cuentas, permisos, solicitudes).
 *  2. Junta los resultados en un solo DTO.
 *  3. Maneja los problemas de comunicación:
 *     - Tiempo límite por llamada interna (timeout).
 *     - Un reintento ante fallas temporales.
 *     - Cuentas es OBLIGATORIO: si falla → respuesta ERROR comprensible.
 *     - Permisos y solicitudes son SECUNDARIOS: si fallan → respuesta PARCIAL con avisos.
 *  4. Seguridad: al cliente solo le llegan mensajes GENÉRICOS; el detalle técnico
 *     (servidor, puerto, causa) queda en el registro interno del servidor.
 */
public class FachadaRemotaUsuarios implements ServicioUsuariosRemoto {

    private static final long TIEMPO_LIMITE_MS = 700;
    private static final int REINTENTOS = 1;
    private static final String AVISO_REINTENTO = "Hubo una falla temporal de comunicación; se reintentó automáticamente";

    private final ServicioCuentas cuentas;
    private final ServicioPermisos permisos;
    private final ServicioSolicitudes solicitudes;
    private final List<String> registroServidor = new ArrayList<>();
    private final ExecutorService ejecutor = Executors.newCachedThreadPool(r -> {
        Thread hilo = new Thread(r, "fachada-remota");
        hilo.setDaemon(true);
        return hilo;
    });

    public FachadaRemotaUsuarios(ServicioCuentas cuentas, ServicioPermisos permisos, ServicioSolicitudes solicitudes) {
        this.cuentas = cuentas;
        this.permisos = permisos;
        this.solicitudes = solicitudes;
    }

    @Override
    public RespuestaRemota<PerfilUsuarioDTO> obtenerPerfilCompleto(String idUsuario) {
        long inicio = System.currentTimeMillis();
        List<String> avisos = new ArrayList<>();

        if (idUsuario == null || idUsuario.isBlank()) {
            return error("Debe indicar el id del usuario", avisos, inicio);
        }

        // 1) Dato PRINCIPAL: sin cuenta no hay perfil
        Cuenta cuenta;
        try {
            cuenta = llamar(ServicioCuentas.NOMBRE, () -> cuentas.buscarCuenta(idUsuario), avisos);
        } catch (UsuarioNoEncontradoException e) {
            return error(e.getMessage(), avisos, inicio);
        } catch (FallaComunicacionException e) {
            registrar("ERROR servicio obligatorio 'cuentas': " + e.getMessage());
            return error("El servicio de usuarios no está disponible en este momento. Intente más tarde.", avisos, inicio);
        }

        // 2) Datos SECUNDARIOS: si fallan, se responde con lo que haya
        boolean faltanDatos = false;
        String rol = "desconocido";
        List<String> listaPermisos = List.of();
        try {
            rol = llamar(ServicioPermisos.NOMBRE, () -> permisos.obtenerRol(idUsuario), avisos);
            final String rolFinal = rol;
            listaPermisos = llamar(ServicioPermisos.NOMBRE, () -> permisos.obtenerPermisos(rolFinal), avisos);
        } catch (FallaComunicacionException e) {
            faltanDatos = true;
            registrar("DEGRADADO 'permisos': " + e.getMessage());
            avisos.add("El rol y los permisos no están disponibles por el momento");
        }

        int abiertas = -1;
        List<String> ultimas = List.of();
        try {
            abiertas = llamar(ServicioSolicitudes.NOMBRE, () -> solicitudes.contarAbiertas(idUsuario), avisos);
            ultimas = llamar(ServicioSolicitudes.NOMBRE, () -> solicitudes.ultimas(idUsuario), avisos);
        } catch (FallaComunicacionException e) {
            faltanDatos = true;
            registrar("DEGRADADO 'solicitudes': " + e.getMessage());
            avisos.add("Las solicitudes no están disponibles por el momento");
        }

        PerfilUsuarioDTO perfil = new PerfilUsuarioDTO(cuenta.id(), cuenta.nombre(), cuenta.correo(),
                cuenta.laboratorio(), rol, listaPermisos, abiertas, ultimas);
        return new RespuestaRemota<>(faltanDatos ? Estado.PARCIAL : Estado.COMPLETA, perfil, null,
                List.copyOf(avisos), System.currentTimeMillis() - inicio);
    }

    /**
     * Llama a un servicio interno con tiempo límite y reintento.
     * Los errores de negocio (usuario inexistente) se propagan tal cual, sin reintentar.
     */
    private <T> T llamar(String servicio, Callable<T> llamada, List<String> avisos) {
        FallaComunicacionException ultimaFalla = null;
        for (int intento = 0; intento <= REINTENTOS; intento++) {
            Future<T> futuro = ejecutor.submit(llamada);
            try {
                return futuro.get(TIEMPO_LIMITE_MS, TimeUnit.MILLISECONDS);
            } catch (TimeoutException e) {
                futuro.cancel(true);
                ultimaFalla = new FallaComunicacionException("'" + servicio + "' no respondió en " + TIEMPO_LIMITE_MS + " ms");
            } catch (ExecutionException e) {
                if (e.getCause() instanceof FallaComunicacionException falla) {
                    ultimaFalla = falla;
                } else if (e.getCause() instanceof RuntimeException otro) {
                    throw otro;
                } else {
                    throw new IllegalStateException(e.getCause());
                }
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
                throw new FallaComunicacionException("Llamada interrumpida");
            }
            if (intento < REINTENTOS) {
                registrar("REINTENTO '" + servicio + "' tras: " + ultimaFalla.getMessage());
                if (!avisos.contains(AVISO_REINTENTO)) {
                    avisos.add(AVISO_REINTENTO);
                }
            }
        }
        throw ultimaFalla;
    }

    private synchronized void registrar(String evento) {
        registroServidor.add(evento);
    }

    /** Solo para el lado servidor (operación y soporte): devuelve y limpia el registro técnico. */
    public synchronized List<String> extraerRegistroServidor() {
        List<String> copia = List.copyOf(registroServidor);
        registroServidor.clear();
        return copia;
    }

    private RespuestaRemota<PerfilUsuarioDTO> error(String mensaje, List<String> avisos, long inicio) {
        return new RespuestaRemota<>(Estado.ERROR, null, mensaje, List.copyOf(avisos), System.currentTimeMillis() - inicio);
    }
}
