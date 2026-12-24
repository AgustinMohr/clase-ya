# ClaseYa — Arquitectura (tal como está implementada)

Backend monolítico (modular) para conectar estudiantes universitarios con profesores particulares.
Este documento describe la arquitectura **actual y real**. Todo cambio de arquitectura futuro
requiere un ADR.

## Forma

- **Java 17 / Spring Boot 4.2 / Maven** (`ADR-035`), un único artefacto desplegable bajo `com.claseya`.
- **Monolito modular**: el código se agrupa por paquetes de dominio; un solo contexto de Spring,
  una sola base de datos.
- Capas dentro de cada módulo: `controller` (solo HTTP) → `service` (reglas de negocio,
  `@Transactional`) → `repository` (Spring Data JPA) → PostgreSQL. `dto` contiene records.
- Los controllers nunca contienen reglas de negocio ni consultas JPA; las entidades nunca se
  devuelven directamente.

## Módulos

| Paquete | Responsabilidad | Usa |
|---------|-----------------|-----|
| `model` | Entidades JPA + `model.enums` | — (hoja) |
| `common` | `exception` (`ApiError`, `GlobalExceptionHandler`, excepciones tipadas), `dto` (`SearchResultPage`), `util` (`SlugUtils`, `Hashes`) | model |
| `user` | `UserRepository` | model |
| `security` | Cadena de filtros, `JwtService`, `JwtAuthenticationFilter`, `AppUserDetails(Service)`, `CurrentUser`, handlers JSON 401/403, rate limiting y validadores de arranque | model, common, user |
| `auth` | Registro/login (BCrypt vía `AuthenticationManager`), activación por email, CAPTCHA y directorio admin de cuentas | user, security, notification, common |
| `oauth` | Login con Google (validación de ID token y vinculación por `google_sub`) | auth, security, user |
| `academic` | Catálogo: CRUD de University, AcademicUnit, Career, Subject, CareerSubject | model, common |
| `student` | `StudentProfile` + repositories usados en otros módulos | model, common, academic(repos), user, security |
| `teacher` | Perfil/educación/materias/modalidades del profesor, anuncio, búsqueda y detalle públicos, visibilidad D1, `TeacherSummaryAssembler`, puertos y sitemap público | model, common, academic(repos/service), security, user |
| `availability` | Disponibilidad declarada semanal | model, teacher(repos/visibilidad) |
| `favorite` | Favoritos de estudiantes | model, common, student(repo), teacher(repos/assembler/dto) |
| `messaging` | Conversaciones, participantes, mensajes, estado de lectura y contacto inicial | model, common (incl. `common.dto.SearchResultPage`), user, student(repo), teacher(repo), notification, safety |
| `review` | Opiniones 1..5, respuesta del profesor, moderación admin y agregados de rating | model, common, student(repo), teacher(repo/service), messaging(repos), user |
| `safety` | Reportes de usuarios, cola admin y bloqueo bidireccional de contacto/mensajes | model, common, user, security |
| `notification` | Outbox transaccional, worker, SMTP/Brevo y links de contacto de un solo uso | model, user |
| `verification` | Evidencia documental, validación PDF, escaneo, storage y decisiones de verificación | model, teacher, user, common |
| `bootstrap` | `DemoDataSeeder` (solo perfil local) | Spring JDBC |

Notas sobre reuso real entre módulos: `favorite` y `messaging` reutilizan
`common.dto.SearchResultPage` (forma genérica de página) y `favorite` reutiliza
`teacher.service.TeacherSummaryAssembler` para las tarjetas públicas de profesor. Es intencional y
se mantiene a nivel service/DTO; los repositories no se alcanzan cruzando controllers.
Módulos incorporados después de la primera versión: `oauth` (Google ID token), `verification`
(evidencia y decisiones), `review` (opiniones y rating), `notification` (outbox SMTP/Brevo),
`safety` (reportes y bloqueo) y
`bootstrap` (seed demo). El detalle de endpoints y flujos está en el `README.md` y en las specs (`docs/specs/`); la seguridad,
en `docs/architecture/security.md`.

## Capa de SEO (SEO-001)

