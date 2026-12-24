# ClaseYa — Seguridad (tal como está implementada)

El estado de cada regla es **IMPLEMENTADO** salvo que diga **FUTURO**. Documenta el comportamiento
real; ver el paquete `security` y `SecurityConfig`.

## Autenticación

- JWT sin estado. `POST /api/auth/register` (solo STUDENT/TEACHER; ADMIN no puede
  auto-registrarse) crea una cuenta `PENDING`; `POST /api/auth/login` autentica email+password a
  través del `AuthenticationManager` de Spring Security → `DaoAuthenticationProvider` con
  `AppUserDetailsService` + `BCryptPasswordEncoder`, y devuelve `{user, expiresIn}` + cookie
  `CLASEYA_SESSION` (`HttpOnly`, `Secure`, `SameSite`). El JWT no viaja en el body. Desde AUTH-004
  la vida por defecto es **12 h** (`JWT_EXPIRATION`).
- **Ciclo de cuenta**: solo `status = ACTIVE` puede autenticarse. Las cuentas
  `PENDING`/`INACTIVE`/`SUSPENDED` se tratan como deshabilitadas (`AppUserDetails.isEnabled()`),
  por lo que un token ya emitido se rechaza en el siguiente request (el filtro recarga el usuario
  en cada petición).
- **Decisiones de seguridad IMPLEMENTADAS**: sin sesión HTTP de servidor
  (`SessionCreationPolicy.STATELESS`); cookie de sesión `HttpOnly` para el navegador (Bearer queda
  para la suite de integración/tooling); CSRF por doble submit (`X-XSRF-TOKEN`) para requests
  autenticados por cookie; un request con `Authorization: Bearer` queda exento de CSRF y se
  autentica solo con ese token, ignorando la cookie (CR-04);
  `GET /api/auth/me` resuelve el rol sin claims de rol; un único mensaje genérico de login
  (anti-enumeración).
- **AUTH-001 (implementado)**: el registro por contraseña queda `PENDING` hasta que el dueño abre
  un enlace de activación de un solo uso (token SHA-256, TTL 24 h). `POST /api/auth/activate`,
  reenvío genérico `202`, y activación manual por ADMIN. Sin un transporte de email configurado
  (SMTP o Brevo), el registro responde `503` y no crea la cuenta. Desde REVIEW2-002 (`ADR-029`) el
  email **no se envía dentro de la transacción**: el
  token se guarda (solo el hash) y se encola `ACTIVATION` en `notification_outbox`; el worker entrega
  después del commit y borra el token crudo del payload al llegar a `SENT`/`DEAD`.
- **AUTH-004 (implementado)**: el JWT lleva `ver` (versión de sesión del usuario). Logout y reset
  de contraseña incrementan `users.session_version`; un token con versión vieja no autentica, sin
  una consulta extra (la versión viene con la fila `users` que el filtro ya carga). El logout
  invalida todas las sesiones de la cuenta y borra la cookie. Ambos eventos también dan por usados
  los enlaces de mensaje pendientes (`message_link_tokens`), porque cada uno es un login sin
  contraseña (CR-02, revisión de código 2026-12-24).
- **FUTURO**: refresh tokens con rotación, MFA, otros proveedores sociales.
- **Google OAuth (OAUTH-001, implementado)**: `POST /api/auth/google` valida el `id_token` de
  Google (firma/JWKS, `iss`, `aud`, `exp`, `email_verified`) y vincula por `users.google_sub`
  (único). Nuevos por Google = `ACTIVE`; una cuenta password solo se vincula si está `ACTIVE` y su
  email coincide con el email verificado de Google; cuentas `PENDING`/`INACTIVE`/`SUSPENDED` nunca
  se activan vía Google. Sin tokens de Google persistidos; sin `client_secret` en el SPA.
- **Links de contacto (REVIEW2-002)**: `POST /api/auth/message-link` canjea un token de un solo uso
  (SHA-256, TTL 7 días, `message_link_tokens`) por la cookie de sesión. Todos los fallos devuelven
  el mismo 400; el endpoint comparte el bucket de login por IP; el SPA borra el token de la URL al
  leerlo. El token no contiene datos del estudiante ni de la conversación.

## Contraseñas y secretos

- Contraseñas hasheadas con BCrypt; solo se guarda `password_hash`. Nunca se loguea ni se devuelve.
- Política de alta (AUTH-002): mínimo 10 caracteres, al menos una letra y un dígito, máximo 72 bytes
  UTF-8 (límite real de BCrypt). El registro responde **202 genérico** para no enumerar cuentas.
- **Contenedor (OPS-002):** la imagen final corre como usuario `app` (no-root), declara
  `HEALTHCHECK` contra `/actuator/health` y arranca la JVM con `-XX:MaxRAMPercentage=75`. La
  configuración local (`application-local.yml`, `.env`) queda fuera del contexto de build.
