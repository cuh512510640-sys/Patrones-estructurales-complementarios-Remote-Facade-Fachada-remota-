package usuarios;

import usuarios.cliente.AplicacionCliente;
import usuarios.fachada.FachadaRemotaUsuarios;
import usuarios.interno.ServicioCuentas;
import usuarios.interno.ServicioPermisos;
import usuarios.interno.ServicioSolicitudes;
import usuarios.red.RedSimulada;
import usuarios.remoto.ServicioUsuariosRemoto;

/**
 * Punto de entrada. Del lado del "servidor" arma los servicios internos y la fachada;
 * al cliente solo le entrega la interfaz remota. Luego simula distintas condiciones de red.
 */
public class Principal {

    public static void main(String[] args) {
        System.out.println("=== Sistema distribuido de usuarios - Patrón Remote Facade ===\n");

        // ---- Lado servidor (el cliente nunca ve esto) ----
        RedSimulada red = new RedSimulada();
        FachadaRemotaUsuarios fachada = new FachadaRemotaUsuarios(
                new ServicioCuentas(red), new ServicioPermisos(red), new ServicioSolicitudes(red));

        // ---- Lado cliente: solo recibe la interfaz remota ----
        ServicioUsuariosRemoto interfazRemota = fachada;
        AplicacionCliente app = new AplicacionCliente(interfazRemota);

        System.out.println("[1] Red normal: una llamada de alto nivel coordina 3 servicios internos");
        red.reiniciarContador();
        app.mostrarPerfil("U-100");
        System.out.println("    Llamadas internas que hizo la fachada: " + red.obtenerLlamadasInternas()
                + " (el cliente solo hizo 1)");
        mostrarRegistro(fachada);

        System.out.println("[2] Falla TEMPORAL en 'permisos' (se cae 1 vez) → la fachada reintenta");
        red.restablecer();
        red.programarFallosTemporales(ServicioPermisos.NOMBRE, 1);
        app.mostrarPerfil("U-200");
        mostrarRegistro(fachada);

        System.out.println("[3] DEMORA en 'solicitudes' (1500 ms > límite de 700 ms) → respuesta PARCIAL");
        red.restablecer();
        red.configurarLatencia(ServicioSolicitudes.NOMBRE, 1500);
        app.mostrarPerfil("U-100");
        mostrarRegistro(fachada);

        System.out.println("[4] Servicio OBLIGATORIO 'cuentas' caído → ERROR comprensible, sin detalles internos");
        red.restablecer();
        red.marcarCaido(ServicioCuentas.NOMBRE, true);
        app.mostrarPerfil("U-300");
        mostrarRegistro(fachada);

        System.out.println("[5] Error de negocio: usuario inexistente (no se reintenta)");
        red.restablecer();
        app.mostrarPerfil("U-999");
        mostrarRegistro(fachada);
    }

    /** Lo que ve el equipo de operación en el servidor (el cliente NO lo recibe). */
    private static void mostrarRegistro(FachadaRemotaUsuarios fachada) {
        for (String linea : fachada.extraerRegistroServidor()) {
            System.out.println("    [registro del servidor] " + linea);
        }
        System.out.println();
    }
}
