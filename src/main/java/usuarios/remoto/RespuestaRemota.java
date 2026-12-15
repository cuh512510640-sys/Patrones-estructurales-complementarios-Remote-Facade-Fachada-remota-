package usuarios.remoto;

import java.util.List;

/**
 * Envoltura de la respuesta remota: el cliente siempre recibe algo comprensible,
 * aunque haya fallado la comunicación con algún servicio interno.
 *
 * Estados:
 *  - COMPLETA: todos los servicios respondieron.
 *  - PARCIAL:  el dato principal llegó, pero algún servicio secundario falló (ver avisos).
 *  - ERROR:    no se pudo obtener el dato principal (ver mensajeError).
 */
public record RespuestaRemota<T>(Estado estado, T datos, String mensajeError, List<String> avisos, long tiempoMs) {

    public enum Estado { COMPLETA, PARCIAL, ERROR }

    public boolean esExitosa() {
        return estado != Estado.ERROR;
    }
}
