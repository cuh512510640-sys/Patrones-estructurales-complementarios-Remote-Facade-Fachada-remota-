package usuarios.red;

/** Falla simulada de red: el servicio no respondió o se cayó la conexión. */
public class FallaComunicacionException extends RuntimeException {

    public FallaComunicacionException(String mensaje) {
        super(mensaje);
    }
}
