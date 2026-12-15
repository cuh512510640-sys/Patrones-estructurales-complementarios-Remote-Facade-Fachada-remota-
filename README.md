# Remote Facade — Sistema distribuido de usuarios

Implementación en Java del patrón **Remote Facade (fachada remota)** en el **Sistema de Gestión de Soporte Técnico para Laboratorios de Informática**. Una app cliente consulta el **perfil completo de un usuario** con **una sola llamada remota**, y la fachada coordina del lado servidor tres servicios internos: cuentas, permisos y solicitudes.

> El ejercicio es **100 % local**: no usa red real, credenciales ni dependencias externas. La red se simula con un componente de prueba (`RedSimulada`) que agrega **latencia**, **fallos temporales** y **caídas**.

---

## 1. Problema

El sistema de soporte está **distribuido**: los datos de un usuario viven en tres servicios internos, cada uno en su propio servidor.

| Servicio interno | Ubicación (interna) | Datos |
|---|---|---|
| `ServicioCuentas` | `cuentas.soporte.interno:8081` | nombre, correo, laboratorio |
| `ServicioPermisos` | `permisos.soporte.interno:8082` | rol y permisos |
| `ServicioSolicitudes` | `solicitudes.soporte.interno:8083` | solicitudes abiertas |

Si la app móvil del técnico llamara directamente a cada servicio:
- Haría **5 llamadas por la red** para armar una sola pantalla. Cada llamada remota es lenta y puede fallar.
- Tendría que **conocer las direcciones** y los detalles de los tres servicios, lo que la acopla a la arquitectura interna.
- Cada cliente (app, web, otro sistema) tendría que **repetir** el manejo de errores de red.
- Se expondrían los servicios internos a Internet, lo que es un riesgo de seguridad.

## 2. Caso de uso: «Consultar el perfil completo de un usuario»

| Elemento | Descripción |
|---|---|
| Actor | Técnico de soporte, desde la app cliente |
| Flujo principal | 1. El técnico abre el perfil de un usuario. 2. La app hace **una** llamada: `obtenerPerfilCompleto("U-100")`. 3. La fachada consulta **cuentas** (obligatorio), **permisos** y **solicitudes**, con tiempo límite y reintento. 4. Junta todo en un `PerfilUsuarioDTO`. 5. Devuelve una `RespuestaRemota` **COMPLETA**. |
| Alterno A: falla temporal | Un servicio falla una vez → la fachada **reintenta** y la respuesta sigue siendo COMPLETA. |
| Alterno B: demora | Un servicio secundario tarda más de 700 ms → se cancela, se reintenta y, si sigue lento, la respuesta es **PARCIAL**: se muestra lo disponible con un aviso. |
| Alterno C: caída del servicio obligatorio | `cuentas` no responde → la respuesta es **ERROR** con un mensaje claro: «El servicio de usuarios no está disponible en este momento. Intente más tarde.» |
| Alterno D: error de negocio | Usuario inexistente → **ERROR** «No existe ningún usuario con el id…». Este caso **no** se reintenta. |

## 3. Patrón aplicado: Remote Facade

**Definición** (Martin Fowler, *Patterns of Enterprise Application Architecture*): proporciona una **fachada de grano grueso** sobre objetos de grano fino para **mejorar la eficiencia en una red**. El cliente hace pocas llamadas remotas que hacen mucho trabajo; la fachada, del lado servidor, traduce cada una a muchas llamadas locales o internas. Se usa junto con **DTO** (*Data Transfer Object*) para enviar todos los datos en una sola respuesta.

### Identificación de roles

| Rol | Clase del proyecto | Carpeta |
|---|---|---|
| **Interfaz remota** (grano grueso) | `ServicioUsuariosRemoto` | `remoto/` |
| **DTO** | `PerfilUsuarioDTO` | `remoto/` |
| Envoltura de respuesta | `RespuestaRemota<T>` (COMPLETA / PARCIAL / ERROR) | `remoto/` |
| **Remote Facade** | `FachadaRemotaUsuarios` | `fachada/` |
| **Servicios internos** (grano fino) | `ServicioCuentas`, `ServicioPermisos`, `ServicioSolicitudes` | `interno/` |
| **Componente de prueba** (red simulada) | `RedSimulada`, `FallaComunicacionException` | `red/` |
| **Cliente remoto** | `AplicacionCliente` | `cliente/` |

