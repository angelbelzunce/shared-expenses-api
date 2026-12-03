# Sharex API

[![CI](https://github.com/angelbelzunce/shared-expenses-api/actions/workflows/ci.yaml/badge.svg)](https://github.com/angelbelzunce/shared-expenses-api/actions/workflows/ci.yaml)

[Versión en español](README.es.md)

The backend of **Sharex**, an app to share expenses and income within a group: who paid what, how it is split, and who still owes whom. I built it to practice what a real product backend needs: business rules with several states, permissions per role, exact money handling, JWT security with refresh tokens, database migrations, tests, Docker, CI and a real deployment. A Flutter mobile app uses it.

**Live API (Swagger UI):** https://sharex-api-tj5h.onrender.com/swagger-ui/index.html

> The API runs on Render's free plan. If nobody has used it for a while, the first request can take up to a minute while the service wakes up.

> **Out of scope:** this is a practice project. There are no push notifications yet, and the tests cover the share workflow, not the whole API.

## Features

- **Users and sessions.** Sign-up, login, a short access token (15 minutes) and a refresh token (30 days) that changes on every use, logout, and account deletion.
- **Groups.** Create, edit and delete groups, invite members by email, accept or reject invitations, and leave a group. A group can have several admins. If the only admin leaves, the oldest member becomes admin.
- **Payments.** Expenses and income inside a group, split among some or all of its members:
  - **Equal split.** Each share is rounded down to the cent, and the payment creator pays the cent left over. For example, 67.67 between two people is 33.83 for the other member and 33.84 for the creator.
  - **Exact amounts.** Each member gets a fixed amount, and the creator pays the rest.
- **Share workflow.** The person who owes marks their share as settled. The other side confirms it or rejects it, and can undo a confirmation. When every share is confirmed, the payment becomes `PAID` on its own. Each status change is saved in the payment's history: who did it, when, and from which status to which.
- **Access rules.** Only members can see a group, its members and its payments. Only the people in a payment can act on its shares. Only the creator of a payment or a group admin can edit or delete it, and not after someone has settled their share.

## Tech stack

Java 21, Spring Boot 4, Maven, Spring Web, Spring Data JPA, Spring Security, JWT (JJWT), BCrypt, Jakarta Validation, springdoc-openapi (Swagger UI), PostgreSQL, Flyway, JUnit 5, Mockito, Docker and GitHub Actions. Deployed on Render, with the database on Neon.

## Demo

https://github.com/user-attachments/assets/da6ac1ef-feff-407d-8497-56439a5466cc

## How to run it

You need Java 21 and a PostgreSQL database.

1. Create a database, for example `ingresos_y_gastos_db`.
2. Create a `.env` file in the project root. It is in `.gitignore`, so it never reaches the repository.

   ```properties
   DB_URL=jdbc:postgresql://localhost:5432/ingresos_y_gastos_db
   DB_USERNAME=your_user
   DB_PASSWORD=your_password
   # Base64 key of at least 32 bytes
   JWT_SECRET=your_base64_secret
   ```

3. Start the API. Flyway creates the tables the first time.

   ```bash
   ./mvnw spring-boot:run
   ```

4. Open http://localhost:8080/swagger-ui/index.html. Create a user with `POST /api/users`, log in with `POST /api/auth/login`, click **Authorize** and paste the `accessToken`.

With Docker, build the image with `docker build -t sharex-api .` and run it with the same variables (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, and `PORT` if you want a port other than 8080).

## Endpoints

Every endpoint is under `/api` and needs an `Authorization: Bearer <accessToken>` header, except sign-up and `/api/auth`. Swagger UI has the full contract, with every request and response.

| Resource | Endpoints |
|---|---|
| Auth | `POST /auth/login`, `POST /auth/refresh`, `POST /auth/logout` |
| Users | `POST /users` (sign-up), `GET /users/{id}`, `GET /users/{id}/groups`, `GET /users/me/shares`, `POST /users/delete` |
| Groups | `POST /groups`, `GET /groups/{id}`, `PUT /groups/{id}`, `DELETE /groups/{id}`, `GET /groups/{id}/members`, `GET /groups/{id}/payments?status=`, `POST /groups/{id}/leave`, `POST /groups/{id}/admin/{userId}/add`, `POST /groups/{id}/admin/{userId}/quit` |
| Invitations | `POST /invitations`, `GET /invitations`, `POST /invitations/{id}/accept`, `POST /invitations/{id}/reject` |
| Payments | `POST /payments`, `GET /payments/{id}`, `PUT /payments/{id}`, `DELETE /payments/{id}`, `POST /payments/{id}/leave`, `GET /payments/{id}/history` |
| Shares | `GET /payments/{id}/shares`, `GET /payments/{id}/shares/{userId}`, `PATCH /payments/{id}/shares/{userId}/settle`, `/confirm`, `/reject`, `/undo` |

## Errors

Errors use the `ProblemDetail` format (RFC 9457), handled in one place with `@RestControllerAdvice`.

| Status | When |
|---|---|
| 400 | The request body is not valid, the shares add up to more than the payment, or a member appears twice |
| 401 | Wrong email or password, a missing, invalid or expired access token, or an invalid refresh token |
| 403 | The user is logged in but can't do this: not a member of the group, not in the payment, not an admin, or trying to see another user's data |
| 404 | The user, group, invitation, payment or share does not exist |
| 409 | The email already exists, the invitation was already answered, the user is already a member, or the share is not in the right status |

## Tests

```bash
./mvnw test
```

- **Unit tests** (JUnit 5 + Mockito): `PaymentShareServiceImplTest`, grouped with `@Nested` by action. For settle, reject and confirm they check every path: the payment or share doesn't exist, the user isn't in the payment, the share is in the wrong status, the wrong person tries the action, the action succeeds, and the payment becomes `PAID` when the last share is confirmed. Undo only has the membership test for now.
- **Context test:** `IngresosYGastosApplicationTests` starts the whole application against PostgreSQL and runs the Flyway migrations.

GitHub Actions runs `mvn verify` against a PostgreSQL service on every pull request to `develop` and `main`. Render deploys `main` automatically.

## Design decisions

- **`BigDecimal` for money.** `double` can't store values like 0.1 exactly. Equal shares are rounded down, and the creator's share is always the total minus the others, so the shares always add up to the exact amount of the payment.
- **Short access token and refresh token rotation.** The access token lasts 15 minutes. The refresh token lasts 30 days, can be used only once, and each refresh returns a new pair. The database stores only a SHA-256 hash of each refresh token, so a leaked table doesn't give working tokens. Logout deletes the token. Deleting an account deletes all of them, which closes the session on every device.
- **401 and 403 mean different things.** 401 means "your token is missing, invalid or expired", so the app knows it must refresh it. 403 means "you are logged in, but you can't do this", and it always comes with a message.
- **The user comes from the token, never from the request.** Controllers get the user id with `@AuthenticationPrincipal` from the JWT. A client can't act as another user by changing an id in the body.
- **Statuses instead of flags.** Shares go through `PENDING → SETTLED → CONFIRMED`, and back to `PENDING` on a rejection or an undo. Each change is checked against the current status (409 if it doesn't fit) and saved in the history. Editing or deleting a payment is blocked once someone has settled, so the history can't be wiped by a later edit.
- **Deleted accounts are anonymized, not removed.** The user leaves all their groups, and their name, email and password are replaced. Old payments and shares still add up for the rest of the group.
- **Database migrations with Flyway.** Versioned SQL scripts in `db/migration` create and change the tables. Hibernate only checks that the tables match the entities (`ddl-auto: validate`).
- **No open session in view.** `open-in-view` is off, so the database connection is released when the service finishes, not after writing the response. Lazy relations are read inside `@Transactional` service methods.
- **A connection pool that lets the database sleep.** Neon's free plan charges compute hours while the database is awake. HikariCP keeps no idle connections (`minimum-idle: 0`), so when nobody uses the app the pool empties and Neon can scale to zero.
- **Configuration from the environment.** The database and the JWT secret come from environment variables (or a local `.env`), never from the code. The same image runs locally, in CI and on Render.