- **Evidencia (STOR-001):** bucket privado S3/R2 (`storage_key`); con `SCAN_ENABLED=true`, ClamAV
  INSTREAM antes de guardar (infectado → 400, escáner caído → 503). Sin escáner configurado la
  evidencia se guarda sin analizar, porque el default es `false`. Sin exponer la key al navegador;
  las filas legacy en `bytea` se leen con dual-read. Sin URLs prefirmadas en esta fase.
- **Guard de arranque (CFG-01):** `ProductionConfigValidator` impide arrancar fuera de
  `local`/`test` si `SCAN_ENABLED` o `CAPTCHA_ENABLED` no son `true`, o si `DEMO_SEED` es `true`.

## Observabilidad

- `RequestIdFilter` asigna `X-Request-Id` a cada request: acepta uno entrante solo si cumple
  `[A-Za-z0-9._-]{8,128}` (evita inyección de headers/logs) y si no genera un UUID. El id viaja en
  la respuesta y en el MDC (`requestId`), que el patrón de logs incluye.
- `LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs` habilita logs JSON en producción (Spring Boot).
- `GET /actuator/health` es público y no muestra detalles. `GET /actuator/metrics` (Micrometer) es
  **ADMIN-only**; el resto de `/actuator/**` no está expuesto. **Pendientes de infraestructura:**
  Prometheus, trazas distribuidas y alertas.
- `JWT_SECRET`/`JWT_EXPIRATION`/`DB_*`/`FRONTEND_URL` vienen de variables de entorno.
  `application.yml` tiene defaults **solo de desarrollo**; no son secretos de producción.
- Claims del JWT mínimos: `sub` (id de usuario), `jti` (único), `iat`, `exp` y `ver` (versión de
  sesión, AUTH-004). **Sin email, nombre ni rol**: el backend recarga usuario y authorities desde
  la base en cada request.
- Cookies: `CLASEYA_SESSION` (`HttpOnly`, `Secure` configurable, `SameSite` configurable) y
  `XSRF-TOKEN` (`HttpOnly`) para el doble submit. Variables `COOKIE_SECURE` /
  `COOKIE_SAME_SITE`; ver ADR-020. En producción el SPA y el API se sirven bajo el mismo origen
  (proxy `/api` en Vercel, ADR-022): una cookie `SameSite=Lax` cross-site no llega y el login
  responde `403 Access denied`.
- Cabeceras del API: `X-Content-Type-Options: nosniff`, `X-Frame-Options: DENY`,
  `Referrer-Policy: no-referrer` y `Permissions-Policy` con cámara/micrófono/geolocalización/pagos
  deshabilitados. El HTML versiona `_headers` y una CSP (SEC-002).
- La función de prerender de `SEO-001` agrega sus propios headers de seguridad (`X-Frame-Options`,
  `Referrer-Policy`, `Permissions-Policy` y `frame-ancestors 'none'`) porque `_headers` no aplica a
  funciones. El JSON-LD inline se autoriza con `'sha256-<hash>'` en el `script-src` de la CSP; no se
  usa `'unsafe-inline'` ni un nonce reutilizado desde una respuesta cacheada.

## Autorización

Authorities: `ROLE_STUDENT`, `ROLE_TEACHER`, `ROLE_ADMIN` (mapeo único en `AppUserDetails`).

| Área | Regla (SecurityConfig, en orden) |
|------|----------------------------------|
| `POST /api/auth/**`, `GET /actuator/health` | permitAll |
| Lecturas del catálogo académico (`GET /api/universities/**`, `academic-units`, `careers`, `subjects`, `career-subjects`) | públicas |
| Escrituras del catálogo (POST/PUT/DELETE sobre lo anterior) | `ADMIN` |
| `GET /api/teachers`, `GET /api/teachers/{id}` (descubrimiento público) | públicas (ACTIVE + anuncio publicado, D1; aplicado en backend) |
| `GET /sitemap.xml`, `GET /sitemaps/**` (SEO-001) | públicas (solo profesores D1; sin sesión) |
| `/api/teachers/me*` y rutas de perfil propio | `TEACHER` o `ADMIN` |
| `/api/students/**` | `STUDENT` o `ADMIN` |
| `/api/favorites/**` | `STUDENT` |
| `POST /api/conversations` | `STUDENT` |
| `/api/conversations/**` | `STUDENT` o `TEACHER` (validación de participante adentro) |
| `POST /api/reports`, `/api/blocks/**` | `STUDENT` o `TEACHER` (actor desde la sesión) |
| `GET /api/teachers/{id}/reviews` | pública (profesor visible) |
| `GET /api/teachers/{id}/reviews/me`, `POST /api/teachers/{id}/reviews`, `PUT /api/reviews/{id}` | `STUDENT` |
| `POST /api/reviews/{id}/response` | `TEACHER` (dueño del perfil reseñado) |
| `/api/admin/reviews/**`, `/api/admin/reports/**` | `ADMIN` |
| cualquier otro `/api/**` | autenticado |

