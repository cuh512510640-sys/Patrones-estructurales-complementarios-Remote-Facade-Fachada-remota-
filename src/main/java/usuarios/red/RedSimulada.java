package usuarios.red;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * COMPONENTE DE PRUEBA que simula la red entre la fachada y los servicios internos.
 *
 * Por cada servicio se puede configurar:
 *  - latencia (ms) que tarda en responder,
 *  - fallos temporales pendientes (los primeros N intentos fallan),
 *  - si está caído (siempre falla).
 *
 * No usa red real ni dependencias externas: solo pausas y excepciones.
 */
public class RedSimulada {

    private final Map<String, Integer> latencias = new HashMap<>();
    private final Map<String, Integer> fallosPendientes = new HashMap<>();
    private final Map<String, Boolean> caidos = new HashMap<>();
    private int llamadasInternas;

    public void configurarLatencia(String servicio, int milisegundos) { latencias.put(servicio, milisegundos); }
    public void programarFallosTemporales(String servicio, int cantidad) { fallosPendientes.put(servicio, cantidad); }
    public void marcarCaido(String servicio, boolean caido) { caidos.put(servicio, caido); }

    /** Restablece la red a condiciones normales (latencia baja, sin fallos). */
    public void restablecer() {
        latencias.clear();
        fallosPendientes.clear();
        caidos.clear();
    }

    /** Simula una llamada por la red al servicio indicado. */
    public <T> T invocar(String servicio, String ubicacion, Supplier<T> operacion) {
        synchronized (this) {
            llamadasInternas++;
        }
        dormir(latencias.getOrDefault(servicio, 60));
        if (caidos.getOrDefault(servicio, false)) {
            throw new FallaComunicacionException("Conexión rechazada por " + ubicacion);
        }
        synchronized (this) {
            int pendientes = fallosPendientes.getOrDefault(servicio, 0);
            if (pendientes > 0) {
                fallosPendientes.put(servicio, pendientes - 1);
                throw new FallaComunicacionException("Conexión reiniciada por " + ubicacion + " (falla temporal)");
            }
        }
        return operacion.get();
    }

    public synchronized int obtenerLlamadasInternas() { return llamadasInternas; }
    public synchronized void reiniciarContador() { llamadasInternas = 0; }

    private static void dormir(int ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new FallaComunicacionException("Llamada interrumpida");
        }
    }
}
