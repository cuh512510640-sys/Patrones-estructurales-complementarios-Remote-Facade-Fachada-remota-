package usuarios.interno;

import usuarios.red.RedSimulada;

import java.util.List;
import java.util.Map;

/** SERVICIO INTERNO 3 (de grano fino): solicitudes de soporte del usuario. */
public class ServicioSolicitudes {

    public static final String NOMBRE = "solicitudes";
    private static final String UBICACION = "solicitudes.soporte.interno:8083";

    private static final Map<String, List<String>> SOLICITUDES = Map.of(
            "U-100", List.of("SW-0001 Licencia de NetBeans (EN ATENCIÓN)", "HW-0010 Teclado dañado (ABIERTA)"),
            "U-200", List.of("HW-0007 PC no enciende (ABIERTA)"),
            "U-300", List.of()
    );

    private final RedSimulada red;

    public ServicioSolicitudes(RedSimulada red) {
        this.red = red;
    }

    public int contarAbiertas(String id) {
        return red.invocar(NOMBRE, UBICACION, () -> SOLICITUDES.getOrDefault(id, List.of()).size());
    }

    public List<String> ultimas(String id) {
        return red.invocar(NOMBRE, UBICACION, () -> SOLICITUDES.getOrDefault(id, List.of()));
    }
}
