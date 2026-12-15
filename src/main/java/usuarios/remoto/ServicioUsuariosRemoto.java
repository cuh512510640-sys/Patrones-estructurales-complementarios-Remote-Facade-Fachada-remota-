package usuarios.remoto;

/**
 * INTERFAZ REMOTA de grano grueso.
 *
 * Es lo ÚNICO que conoce el cliente. Cada método es una operación de negocio
 * completa que en una red real sería UNA sola petición (por ejemplo, un endpoint HTTP).
 * No expone servidores, puertos ni servicios internos.
 */
public interface ServicioUsuariosRemoto {

    /** Devuelve en una sola llamada todo lo que la pantalla de perfil necesita. */
    RespuestaRemota<PerfilUsuarioDTO> obtenerPerfilCompleto(String idUsuario);
}