Los matchers de seguridad se evalúan en orden (las rutas literales `/me` preceden al wildcard
público).

## Ownership

- La identidad que actúa siempre es `CurrentUser.id()` desde el `SecurityContext`; el cliente nunca
  envía `userId`/`studentId`/`senderId`/`participantIds`.
- El alcance del recurso es por usuario autenticado (`/me`, "mis favoritos", "mis conversaciones");
  los borrados son por dueño+objetivo, nunca por un id crudo de fila expuesto a otros.
- Quien no participa de una conversación recibe **404** (no se revela su existencia).
- Una opinión ajena se comporta como **404** para editar/responder; el autor sale de `CurrentUser`,
  nunca del body. El profesor solo responde opiniones de su propio perfil.

## Visibilidad pública (aplicada en backend)

Los resultados de búsqueda, el detalle, los favoritos, el contacto y la disponibilidad solo incluyen
profesores con `user.status = ACTIVE` **y** el anuncio publicado (D1, TEACHER-001): nombre, bio, al
menos una materia activa, una modalidad y una ventana de disponibilidad. La verificación **no** es
condición de existencia: solo agrega el distintivo de confianza. Cualquier otro caso se comporta como
404. La regla tiene una única definición (`TeacherSpecifications.visible()` y
`TeacherVisibilityService`) y se aplica en el backend, nunca delegada al frontend.

`SEO-001` reutiliza esa misma regla para el sitemap y para el HTML prerenderizado. Un profesor
oculto no aparece en el sitemap, no se renderiza en `/profesores/:id` y la respuesta es un 404 real
sin datos. El prerender no hace sniffing de `User-Agent`: crawler y navegador reciben el mismo HTML
(evita cloaking). La única diferencia es que el navegador ejecuta el SPA después.

## Datos sensibles

Los DTOs públicos y personales nunca incluyen emails, direcciones, coordenadas exactas, tokens,
hashes ni campos internos. La ubicación exacta solo se usa internamente para distancia geo. El HTML
de SEO y el JSON-LD (`Person`, `Service`, `AggregateRating`) usan exclusivamente campos públicos del
DTO; los tests escanean la salida y fallan si aparece cualquiera de esos datos.

## Errores

401 → `RestAuthenticationEntryPoint` (`ApiError` JSON); 403 → `RestAccessDeniedHandler`;
errores de método/validación/recurso → `GlobalExceptionHandler`. Sin stack traces/SQL.
SUSPENDED/INACTIVE no pueden autenticarse, por lo que las rutas protegidas responden 401; los
datos históricos (conversaciones, favoritos, perfiles) nunca se borran para cuentas deshabilitadas.

## Rate limiting y anti-abuso (RATE-001, IMPLEMENTADO)

Limitador de token buckets **en memoria y por instancia** (Bucket4j `bucket4j_jdk17-core`), aplicado
en un filtro de Spring Security después del JWT y antes de la autorización:

| Scope | Clave | Default |
|---|---|---|
| Login | IP | 30/min |
| Login | email normalizado | 5 fallos/15 min (se resetea con login exitoso) |
| Registro | IP | 20/h |
| Google login | IP | 30/min |
| Crear conversación | usuario | 10/h |
| Crear reporte o bloqueo | usuario | 10/h (mismo bucket que contacto) |
| Enviar mensaje | usuario | 60/min |
| Subir evidencia | usuario | 20/h |

- Las requests bloqueadas reciben **429** con `ApiError` genérico, `Retry-After` y `Cache-Control:
  no-store`.
- Las claves se derivan con SHA-256 + salt por proceso; no se persisten ni se loguean IPs/emails
  crudos (solo scope + hash truncado).
- `security.rate-limit.trust-forwarded-headers` debe quedar en `false` si la app puede recibir
  tráfico directo; activarlo solo detrás de un proxy que saneé el header.
- Si la evaluación del limitador falla, la request se permite y se registra `ERROR` (fail-open); el
  limitador es defensa en profundidad.
- El store está acotado por `maxEntries`; al llegar al tope elimina un batch aproximado (10 %) sin
  copiar ni ordenar todo el mapa. La limpieza de expirados corre en un scheduler periódico.
- **Limitación:** al ser en memoria, con N instancias el límite efectivo puede ser N veces el
  configurado. La versión distribuida (Redis) queda fuera de alcance hasta una spec futura.

## CORS

Restringido a `cors.allowed-origins` (`FRONTEND_URL`, default
`http://localhost:3000,http://localhost:5173`); métodos, headers
`Authorization`/`Content-Type`/`X-XSRF-TOKEN`; credenciales permitidas; sin wildcard.

## FUTURO (documentado, no implementado)

Rate limiting **distribuido** (Redis); refresh tokens; revocación server-side de JWT (`jti`);
MFA; panel de moderación de anuncios; transporte WebSockets (reutiliza
los services existentes).
