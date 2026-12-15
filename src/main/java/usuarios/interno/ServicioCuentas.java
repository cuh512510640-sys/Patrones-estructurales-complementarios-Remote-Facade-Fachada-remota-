package usuarios.interno;

import usuarios.red.RedSimulada;

import java.util.Map;

/**
 * SERVICIO INTERNO 1 (de grano fino): datos básicos de la cuenta.
 * Vive en otro "servidor"; solo la fachada sabe dónde.
 */
public class ServicioCuentas {

    public static final String NOMBRE = "cuentas";
    private static final String UBICACION = "cuentas.soporte.interno:8081";

    private static final Map<String, Cuenta> CUENTAS = Map.of(
            "U-100", new Cuenta("U-100", "Laura Méndez", "laura.mendez@cuh.edu.mx", "LAB-2"),
            "U-200", new Cuenta("U-200", "Carlos Ruiz", "carlos.ruiz@cuh.edu.mx", "LAB-1"),
            "U-300", new Cuenta("U-300", "Ana Torres", "ana.torres@cuh.edu.mx", "LAB-5")
    );

    private final RedSimulada red;

    public ServicioCuentas(RedSimulada red) {
        this.red = red;
    }

    public Cuenta buscarCuenta(String id) {
        return red.invocar(NOMBRE, UBICACION, () -> {
            Cuenta cuenta = CUENTAS.get(id);
            if (cuenta == null) {
                throw new UsuarioNoEncontradoException(id);
            }
            return cuenta;
        });
    }
}
