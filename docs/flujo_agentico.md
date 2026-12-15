# Flujo agéntico — Remote Facade

Este documento describe el flujo de trabajo asistido por inteligencia artificial que se usó para construir el caso de uso y la validación humana que hizo el equipo.

## 1. Objetivo

Construir, con apoyo de un agente de IA, una simulación en Java de un **cliente que consulta un sistema distribuido de usuarios** mediante una **Remote Facade**. La fachada debe exponer una operación de grano grueso, coordinar varios servicios internos y manejar fallas y demoras de comunicación simuladas, todo de forma local, sin red real ni dependencias externas.

## 2. Entradas

| Entrada | Descripción |
|---|---|
| Instrucciones de la actividad | Caso de uso, criterios de aceptación y entregables publicados en Classroom |
| SRS v0.1 del proyecto personal | Sistema de soporte técnico: usuarios, roles, permisos y solicitudes |
| Infografía de referencia | Material adjunto por el docente sobre Remote Facade |
| Proyecto anterior (Facade) | Base para comparar Facade con Remote Facade |
| Convenciones del equipo | Nombres, variables y mensajes en español; código organizado en carpetas; Java 17 |

## 3. Agentes y herramientas utilizadas

| Herramienta | Uso en el flujo |
|---|---|
| **Claude (asistente de IA, modo agente)** | Diseño de la interfaz remota, la fachada, los servicios y la red simulada; generación de código, diagramas, infografía, documentación y publicación en GitHub |
| **OpenJDK 21 (javac / java)** | Compilación y ejecución del programa |
| **Graphviz** | Generación del diagrama de clases en SVG |
| **Matplotlib (Python)** | Generación del diagrama de secuencia en SVG y de la infografía PNG |
| **Git / GitHub** | Control de versiones y publicación del repositorio |

## 4. Pasos del flujo

```
[Instrucciones] → 1. Análisis → 2. Diseño → 3. Código → 4. Ejecución y corrección → 5. UML (SVG) → 6. Infografía y documentación → 7. Revisión humana → 8. Publicación
```

1. **Análisis del problema.** Se ubicó el caso en el sistema de soporte técnico. El perfil de un usuario necesita datos de tres servicios distribuidos: cuentas, permisos y solicitudes.
2. **Diseño.** El agente propuso:
   - La interfaz remota `ServicioUsuariosRemoto` con una operación de grano grueso (`obtenerPerfilCompleto`).
   - Un `PerfilUsuarioDTO` y una envoltura `RespuestaRemota` con los estados COMPLETA, PARCIAL y ERROR.
   - La política de fallos: timeout de 700 ms, 1 reintento, cuentas como servicio obligatorio y permisos y solicitudes como secundarios.
   - Un componente de prueba `RedSimulada` para provocar latencia, fallos temporales y caídas sin red real.
3. **Generación del código.** El agente escribió las clases en las carpetas `remoto`, `fachada`, `interno`, `red` y `cliente`, además de `Principal` con 5 escenarios.
4. **Ejecución y corrección.** Se compiló con `javac` y se ejecutó `Principal`. En la primera versión, los avisos que recibía el cliente incluían **direcciones internas** (por ejemplo `permisos.soporte.interno:8082`). Eso violaba el criterio de que el cliente no conozca la ubicación de los servicios y además era un riesgo de seguridad. Se corrigió así: el cliente recibe **avisos genéricos** y el detalle técnico se guarda en un **registro del servidor**.
5. **Diagramas UML en SVG.** El agente generó `diagrama_clases.svg`, con lado cliente, contrato remoto y lado servidor, y `diagrama_secuencia.svg`, con la frontera de red y los escenarios normal, demora y caída.
6. **Infografía y documentación.** El agente elaboró `infografia_patron.png` y redactó el `README.md`, con el manejo de fallos, el desacoplamiento y los riesgos de red, disponibilidad y seguridad que siguen existiendo, y este documento.
7. **Revisión humana** (ver sección 6).
8. **Publicación.** Se hizo commit y se subió al repositorio de GitHub; la URL se entregó en Classroom.

## 5. Archivos generados

| Archivo | Contenido |
|---|---|
| `src/main/java/usuarios/remoto/ServicioUsuariosRemoto.java` | Interfaz remota de grano grueso |
| `src/main/java/usuarios/remoto/PerfilUsuarioDTO.java` | DTO |
| `src/main/java/usuarios/remoto/RespuestaRemota.java` | Respuesta COMPLETA / PARCIAL / ERROR |
| `src/main/java/usuarios/fachada/FachadaRemotaUsuarios.java` | Remote Facade |
| `src/main/java/usuarios/interno/*.java` | Servicios internos, `Cuenta` y excepción de usuario inexistente |
| `src/main/java/usuarios/red/*.java` | Red simulada (componente de prueba) y falla de comunicación |
| `src/main/java/usuarios/cliente/AplicacionCliente.java` | Cliente remoto |
| `src/main/java/usuarios/Principal.java` | Demostración ejecutable con 5 escenarios |
| `pom.xml` | Configuración Maven opcional |
| `README.md` | Documentación principal |
| `docs/uml/diagrama_clases.svg` | Diagrama de clases |
| `docs/uml/diagrama_secuencia.svg` | Diagrama de secuencia |
| `docs/infografia_patron.png` | Infografía: definición, funcionamiento, cuándo usarlo, ventajas y limitaciones |
| `docs/flujo_agentico.md` | Este documento |

## 6. Validación humana

El equipo revisó y aprobó cada resultado del agente antes de publicarlo:

| Punto revisado | Cómo se validó | Resultado |
|---|---|---|
| El cliente usa una sola interfaz y no conoce ubicación ni detalles internos | Revisión de los `import` de `AplicacionCliente` y de los mensajes que recibe (sin IPs ni puertos) | ✅ Aprobado |
| Una llamada de alto nivel coordina al menos dos servicios | Salida [1]: 1 llamada remota → 5 llamadas internas a 3 servicios | ✅ Aprobado |
| Fallo o demora representados y documentados | Salidas [2], [3] y [4] contra la tabla «Cómo se manejan los fallos» del README | ✅ Aprobado |
| README explica el desacoplamiento y los riesgos de red, disponibilidad y seguridad | Lectura y discusión en equipo de la sección 3 del README | ✅ Aprobado |
| Ejercicio local sin red real ni dependencias | Revisión de `RedSimulada` (solo pausas y excepciones) y del `pom.xml` sin dependencias | ✅ Aprobado |
| Nombres, variables y mensajes en español | Revisión manual de todo el código | ✅ Aprobado |
| Diagramas UML coinciden con el código | Se comparó cada clase, método y relación con el código fuente | ✅ Aprobado |
| Infografía | El equipo revisó el contenido y ajustó la redacción | ✅ Aprobado |

**Decisiones tomadas por el equipo (no por el agente):** definir qué servicio es obligatorio (cuentas) y cuáles secundarios, fijar el tiempo límite (700 ms) y el número de reintentos (1), exigir que el cliente no vea detalles internos en los errores y aprobar la versión final antes de subirla.
