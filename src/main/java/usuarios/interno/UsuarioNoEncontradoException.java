package usuarios.interno;

/** El servicio de cuentas no tiene registrado el usuario. */
public class UsuarioNoEncontradoException extends RuntimeException {

    public UsuarioNoEncontradoException(String id) {
        super("No existe ningún usuario con el id \"" + id + "\"");
    }
}
