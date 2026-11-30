# Gestión de incidencias

Pequeña aplicación web para registrar y consultar incidencias técnicas de un equipo de soporte: API REST en Spring Boot con H2 en memoria y un frontend en HTML, CSS y JavaScript sin frameworks.

## Arrancar y probar

Solo hace falta **Java 17** (`JAVA_HOME` apuntando al JDK). Maven no es necesario: el proyecto incluye el Maven Wrapper.

```bash
./mvnw spring-boot:run      # Windows: .\mvnw.cmd spring-boot:run
./mvnw test                 # Windows: .\mvnw.cmd test
```

- Aplicación: <http://localhost:8080>
- API: <http://localhost:8080/api/incidencias>

La base de datos es H2 en memoria: se crea al arrancar a partir de `schema.sql` (3 usuarios y 4 incidencias de ejemplo) y se pierde al parar.

## API

| Método | Ruta | Respuesta |
| --- | --- | --- |
| `GET` | `/api/incidencias?estado=ABIERTA` | 200 con la lista, de la más reciente a la más antigua. `estado` es opcional; un valor desconocido da 400 |
| `GET` | `/api/incidencias/{id}` | 200, o 404 si no existe |
| `POST` | `/api/incidencias` | 201 con cabecera `Location` y la incidencia creada en estado `ABIERTA`; 400 si los datos no son válidos |
| `PATCH` | `/api/incidencias/{id}/estado` | 200; 404 si no existe; 409 si está `CERRADA` o si otra petición la ha modificado a la vez |

```bash
curl -i -X POST localhost:8080/api/incidencias -H "Content-Type: application/json" \
     -d '{"titulo": "VPN caída", "descripcion": "Afecta a teletrabajo", "prioridad": "ALTA", "usuarioId": 1}'

curl -X PATCH localhost:8080/api/incidencias/1/estado -H "Content-Type: application/json" \
     -d '{"estado": "EN_CURSO"}'
```

Todos los errores, incluidos los propios de Spring (ruta inexistente, JSON mal formado…), salen en formato **ProblemDetail (RFC 9457)** con `Content-Type: application/problem+json`:

```json
{
  "title": "Datos no válidos",
  "status": 400,
  "detail": "Revisa los campos indicados",
  "errores": { "titulo": "no debe estar vacío" }
}
```

## Estructura

```
src/main/java/com/alexvillar/incidencias/
├── controller/   IncidenciaController: HTTP ↔ DTOs, sin lógica de negocio
├── service/      IncidenciaService: reglas de negocio y transacciones
├── repository/   Spring Data JPA (consulta del listado en JPQL)
├── model/        Entidades JPA y enums Estado / Prioridad
├── dto/          Records de entrada (validados) y de salida
└── exception/    Excepciones de negocio y ApiExceptionHandler (@RestControllerAdvice)
src/main/resources/
├── schema.sql    Tablas, restricciones, índices y datos de ejemplo
└── static/       index.html, styles.css, app.js
```

## Decisiones técnicas

**Stack**
- **Spring Boot 4.2 con Java 17.** El enunciado pide Java 11 o 17. La rama 3.x de Spring Boot se quedó sin soporte gratuito en junio de 2026, así que elegí la versión actual, que sigue funcionando con Java 17.
- **Maven Wrapper**, para arrancar y pasar los tests con un solo comando sin instalar Maven.
- **Sin Lombok.** Los DTOs son records y solo hay dos entidades: así no hay código generado que explicar ni plugins de IDE.

