package usuarios.cliente;

import usuarios.remoto.PerfilUsuarioDTO;
import usuarios.remoto.RespuestaRemota;
import usuarios.remoto.ServicioUsuariosRemoto;

/**
 * CLIENTE remoto (por ejemplo, la app móvil del técnico).
 *
 * Solo conoce la interfaz {@link ServicioUsuariosRemoto}: no sabe dónde están ni
 * cuántos son los servicios internos. Hace UNA llamada y muestra el resultado.
 */
public class AplicacionCliente {

    private final ServicioUsuariosRemoto servicioRemoto;

    public AplicacionCliente(ServicioUsuariosRemoto servicioRemoto) {
        this.servicioRemoto = servicioRemoto;
    }

    public void mostrarPerfil(String idUsuario) {
        System.out.println("  App → obtenerPerfilCompleto(\"" + idUsuario + "\")   [1 llamada remota]");
        RespuestaRemota<PerfilUsuarioDTO> respuesta = servicioRemoto.obtenerPerfilCompleto(idUsuario);

        for (String aviso : respuesta.avisos()) {
            System.out.println("    ⚠ " + aviso);
        }
        switch (respuesta.estado()) {
            case COMPLETA, PARCIAL -> {
                PerfilUsuarioDTO p = respuesta.datos();
                System.out.println("    Respuesta " + respuesta.estado() + " en " + respuesta.tiempoMs() + " ms:");
                System.out.println("      " + p.nombre() + " <" + p.correo() + "> | " + p.laboratorio() + " | rol: " + p.rol());
                System.out.println("      Permisos: " + (p.permisos().isEmpty() ? "(no disponibles)" : String.join(", ", p.permisos())));
                System.out.println("      Solicitudes abiertas: " + (p.solicitudesAbiertas() < 0 ? "(no disponible)" : p.solicitudesAbiertas())
                        + (p.ultimasSolicitudes().isEmpty() ? "" : " → " + String.join("; ", p.ultimasSolicitudes())));
                if (respuesta.estado() == RespuestaRemota.Estado.PARCIAL) {
                    System.out.println("      (La app muestra lo disponible y marca las secciones faltantes)");
                }
            }
            case ERROR -> System.out.println("    ✘ ERROR en " + respuesta.tiempoMs() + " ms: " + respuesta.mensajeError());
        }
    }
}
