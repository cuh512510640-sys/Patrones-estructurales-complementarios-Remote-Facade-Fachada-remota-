package usuarios.interno;

import usuarios.red.RedSimulada;

import java.util.List;
import java.util.Map;

/** SERVICIO INTERNO 2 (de grano fino): rol y permisos del usuario. */
public class ServicioPermisos {

    public static final String NOMBRE = "permisos";
    private static final String UBICACION = "permisos.soporte.interno:8082";

    private static final Map<String, String> ROLES = Map.of("U-100", "ADMINISTRADOR", "U-200", "TECNICO", "U-300", "TECNICO");
    private static final Map<String, List<String>> PERMISOS_POR_ROL = Map.of(
            "ADMINISTRADOR", List.of("ver solicitudes", "asignar técnicos", "cerrar solicitudes", "ver reportes"),
            "TECNICO", List.of("ver solicitudes", "atender solicitudes")
    );

    private final RedSimulada red;

    public ServicioPermisos(RedSimulada red) {
        this.red = red;
    }

    public String obtenerRol(String id) {
        return red.invocar(NOMBRE, UBICACION, () -> ROLES.getOrDefault(id, "SIN ROL"));
    }

    public List<String> obtenerPermisos(String rol) {
        return red.invocar(NOMBRE, UBICACION, () -> PERMISOS_POR_ROL.getOrDefault(rol, List.of()));
    }
}