**Base de datos**
- **`schema.sql` es la fuente de verdad** e Hibernate solo valida (`ddl-auto=validate`): si una entidad no encaja con la tabla, la aplicación no arranca. Descarté que Hibernate generase las tablas porque el enunciado pide el script y las restricciones quedarían fuera de mi control.
- **Prioridad y estado como `VARCHAR` + `CHECK`** y `@Enumerated(STRING)`. Se leen directamente en la BD y la propia BD rechaza valores inválidos. Descarté tablas catálogo (los valores son fijos) y `ORDINAL` (si alguien reordena el enum, se corrompen los datos).
- **FK con `ON DELETE SET NULL`**: si se borra un usuario, sus incidencias se conservan sin asignar en vez de perder el historial (`CASCADE`) o impedir el borrado (`RESTRICT`).
- **Claves `BIGINT IDENTITY`**: es suficiente para una sola BD; UUID no aporta nada aquí.
- **Índices en `estado`** (filtro del listado) **y en `usuario_id`** (no todas las BD indexan la FK por su cuenta). Además, `UNIQUE` en el email y `CHECK` para que el título no esté vacío.
- **Datos de ejemplo con subconsultas por email** en vez de ids fijos, para no depender del orden de inserción.
- `spring.sql.init.encoding=UTF-8`, porque en Java 17 la codificación por defecto depende del sistema (Cp1252 en Windows) y los acentos se estropeaban.

**Capas y JPA**
- **Paquetes por capa**: es lo que pide el enunciado y, con un solo dominio, se ve de un vistazo.
- **DTOs en la API**, nunca entidades: el contrato de la API no depende de la tabla y no se filtran proxies de JPA ni relaciones al serializar.
- **`@ManyToOne(fetch = LAZY)`** con usuario, porque por defecto es `EAGER`. El listado usa **una sola consulta con `LEFT JOIN FETCH`** para evitar el problema N+1 sin perder las incidencias sin asignar. `open-in-view` está desactivado para que no haya consultas fuera de la capa de servicio.
- **El estado inicial `ABIERTA` y la fecha de creación los pone el constructor de `Incidencia`**: no se puede crear una incidencia en otro estado.
- **La regla de las cerradas vive en el servicio** (`cambiarEstado`), que es donde el enunciado pide probarla. Al cambiar el estado no se llama a `save()`: la entidad está gestionada y Hibernate hace el `UPDATE` al confirmar la transacción.
- **Bloqueo optimista con `@Version`**: sin él, dos `PATCH` simultáneos podían reabrir una incidencia recién cerrada, porque ambos la leían antes de cerrarse. Ahora el segundo recibe 409. Descarté el bloqueo pesimista porque los conflictos son raros y retendría la fila.

**API REST**
- **Errores con ProblemDetail**, el estándar HTTP que Spring trae de serie. Hay un único `@RestControllerAdvice` que hereda de `ResponseEntityExceptionHandler`, así que los errores de Spring MVC salen con el mismo formato que los míos. Los errores 500 no muestran la traza: se escriben en el log.
- **`PATCH` con cuerpo JSON** `{"estado": ...}` y no con un parámetro de URL: se valida igual que el `POST` y permite añadir campos sin romper la API.
- **`POST` devuelve 201 + `Location` + el cuerpo**. Añadí `GET /{id}` para que el `Location` apunte a un recurso real.
- **Los enums no admiten su posición numérica** (`fail-on-numbers-for-enums`): por defecto Jackson convertía `{"estado": 0}` en `ABIERTA`, el mismo problema por el que descarté `ORDINAL` en la BD.

**Decisiones sobre lo que el enunciado no especifica**
- **Una incidencia `CERRADA` es final**: cualquier cambio de estado, incluido `CERRADA → CERRADA`, devuelve 409. Es una regla única y fácil de entender, y el cliente sabe que no ha cambiado nada.
- **Las demás transiciones son libres** (por ejemplo `EN_CURSO → ABIERTA`), porque el enunciado solo restringe las cerradas.
- **Un `usuarioId` que no existe en el `POST` da 400, no 404**: la ruta existe; lo que está mal es un dato del cuerpo.
- **`?estado=FOO` da 400** con los valores permitidos, en vez de ignorarse y devolver una lista engañosa.
- **Prioridad obligatoria al crear**; descripción y usuario opcionales. Límites: título 100 caracteres, descripción 2000.