### Grano grueso vs. grano fino

| | Sin fachada (grano fino) | Con Remote Facade (grano grueso) |
|---|---|---|
| Llamadas por la red | 5: `buscarCuenta`, `obtenerRol`, `obtenerPermisos`, `contarAbiertas`, `ultimas` | **1**: `obtenerPerfilCompleto` |
| Qué conoce el cliente | 3 servicios, sus direcciones y su orden | **Solo** `ServicioUsuariosRemoto` |
| Manejo de fallos | En cada cliente | **Centralizado** en la fachada |

### Cómo se manejan los fallos y las demoras

| Mecanismo | Implementación | Se ve en la parte |
|---|---|---|
| **Tiempo límite** | Cada llamada interna espera máximo **700 ms** (`Future.get` con timeout); si no responde, se cancela | [3] |
| **Reintento** | **1** reintento ante falla de comunicación (no ante errores de negocio) | [2], [3], [4] |
| **Degradación** | Si falla un servicio **secundario** (permisos o solicitudes), se responde **PARCIAL** con los datos disponibles y un aviso | [3] |
| **Error claro** | Si falla el servicio **obligatorio** (cuentas), se responde **ERROR** con un mensaje entendible | [4] |
| **Sin fuga de información** | Al cliente solo le llegan **avisos genéricos**. El detalle técnico (servidor, puerto, causa) queda en el **registro del servidor** | [2], [3], [4] |
| **Errores de negocio** | «Usuario inexistente» no se reintenta y se informa tal cual | [5] |

### Desacoplamiento que aporta la fachada

- **Ubicación:** el cliente no sabe en qué servidor ni en qué puerto está cada servicio. Si `solicitudes` se mueve a otro servidor, **solo cambia el lado servidor**.
- **Estructura interna:** el cliente no sabe que hay tres servicios. Se pueden dividir, unir o reemplazar sin afectar a la app.
- **Formato de datos:** el cliente recibe un `PerfilUsuarioDTO` plano y estable, no los objetos internos (`Cuenta`, listas de permisos, etc.).
- **Política de errores:** timeouts, reintentos y degradación están en **un solo lugar**, no repetidos en cada cliente.
- **Contrato pequeño:** la interfaz remota tiene pocas operaciones de negocio, más fáciles de versionar y documentar.

### Riesgos que SIGUEN existiendo

La fachada **reduce** los problemas, pero **no** los elimina.

**Red:**
- La llamada remota sigue siendo **lenta** comparada con una llamada local, y puede **perderse** o **duplicarse**.
- Los timeouts y los reintentos **suman tiempo**: en la parte [3] la respuesta tardó unos 1.6 s. Reintentar operaciones que modifican datos podría duplicarlas si no son idempotentes.
- Una respuesta **PARCIAL** puede mostrar datos incompletos que el usuario malinterprete.

**Disponibilidad:**
- La fachada es un **punto único de falla**: si ella se cae, el cliente no puede hacer nada aunque los servicios internos estén bien.
- Si el servicio **obligatorio** (cuentas) se cae, toda la operación falla (parte [4]).
- Si muchos clientes reintentan al mismo tiempo, pueden **saturar** a un servicio que ya está lento. En producción haría falta un *circuit breaker* o límites de tasa.

**Seguridad:**
- Este ejercicio **no** implementa autenticación ni cifrado. En un sistema real la fachada tendría que **verificar quién llama** (token o sesión) y **qué puede ver**: un técnico no debería consultar el perfil completo de cualquiera.
- El tráfico debe ir **cifrado (HTTPS/TLS)**, porque el DTO lleva datos personales como el correo.
- La fachada es la **puerta de entrada**, así que es el blanco de los ataques: hay que validar las entradas y limitar las peticiones.
- Hay que cuidar **no filtrar información interna** en los errores. Por eso los avisos al cliente son genéricos y el detalle queda en el registro del servidor.

