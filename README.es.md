# Sharex API

[![CI](https://github.com/angelbelzunce/shared-expenses-api/actions/workflows/ci.yaml/badge.svg)](https://github.com/angelbelzunce/shared-expenses-api/actions/workflows/ci.yaml)

[English version](README.md)

El backend de **Sharex**, una app para compartir gastos e ingresos dentro de un grupo: quién pagó qué, cómo se reparte y quién le debe todavía a quién. Lo construí para practicar lo que necesita el backend de un producto real: reglas de negocio con varios estados, permisos por rol, dinero exacto, seguridad con JWT y refresh tokens, migraciones de base de datos, tests, Docker, integración continua y un despliegue real. Lo usa una app móvil hecha en Flutter.

**API en producción (Swagger UI):** https://sharex-api-tj5h.onrender.com/swagger-ui/index.html

> La API está en el plan gratuito de Render. Si nadie la ha usado en un rato, la primera petición puede tardar hasta un minuto mientras el servicio se despierta.

> **Fuera de alcance:** es un proyecto de práctica. Todavía no hay notificaciones push, y los tests cubren el ciclo de las partes de un pago, no toda la API.

## Funcionalidades

- **Usuarios y sesiones.** Registro, login, un token de acceso corto (15 minutos) y un refresh token (30 días) que cambia en cada uso, cierre de sesión y borrado de cuenta.
- **Grupos.** Crear, editar y borrar grupos, invitar a miembros por email, aceptar o rechazar invitaciones y salir de un grupo. Un grupo puede tener varios administradores. Si sale el único administrador, el miembro más antiguo pasa a serlo.
- **Pagos.** Gastos e ingresos dentro de un grupo, repartidos entre algunos o todos sus miembros:
  - **A partes iguales.** Cada parte se redondea hacia abajo al céntimo, y el creador del pago paga el céntimo que sobra. Por ejemplo, 67,67 entre dos son 33,83 para el otro miembro y 33,84 para el creador.
  - **Por importes exactos.** Cada miembro tiene un importe fijo, y el creador paga el resto.
- **Ciclo de las partes.** Quien debe marca su parte como saldada. La otra parte la confirma o la rechaza, y puede deshacer una confirmación. Cuando todas las partes están confirmadas, el pago pasa solo a `PAID`. Cada cambio de estado se guarda en el historial del pago: quién lo hizo, cuándo, y de qué estado a cuál.
- **Reglas de acceso.** Solo los miembros pueden ver un grupo, sus miembros y sus pagos. Solo quienes participan en un pago pueden actuar sobre sus partes. Solo el creador de un pago o un administrador del grupo pueden editarlo o borrarlo, y no después de que alguien haya saldado su parte.

## Tecnologías

Java 21, Spring Boot 4, Maven, Spring Web, Spring Data JPA, Spring Security, JWT (JJWT), BCrypt, Jakarta Validation, springdoc-openapi (Swagger UI), PostgreSQL, Flyway, JUnit 5, Mockito, Docker y GitHub Actions. Desplegado en Render, con la base de datos en Neon.

## Demo

https://github.com/user-attachments/assets/da6ac1ef-feff-407d-8497-56439a5466cc

## Cómo arrancarlo

Necesitas Java 21 y una base de datos PostgreSQL.

1. Crea una base de datos, por ejemplo `ingresos_y_gastos_db`.
2. Crea un archivo `.env` en la raíz del proyecto. Está en `.gitignore`, así que nunca llega al repositorio.

   ```properties
   DB_URL=jdbc:postgresql://localhost:5432/ingresos_y_gastos_db
   DB_USERNAME=tu_usuario
   DB_PASSWORD=tu_contraseña
   # Clave en Base64 de al menos 32 bytes
   JWT_SECRET=tu_secreto_en_base64
   ```

3. Arranca la API. Flyway crea las tablas la primera vez.

   ```bash
   ./mvnw spring-boot:run
   ```

4. Abre http://localhost:8080/swagger-ui/index.html. Crea un usuario con `POST /api/users`, inicia sesión con `POST /api/auth/login`, pulsa **Authorize** y pega el `accessToken`.

Con Docker, construye la imagen con `docker build -t sharex-api .` y arráncala con las mismas variables (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, y `PORT` si quieres otro puerto distinto de 8080).

## Endpoints

Todos los endpoints están bajo `/api` y necesitan la cabecera `Authorization: Bearer <accessToken>`, salvo el registro y `/api/auth`. En Swagger UI está el contrato completo, con cada petición y respuesta.

| Recurso | Endpoints |
|---|---|
| Autenticación | `POST /auth/login`, `POST /auth/refresh`, `POST /auth/logout` |
| Usuarios | `POST /users` (registro), `GET /users/{id}`, `GET /users/{id}/groups`, `GET /users/me/shares`, `POST /users/delete` |
| Grupos | `POST /groups`, `GET /groups/{id}`, `PUT /groups/{id}`, `DELETE /groups/{id}`, `GET /groups/{id}/members`, `GET /groups/{id}/payments?status=`, `POST /groups/{id}/leave`, `POST /groups/{id}/admin/{userId}/add`, `POST /groups/{id}/admin/{userId}/quit` |
| Invitaciones | `POST /invitations`, `GET /invitations`, `POST /invitations/{id}/accept`, `POST /invitations/{id}/reject` |
| Pagos | `POST /payments`, `GET /payments/{id}`, `PUT /payments/{id}`, `DELETE /payments/{id}`, `POST /payments/{id}/leave`, `GET /payments/{id}/history` |
| Partes | `GET /payments/{id}/shares`, `GET /payments/{id}/shares/{userId}`, `PATCH /payments/{id}/shares/{userId}/settle`, `/confirm`, `/reject`, `/undo` |

## Errores

Los errores usan el formato `ProblemDetail` (RFC 9457) y se gestionan en un solo sitio con `@RestControllerAdvice`.

| Código | Cuándo |
|---|---|
| 400 | El cuerpo de la petición no es válido, las partes suman más que el pago, o un miembro aparece dos veces |
| 401 | Email o contraseña incorrectos, token de acceso que falta, no es válido o ha caducado, o refresh token no válido |
| 403 | El usuario ha iniciado sesión pero no puede hacer esto: no es miembro del grupo, no participa en el pago, no es administrador, o intenta ver datos de otro usuario |
| 404 | El usuario, el grupo, la invitación, el pago o la parte no existen |
| 409 | El email ya existe, la invitación ya se respondió, el usuario ya es miembro, o la parte no está en el estado adecuado |

## Tests

```bash
./mvnw test
```

- **Tests unitarios** (JUnit 5 + Mockito): `PaymentShareServiceImplTest`, agrupados con `@Nested` por acción. Para saldar, rechazar y confirmar comprueban cada camino: que el pago o la parte no existan, que el usuario no participe en el pago, que la parte esté en un estado que no toca, que lo intente la persona equivocada, que la acción salga bien, y que el pago pase a `PAID` al confirmar la última parte. Deshacer solo tiene, de momento, el test de pertenencia al pago.
- **Test de contexto:** `IngresosYGastosApplicationTests` arranca la aplicación entera contra PostgreSQL y ejecuta las migraciones de Flyway.

GitHub Actions ejecuta `mvn verify` contra un servicio de PostgreSQL en cada pull request a `develop` y `main`. Render despliega `main` automáticamente.

## Decisiones de diseño

- **`BigDecimal` para el dinero.** `double` no puede guardar valores como 0,1 de forma exacta. Las partes iguales se redondean hacia abajo, y la parte del creador siempre es el total menos las demás, así que las partes siempre suman exactamente el importe del pago.
- **Token de acceso corto y rotación del refresh token.** El token de acceso dura 15 minutos. El refresh token dura 30 días, solo se puede usar una vez, y cada renovación devuelve una pareja nueva. La base de datos solo guarda un hash SHA-256 de cada refresh token, así que si se filtrara la tabla no daría tokens que funcionen. Cerrar sesión borra el token. Borrar la cuenta los borra todos, lo que cierra la sesión en todos los dispositivos.
- **401 y 403 significan cosas distintas.** 401 significa "tu token falta, no es válido o ha caducado", así la app sabe que tiene que renovarlo. 403 significa "has iniciado sesión, pero no puedes hacer esto", y siempre lleva un mensaje.
- **El usuario sale del token, nunca de la petición.** Los controladores obtienen el id del usuario del JWT con `@AuthenticationPrincipal`. Un cliente no puede hacerse pasar por otro usuario cambiando un id en el cuerpo.
- **Estados en lugar de banderas.** Las partes pasan por `PENDING → SETTLED → CONFIRMED`, y vuelven a `PENDING` si se rechazan o se deshace la confirmación. Cada cambio se comprueba contra el estado actual (409 si no encaja) y se guarda en el historial. Editar o borrar un pago se bloquea en cuanto alguien ha saldado, para que una edición posterior no pueda borrar el historial.
- **Las cuentas borradas se anonimizan, no se eliminan.** El usuario sale de todos sus grupos, y se reemplazan su nombre, su email y su contraseña. Los pagos y las partes antiguos siguen cuadrando para el resto del grupo.
- **Migraciones de base de datos con Flyway.** Scripts SQL versionados en `db/migration` crean y cambian las tablas. Hibernate solo comprueba que las tablas coinciden con las entidades (`ddl-auto: validate`).
- **Sin sesión abierta en la vista.** `open-in-view` está desactivado, así que la conexión a la base de datos se libera cuando termina el servicio, no después de escribir la respuesta. Las relaciones lazy se leen dentro de métodos `@Transactional` del servicio.
- **Un pool de conexiones que deja dormir a la base de datos.** El plan gratuito de Neon cuenta horas de cómputo mientras la base de datos está despierta. HikariCP no mantiene conexiones inactivas (`minimum-idle: 0`), así que cuando nadie usa la app el pool se vacía y Neon puede apagarse.
- **Configuración desde el entorno.** La base de datos y el secreto del JWT vienen de variables de entorno (o de un `.env` local), nunca del código. La misma imagen funciona en local, en CI y en Render.