**Frontend**
- **Servido por Spring desde `static/`**: mismo origen que la API, sin CORS ni un segundo servidor.
- **El filtro llama a la API** (`?estado=`) en vez de filtrar en el navegador, y **cancela la petición anterior** con `AbortController` para que una respuesta lenta no pise a la más reciente.
- **Filas pintadas con `createElement` + `textContent`**, nunca `innerHTML`, para que lo que escribe un usuario no se interprete como HTML (XSS). Comprobado creando una incidencia con título `<img src=x onerror=alert(1)>`.
- **Errores visibles**: si la API falla o no responde, se muestra un mensaje en vez de dejar la tabla vacía. El formulario valida en el navegador y además pinta los errores por campo que devuelve el 400 del servidor.

## Tests

`./mvnw test` ejecuta 18 tests:

| Clase | Tipo | Qué cubre |
| --- | --- | --- |
| `IncidenciaServiceTest` | Unitario (JUnit 5 + Mockito) | Alta en `ABIERTA`; **una cerrada no cambia de estado** (comprobado: el test falla si se quita la regla); cambio válido; incidencia inexistente |
| `IncidenciaControllerTest` | `@WebMvcTest` | 201 + `Location`, 400 con errores por campo, 400 por estado desconocido o numérico y por usuario inexistente, 404 y 409 (cerrada y cambio concurrente) con formato ProblemDetail |
| `IncidenciaConcurrenciaTest` | `@SpringBootTest` | Si otra petición cierra la incidencia entre la lectura y el `UPDATE`, no se reabre |
| `IncidenciaPersistenciaTest` | `@SpringBootTest` + MockMvc | El cambio de estado se guarda de verdad: `PATCH` y después `GET` en transacciones distintas (falla si se quita el `@Transactional` de `cambiarEstado`) |
| `IncidenciaRepositoryTest` | `@DataJpaTest` | Filtro y orden contra el `schema.sql` real; el usuario llega cargado por el `JOIN FETCH` |
| `GestionIncidenciasApplicationTests` | Arranque | El contexto arranca y Hibernate valida las entidades contra el esquema |

## Pendiente y qué mejoraría con más tiempo

- **Migraciones con Flyway** en lugar de `schema.sql`, y una BD real (PostgreSQL) con Testcontainers en los tests de integración.
- **Paginación** en el listado (`Pageable`), necesaria en cuanto haya muchas incidencias.
- **Endpoint de usuarios** para poder asignar una incidencia desde el formulario y cambiar su estado desde la tabla.
- **Máquina de estados explícita** si el negocio añade más reglas de transición.
- **CI con Jenkins**: un `Jenkinsfile` que ejecute `./mvnw verify`, publique los resultados de los tests y la cobertura (JaCoCo) y pase el análisis de SonarQube con un quality gate.
- **Documentación OpenAPI** (springdoc) y mensajes de validación propios en lugar de los de Hibernate Validator.

## Uso de IA

Desarrollé el proyecto con **Claude Code** como asistente, bloque a bloque: esqueleto, base de datos, modelo y repositorios, servicio y tests, API, frontend y README.

- **Mi papel**: dirigí el desarrollo bloque a bloque y elegí, entre alternativas con sus pros y contras, las decisiones principales: stack, acceso a datos, modelo SQL, DTOs, relación y carga del usuario, regla de las cerradas, formato de error, contrato de la API, tests adicionales, enfoque del frontend y estrategia de ramas. Cuestioné el cambio de Spring Boot 3 a 4 antes de aceptarlo y pedí una revisión final, de la que salieron las correcciones de la rama `fix/revision-final`. También diseñé `IncidenciaPersistenciaTest`, después de que la IA detectara que ningún test cubría que el cambio se guardara.
- **Papel de la IA**: proponer y razonar las alternativas, escribir el código y este README siguiendo esas decisiones, y aportar detalles de implementación como `open-in-view`, la codificación UTF-8 del script o `AbortController`.
- **Verificación**: la IA ejecutó los tests en cada bloque, comprobó que los de la regla de las cerradas y el `JOIN FETCH` fallan al quitarlos, hizo peticiones con `curl` y probó el frontend en Chrome headless (XSS, móvil, formulario y API caída). En la revisión final, los tests de los fallos corregidos se escribieron antes que la corrección.