## 4. Estructura de carpetas

```
Patrones-estructurales-complementarios-Remote-Facade-Fachada-remota-/
├── pom.xml                          # Configuración Maven (Java 17), opcional
├── README.md                        # Este documento
├── .gitignore
├── src/main/java/usuarios/
│   ├── Principal.java               # Arma servidor y cliente; simula 5 escenarios de red
│   ├── remoto/
│   │   ├── ServicioUsuariosRemoto.java    # INTERFAZ REMOTA (grano grueso)
│   │   ├── PerfilUsuarioDTO.java          # DTO
│   │   └── RespuestaRemota.java           # COMPLETA / PARCIAL / ERROR
│   ├── fachada/
│   │   └── FachadaRemotaUsuarios.java     # REMOTE FACADE (coordina + timeout + reintento + degradación)
│   ├── interno/
│   │   ├── ServicioCuentas.java           # Servicio interno obligatorio
│   │   ├── ServicioPermisos.java          # Servicio interno secundario
│   │   ├── ServicioSolicitudes.java       # Servicio interno secundario
│   │   ├── Cuenta.java
│   │   └── UsuarioNoEncontradoException.java
│   ├── red/
│   │   ├── RedSimulada.java               # COMPONENTE DE PRUEBA: latencia, fallos y caídas
│   │   └── FallaComunicacionException.java
│   └── cliente/
│       └── AplicacionCliente.java         # CLIENTE remoto (solo conoce la interfaz)
└── docs/
    ├── flujo_agentico.md            # Flujo de trabajo asistido por IA
    ├── infografia_patron.png        # Infografía del patrón
    └── uml/
        ├── diagrama_clases.svg      # Diagrama de clases con los roles del patrón
        └── diagrama_secuencia.svg   # Diagrama de secuencia del caso de uso
```

## 5. Requisitos

- **Java JDK 17** o superior (probado con OpenJDK 21). Usa `record`, `switch` con flechas y `instanceof` con patrón.
- Opcional: **Apache Maven 3.8+**. No hay dependencias externas ni red real.

## 6. Instrucciones para ejecutar

Clonar el repositorio:

```bash
git clone https://github.com/cuh512510640-sys/Patrones-estructurales-complementarios-Remote-Facade-Fachada-remota-.git
cd Patrones-estructurales-complementarios-Remote-Facade-Fachada-remota-
```

**Opción A: solo con el JDK**

Linux / macOS / Git Bash:
```bash
javac -encoding UTF-8 -d out $(find src -name "*.java")
java -cp out usuarios.Principal
```

Windows (PowerShell):
```powershell
javac -encoding UTF-8 -d out (Get-ChildItem -Recurse src -Filter *.java).FullName
java -cp out usuarios.Principal
```

**Opción B: con Maven**
```bash
mvn compile
java -cp target/classes usuarios.Principal
```

> En Windows, si los acentos o los símbolos se ven mal, ejecute antes `chcp 65001`
> o use `java -Dstdout.encoding=UTF-8 -cp out usuarios.Principal`.

### Resultado de la ejecución

(Los tiempos en ms varían un poco en cada ejecución.)

