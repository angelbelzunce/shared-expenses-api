# Sharex API

REST API for **Sharex**, an app to share expenses and income within groups: who paid what, how it is split, and who still owes whom.

Built with Spring Boot 4 and Java 21, secured with JWT, deployed on Render with a PostgreSQL database on Neon, and consumed by a Flutter mobile app.

**Live API docs (Swagger UI):** https://sharex-api-tj5h.onrender.com/swagger-ui/index.html

> Hosted on Render's free plan: if the service is asleep, the first request can take up to a minute.

## Features

- **Users and authentication.** Sign-up, login with a short-lived access token (15 min) and a refresh token (30 days) with rotation, logout, and account deletion with anonymization.
- **Groups.** Create, edit and delete groups, invite members by email, accept or reject invitations, and leave a group. A group can have several admins. When the only admin leaves, the oldest member is promoted automatically.
- **Payments.** Expenses and income inside a group, split among a chosen subset of members:
  - **Equal split**: shares are rounded down to the cent and the payment creator pays the remaining cent, so the shares always add up to the total.
  - **Exact amounts**: each participant gets a fixed amount and the creator covers the rest.
- **Share lifecycle.** Each participant's share follows a small workflow: the debtor marks it as settled, and the creditor confirms or rejects it (and can undo a confirmation). A payment becomes `PAID` automatically when every share is confirmed. Every status change is stored in a per-payment history (who, when, from → to).
- **Access rules.** Only group members can see a group, its members and its payments; only participants can act on a payment's shares; editing and deleting are limited to the payment creator or a group admin, and are blocked once someone has settled their share.

## Tech stack

| Area | Technology |
| --- | --- |
| Language and framework | Java 21, Spring Boot 4 (Web MVC, Data JPA, Validation, Security) |
| Database | PostgreSQL, Flyway migrations, Hibernate in `validate` mode |
| Security | Stateless JWT (jjwt), BCrypt, SHA-256-hashed refresh tokens |
| API docs | springdoc-openapi (OpenAPI 3 + Swagger UI) |
| Tests | JUnit 5, Mockito |
| CI/CD | GitHub Actions on every pull request (build + tests against a PostgreSQL service); Render auto-deploys `main` |
| Infrastructure | Docker (multi-stage build), Render, Neon |

## Architecture

The code follows a classic layered structure:

- `controller`: REST endpoints. The authenticated user's id is injected with `@AuthenticationPrincipal`; it never comes from the request body.
- `service`: business rules and permission checks, behind interfaces (`service/impl`).
- `repository`: Spring Data JPA repositories, with derived queries and JPQL where needed.
- `entity`, `dto`, `mapper`: JPA entities are never exposed; requests and responses are Java records, mapped by hand.
- `exception`: domain exceptions translated by a global handler into RFC 7807 `ProblemDetail` responses with the right status code (400, 401, 403, 404, 409).
- `security`: the JWT service and the authentication filter.

## Design decisions

- **Refresh token rotation.** Refresh tokens are stored hashed (SHA-256), are single-use, and each refresh returns a new pair. Logout revokes the token; deleting an account revokes all of them.
- **401 vs 403.** A missing, invalid or expired token returns `401`, so clients know they must refresh. `403` is reserved for authenticated users without permission and always carries a message.
- **Money with `BigDecimal`.** All amounts use `BigDecimal` with explicit rounding, so shares always add up exactly to the payment amount.
- **Schema owned by Flyway.** Migrations create and change the tables; Hibernate only validates that entities match the schema.
- **Account deletion without breaking history.** Deleted users are anonymized instead of removed, so past payments and shares remain consistent for the rest of the group.
- **Serverless-friendly connection pool.** HikariCP keeps no idle connections (`minimum-idle: 0`), letting the Neon database scale to zero when the API is not in use.
- **No open session in view.** `open-in-view` is disabled: lazy relations are loaded inside service transactions, never while rendering the response.

## API overview

All endpoints are under `/api` and require a `Bearer` access token, except sign-up and the `/api/auth` endpoints. The full contract, with request and response schemas, is in Swagger UI.

| Resource | Endpoints |
| --- | --- |
| Auth | `POST /auth/login`, `POST /auth/refresh`, `POST /auth/logout` |
| Users | `POST /users` (sign-up), `GET /users/{id}`, `GET /users/{id}/groups`, `GET /users/me/shares`, `POST /users/delete` |
| Groups | `POST /groups`, `GET /groups/{id}`, `PUT /groups/{id}`, `DELETE /groups/{id}`, `GET /groups/{id}/members`, `GET /groups/{id}/payments?status=`, `POST /groups/{id}/leave`, `POST /groups/{id}/admin/{userId}/add`, `POST /groups/{id}/admin/{userId}/quit` |
| Invitations | `POST /invitations`, `GET /invitations`, `POST /invitations/{id}/accept`, `POST /invitations/{id}/reject` |
| Payments | `POST /payments`, `GET /payments/{id}`, `PUT /payments/{id}`, `DELETE /payments/{id}`, `POST /payments/{id}/leave`, `GET /payments/{id}/history` |
| Shares | `GET /payments/{id}/shares`, `GET /payments/{id}/shares/{userId}`, `PATCH /payments/{id}/shares/{userId}/settle`, `.../confirm`, `.../reject`, `.../undo` |

## Running locally

Requirements: Java 21 and a PostgreSQL database.

1. Create a database, for example `ingresos_y_gastos_db`.
2. Create a `.env` file in the project root (it is git-ignored):

   ```properties
   DB_URL=jdbc:postgresql://localhost:5432/ingresos_y_gastos_db
   DB_USERNAME=your_user
   DB_PASSWORD=your_password
   # Base64-encoded key of at least 32 bytes
   JWT_SECRET=your_base64_secret
   ```

3. Start the API. Flyway creates the schema on first run.

   ```bash
   ./mvnw spring-boot:run
   ```

4. Open http://localhost:8080/swagger-ui/index.html, create a user with `POST /api/users`, log in with `POST /api/auth/login`, and use **Authorize** with the returned access token.

To run the tests:

```bash
./mvnw test
```

With Docker, build the image with `docker build -t sharex-api .` and run it passing the same variables (`DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, `JWT_SECRET`, and optionally `PORT`).

## Author

Ángel Belzunce, [@angelbelzunce](https://github.com/angelbelzunce)
