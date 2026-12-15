package usuarios.remoto;

import java.util.List;

/**
 * DTO (objeto de transferencia de datos).
 *
 * Datos PLANOS y completos que viajan en UNA sola respuesta remota.
 * No tiene lógica ni referencias a los servicios internos.
 */
public record PerfilUsuarioDTO(String id, String nombre, String correo, String laboratorio,
                               String rol, List<String> permisos,
                               int solicitudesAbiertas, List<String> ultimasSolicitudes) {
}