```
=== Sistema distribuido de usuarios - Patrón Remote Facade ===

[1] Red normal: una llamada de alto nivel coordina 3 servicios internos
  App → obtenerPerfilCompleto("U-100")   [1 llamada remota]
    Respuesta COMPLETA en 313 ms:
      Laura Méndez <laura.mendez@cuh.edu.mx> | LAB-2 | rol: ADMINISTRADOR
      Permisos: ver solicitudes, asignar técnicos, cerrar solicitudes, ver reportes
      Solicitudes abiertas: 2 → SW-0001 Licencia de NetBeans (EN ATENCIÓN); HW-0010 Teclado dañado (ABIERTA)
    Llamadas internas que hizo la fachada: 5 (el cliente solo hizo 1)

[2] Falla TEMPORAL en 'permisos' (se cae 1 vez) → la fachada reintenta
  App → obtenerPerfilCompleto("U-200")   [1 llamada remota]
    ⚠ Hubo una falla temporal de comunicación; se reintentó automáticamente
    Respuesta COMPLETA en 364 ms:
      Carlos Ruiz <carlos.ruiz@cuh.edu.mx> | LAB-1 | rol: TECNICO
      Permisos: ver solicitudes, atender solicitudes
      Solicitudes abiertas: 1 → HW-0007 PC no enciende (ABIERTA)
    [registro del servidor] REINTENTO 'permisos' tras: Conexión reiniciada por permisos.soporte.interno:8082 (falla temporal)

[3] DEMORA en 'solicitudes' (1500 ms > límite de 700 ms) → respuesta PARCIAL
  App → obtenerPerfilCompleto("U-100")   [1 llamada remota]
    ⚠ Hubo una falla temporal de comunicación; se reintentó automáticamente
    ⚠ Las solicitudes no están disponibles por el momento
    Respuesta PARCIAL en 1583 ms:
      Laura Méndez <laura.mendez@cuh.edu.mx> | LAB-2 | rol: ADMINISTRADOR
      Permisos: ver solicitudes, asignar técnicos, cerrar solicitudes, ver reportes
      Solicitudes abiertas: (no disponible)
      (La app muestra lo disponible y marca las secciones faltantes)
    [registro del servidor] REINTENTO 'solicitudes' tras: 'solicitudes' no respondió en 700 ms
    [registro del servidor] DEGRADADO 'solicitudes': 'solicitudes' no respondió en 700 ms

[4] Servicio OBLIGATORIO 'cuentas' caído → ERROR comprensible, sin detalles internos
  App → obtenerPerfilCompleto("U-300")   [1 llamada remota]
    ⚠ Hubo una falla temporal de comunicación; se reintentó automáticamente
    ✘ ERROR en 122 ms: El servicio de usuarios no está disponible en este momento. Intente más tarde.
    [registro del servidor] REINTENTO 'cuentas' tras: Conexión rechazada por cuentas.soporte.interno:8081
    [registro del servidor] ERROR servicio obligatorio 'cuentas': Conexión rechazada por cuentas.soporte.interno:8081

[5] Error de negocio: usuario inexistente (no se reintenta)
  App → obtenerPerfilCompleto("U-999")   [1 llamada remota]
    ✘ ERROR en 62 ms: No existe ningún usuario con el id "U-999"
```

> Las líneas `[registro del servidor]` las ve el equipo de operación del lado servidor; **no** llegan al cliente. Por eso solo ahí aparecen las direcciones internas.

| Parte | Demuestra |
|---|---|
| [1] | **Una** llamada remota coordina **3 servicios** (5 llamadas internas) y devuelve un resultado comprensible |
| [2] | **Falla temporal**: el reintento la resuelve y el cliente recibe la respuesta COMPLETA |
| [3] | **Demora**: timeout de 700 ms, reintento y respuesta **PARCIAL** |
| [4] | **Caída** del servicio obligatorio: **ERROR** claro, sin exponer direcciones internas |
| [5] | Error de negocio sin reintento |

## 7. Diagramas UML

| Diagrama | Archivo |
|---|---|
| Clases (roles del patrón) | [`docs/uml/diagrama_clases.svg`](docs/uml/diagrama_clases.svg) |
| Secuencia del caso de uso | [`docs/uml/diagrama_secuencia.svg`](docs/uml/diagrama_secuencia.svg) |

![Diagrama de clases](docs/uml/diagrama_clases.svg)

![Diagrama de secuencia](docs/uml/diagrama_secuencia.svg)

## 8. Documentación adicional

- [Flujo agéntico](docs/flujo_agentico.md)
- [Infografía del patrón](docs/infografia_patron.png)