- El backend expone `GET /sitemap.xml` (índice) y `GET /sitemaps/static.xml` /
  `GET /sitemaps/teachers-{n}.xml` (chunks de 10.000). Se generan con
  `TeacherSpecifications.visible()`, la misma regla D1 que la búsqueda.
- En Vercel, `frontend/middleware.ts` intercepta solo `/`, `/buscar` y `/profesores/:id` y reescribe
  a `frontend/api/seo.ts`. Esa función pide los datos públicos al backend e inyecta metadatos,
  JSON-LD y contenido principal en el `index.html` construido.
- **No hay SSR con hidratación**: el SPA sigue montando sobre `#root` y reemplaza el HTML del
  servidor. Las rutas privadas siguen siendo client-only. La decisión está en `ADR-034`.
- Si la función falla, devuelve el shell del SPA con metadatos por defecto (fail-open). La API y el
  sitemap no dependen de Vercel.

## Flujo de request (autenticado)

```
HTTP request
  → Cadena de filtros de Spring Security (JWT sin estado)
      JwtAuthenticationFilter: lee la cookie CLASEYA_SESSION (o "Authorization: Bearer"),
      valida firma+expiración, recarga el usuario por id, exige status=ACTIVE,
      setea el SecurityContext; los writes con cookie exigen CSRF (X-XSRF-TOKEN)
  → Controller (mapea HTTP + @Valid)
  → Service (@Transactional; valida ownership/invariantes)
  → Repository (Spring Data / JPQL) → PostgreSQL
  → Respuesta: records DTO
```

Las peticiones no autenticadas/prohibidas no llegan a controllers: la cadena de filtros o el
`AuthorizationFilter` producen un `ApiError` JSON vía `RestAuthenticationEntryPoint` (401) y
`RestAccessDeniedHandler` (403).

## Identidad

El usuario que actúa se resuelve desde el `SecurityContext` con `security.CurrentUser`
(`id()`, `principal()`). `AppUserDetails` envuelve `User`; las authorities son `ROLE_<ROLE>`; solo
las cuentas `ACTIVE` están "enabled". Controllers/services nunca aceptan identidad provista por el
cliente para decidir *quién* actúa.

## Persistencia

- El schema lo define Flyway (`src/main/resources/db/migration/V1..V25`); Hibernate corre con
  `spring.jpa.hibernate.ddl-auto=validate`.
- Las entidades viven en `model`; cada asociación se mapea del lado owning (`@ManyToOne`/
  `@OneToOne` + `@JoinColumn`), las relaciones N:M son entidades join explícitas (sin
  `@ManyToMany`).
- Timestamps `timestamptz` (UTC) ↔ `Instant`; PK UUID.
- Ver `docs/architecture/database.md`.

## Manejo de errores

`common.exception.GlobalExceptionHandler` (@RestControllerAdvice) mapea excepciones tipadas a un
`ApiError {timestamp, status, error, message, path, fieldErrors?}` uniforme:
400 validación/`BadRequest`/`InvalidAssociation`/`InvalidRole`, 401 credenciales inválidas /
autenticación, 403 `AccessDenied`, 404 `ResourceNotFound`, 405 método no permitido, 409
`Conflict`/email duplicado/`DataIntegrityViolation`. `HttpMessageNotReadable` → 400. Nunca llegan
stack traces ni SQL al cliente.

## Notas del estado actual (no corregidas aquí)

- Existen algunos helpers sin uso (`TeacherSearchService.defaultSize()`,
  `FavoriteService.defaultSize()`).
- `SearchResultPage` se movió a `common.dto` para romper el ciclo `academic ↔ teacher`;
  `TeacherSummaryResponse` sigue en `teacher.dto` porque es una tarjeta de presentación del dominio
  docente.
- Ciclos `teacher ↔ availability`, `teacher ↔ verification` y `academic ↔ teacher` resueltos;
  `ArchitectureTest` (ArchUnit) los vigila. `ADR-028` opción A parcial: `/me` usa el principal y
  los perfiles usan `@EntityGraph`; el filtro mantiene una consulta por request para revocación
  inmediata y falta la medición HTTP de 100 requests.
- `application.yml` trae defaults **solo de desarrollo** para DB y `jwt.secret` (documentado;
  producción debe sobreescribirlos vía entorno).
