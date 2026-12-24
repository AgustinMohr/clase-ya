# ClaseYa

[![CI](https://github.com/AgustinMohr/clase-ya/actions/workflows/ci.yml/badge.svg)](https://github.com/AgustinMohr/clase-ya/actions/workflows/ci.yml)

**Directorio y contacto seguro entre estudiantes y profesores particulares.**

ClaseYa ayuda a estudiantes de todas las edades —y a sus padres, madres o tutores— a encontrar
profesores particulares de la materia y la zona que necesitan. El alumno busca, compara perfiles y
**contacta** al profesor; la coordinación de fecha, hora y pago se acuerda entre las partes.

ClaseYa **no** gestiona reservas, agendas ni pagos: es un punto de encuentro con un contacto
protegido y mensajería interna, pensado para evitar exponer datos personales.

- **Estado:** en preparación para una beta cerrada. Las funcionalidades principales están implementadas;
  quedan abiertos puntos de operación y seguridad antes del lanzamiento público (ver
  [Estado y próximos pasos](#10-estado-y-próximos-pasos)).
- **Ramas:** `main` = producción (protegida: solo por PR y con la CI en verde); `dev` = integración y pruebas. Las ramas de trabajo
  (`feat/...`, `fix/...`) son cortas y se borran al integrarse a `dev`.
- **Repositorio:** https://github.com/AgustinMohr/clase-ya

---

## Índice

1. [¿Qué es ClaseYa?](#1-qué-es-claseya)
2. [Funcionalidades](#2-funcionalidades)
3. [Tecnologías](#3-tecnologías)
4. [Arquitectura y comunicación](#4-arquitectura-y-comunicación)
5. [Seguridad](#5-seguridad)
6. [Flujo de uso](#6-flujo-de-uso)
7. [Instalación y ejecución local](#7-instalación-y-ejecución-local)
8. [Pruebas y calidad](#8-pruebas-y-calidad)
9. [Estructura del proyecto](#9-estructura-del-proyecto)
10. [Estado y próximos pasos](#10-estado-y-próximos-pasos)
11. [Autor y repositorio](#11-autor-y-repositorio)

---

## 1. ¿Qué es ClaseYa?

### El problema

Encontrar un profesor particular de confianza suele resolverse en grupos de mensajería o
recomendaciones informales: poca información verificable, precios poco claros y el riesgo de dejar
datos de contacto personales en cualquier lado. Por otro lado, un docente que quiere publicar su
servicio no tiene un canal ordenado para mostrarse por materia y zona.

### La propuesta

ClaseYa reúne en un solo lugar el **anuncio del profesor** (materias, precio por hora, modalidad,
zona y disponibilidad) y un **buscador por materia**. Cuando un estudiante decide avanzar, inicia un
**contacto** que abre una **conversación interna**: las partes se escriben dentro de la plataforma
sin compartir emails, teléfonos ni direcciones.

### Público objetivo

| Usuario | Qué hace |
|---|---|
| **Visitante** | Busca por materia y explora perfiles sin cuenta. Para contactar necesita registrarse. |
| **Estudiante** | Primaria, secundaria, terciario/universidad o adulto que aprende un idioma o una herramienta. |
| **Padre / madre / tutor** | Gestiona la búsqueda y el contacto en nombre de un menor. La cuenta la maneja el adulto. |
| **Profesor** | Publica su anuncio, declara disponibilidad y responde los contactos. |
| **Administración** | Modera, mantiene el catálogo académico y revisa las credenciales de los profesores. |

### Estado actual

El proyecto se construye de forma incremental con **spec-driven development**: cada capacidad nueva
comienza como spec en `docs/specs/`, se implementa con tests y recién después se considera
terminada. El repositorio (código, specs, ADRs y docs) es la única fuente de verdad.

Hoy conviven piezas **ya implementadas** (autenticación, perfiles, búsqueda, favoritos, mensajería,
verificación documental, opiniones/rating, reportes y bloqueos) con piezas **no implementadas**
(notificaciones in-app, MFA y refresh tokens). No es un producto
terminado.

---

## 2. Funcionalidades

### Implementadas

**Descubrimiento y perfiles públicos**
- Landing con buscador por materia y acceso a las materias más buscadas.
- Búsqueda pública de profesores por materia (sin distinguir acentos) con filtros por **ciudad**,
  **modalidad** (Online / Presencial), **calificación** mínima, **rango de precio por hora** y
  **“Solo verificados”**, con paginación.
- Tarjetas de profesor: foto, nombre, rating, ciudad, precio por hora, modalidades y materias.
- Perfil público del profesor: bio, materias, disponibilidad semanal declarada, formación,
  distintivo **Verificado / No verificado** y botón **Contactar**.
- Páginas de términos, privacidad y ayuda; sitemap y prerender de las rutas públicas para buscadores.

**Cuenta y acceso**
- Registro e inicio de sesión con **email + contraseña** (BCrypt), con activación por enlace de un
  solo uso enviado por email y **recuperación de contraseña** por enlace de un solo uso. La
  contraseña exige mínimo 10 caracteres, letras y números; el
  registro responde siempre `202` para no revelar si el email existe.
- Inicio de sesión con **Google OAuth** (validación de `id_token` en el backend).
- CAPTCHA (Cloudflare Turnstile) en el registro, configurable por entorno.
- **Cerrar sesión** o restablecer la contraseña revoca los tokens emitidos antes para esa cuenta.
- Perfil de estudiante: nombre, nivel, ciudad (opcional) y descripción; universidad, carrera y año
  quedan como datos académicos opcionales.

**Para estudiantes**
- Guardar y quitar profesores de **Mis favoritos**.
- **Contactar** a un profesor: crea (o reutiliza) una conversación y opcionalmente envía el primer
  mensaje. El profesor recibe un email con un enlace de un solo uso que abre el hilo (requiere un
  transporte de email configurado: SMTP o Brevo; ver `EMAIL_TRANSPORT` y `NOTIFICATION_*`).
- Bandeja de **Mensajes**: listado de conversaciones, lectura de mensajes, envío y marca de leído.
- **Opiniones**: si el profesor respondió a su contacto, el estudiante puede publicar o editar una
  opinión (1..5 + comentario); una sola por profesor.

**Seguridad entre usuarios**
- **Reportar** y **bloquear** a la otra persona desde Mensajes. Un bloqueo, en cualquiera de los dos
  sentidos, impide iniciar contactos y enviar mensajes entre ambas cuentas.

**Para profesores**
- Área **Mi anuncio**: nombre, bio, precio, ciudad, foto y nota de disponibilidad.
- Materias que enseña (buscadas directamente en el catálogo, sin exigir universidad/carrera),
  modalidades (Online / Presencial) y formación declarada.
- **Disponibilidad semanal** por franja (mañana/tarde/noche), sin solapamientos por día.
- Indicador de completitud del anuncio (**INCOMPLETE / PUBLISHED**): un anuncio se publica cuando
  tiene nombre, bio, al menos una materia, una modalidad y una disponibilidad.
- **Verificación académica**: sube documentos de respaldo (PDF), presenta credenciales y ve el
  estado y el historial de cada decisión.
- **Respuesta a opiniones**: puede responder una vez por opinión desde su perfil público.

**Para administración**
- CRUD del catálogo académico (**University, AcademicUnit, Career, Subject, CareerSubject**), solo por
  API: el panel de administración todavía no tiene pantalla para el catálogo.
- Directorio de cuentas con filtros y acciones de **activar / suspender / restaurar**.
- Cola de verificación: ver docentes en revisión, revisar detalle, decidir
  (**VERIFIED / REJECTED / MORE_INFO_REQUIRED**) y revocar una verificación, con auditoría.
- **Moderación de opiniones**: ocultar/restaurar con motivo y auditoría append-only.
- **Cola de reportes**: revisar y resolver los reportes de usuarios.

### No implementadas (no las uses como si existieran)

- **Notificaciones in-app** (tabla `notifications` conservada para futuro), **MFA** y
  **refresh tokens**: no implementados. (La activación de cuentas, la recuperación de contraseña, el
  aviso de contacto por email y las opiniones sí están implementados.)
- **Chat en tiempo real (WebSockets)**: no implementado (los servicios están preparados para
  reutilizarse).
- **Reservas / agenda / pagos / Calendly**: **fuera del rumbo del producto** (ver sección 10).

---

## 3. Tecnologías

> Las versiones salen de `pom.xml` y `frontend/package.json`.

### Frontend (`frontend/`)
- **React 18.3** + **TypeScript 5.6+** como lenguaje.
- **Vite 8.4** como bundler y dev server (requiere **Node 20.19+ o 22.12+**).
- **Tailwind CSS 4.3** (vía `@tailwindcss/postcss`) con tema claro/oscuro y tokens semánticos.
- Componentes propios; **lucide-react** para iconografía; **class-variance-authority** + `clsx` +
  `tailwind-merge` para variantes de componentes.
- **@react-oauth/google** para el botón de Google Identity.
- **react-router 7** (modo librería) para rutas reales, deep links y estado de búsqueda en la URL.
- Tipografías empaquetadas con **@fontsource** (Bungee para títulos, Open Sans para texto).
- **Playwright** para tests end-to-end.

### Backend (`src/`)
- **Java 17**, **Maven**, **Spring Boot 4.2.0** (ver `ADR-035`).
- Arquitectura de **monolito modular** (paquetes por dominio bajo `com.claseya`), con capas
  `controller → service → repository`.
- **Spring Web** (REST), **Spring Security** (JWT sin estado), **Spring Data JPA / Hibernate**,
  **Bean Validation**.
- **jjwt 0.12.6** para firmar/validar JWT y **spring-security-oauth2-jose** para la validación del
  `id_token` de Google.
- **Bucket4j** para el rate limiting en memoria y **AWS SDK S3** para guardar evidencia en R2/S3.
- **Lombok** (opcional) y `spring-boot-devtools` (solo desarrollo, no entra en el JAR).

### Persistencia
- **PostgreSQL** como única base. El schema es propiedad de **Flyway** (migraciones `V1..V25`).
- Hibernate corre con `ddl-auto=validate`: la app **no** genera ni modifica el schema.
- **Testcontainers (postgres:18)** para los tests de integración.

### Seguridad
- Autenticación **JWT sin estado** (cookie `HttpOnly` para el navegador; Bearer solo para la suite de integración/tooling), contraseñas con **BCrypt**,
  autorización por roles (`ROLE_STUDENT` / `ROLE_TEACHER` / `ROLE_ADMIN`).
- **Google OAuth** (validación de `id_token`). CORS restringido a orígenes configurados.
- Ver [Seguridad](#5-seguridad) para el detalle y las limitaciones.

### Infraestructura y calidad
- **Dockerfile** multi-stage (build con Maven, runtime con JRE). La imagen final corre como usuario
  no-root, con `HEALTHCHECK` contra `/actuator/health/liveness` y `-XX:MaxRAMPercentage=75`.
- **TypeScript estricto + ESLint** en el frontend: `npm run lint` se ejecuta en el gate de CI.
- **Vitest + Testing Library** para lógica pura y componentes (`npm test`); Playwright queda para
  los flujos críticos.
- **Un único `package.json`**: el de `frontend/`. La raíz es Maven/Java, sin tooling Node ni un
  segundo lockfile.
- **Dependabot** semanal para Maven, npm (`frontend`) y GitHub Actions, con PRs a `dev`.
- **Sentry** (opcional, por DSN) para errores del backend y del frontend.
- **Tests** con Maven + Testcontainers y E2E con Playwright; scripts de PowerShell para
  test/verify/E2E/seed.
- **Cobertura medida y exigida** (JaCoCo): piso de 85 % de líneas y 70 % de ramas en `verify`
  (última medición registrada, 2026-11-17: 91,2 % / 76,0 %).
- **CI en GitHub Actions**: `.github/workflows/ci.yml` (backend `mvn clean verify` con
  Testcontainers, frontend lint/unit tests/typecheck/build/audit, E2E Playwright con PostgreSQL +
  demo seed y dependency review en PRs), `dependency-submission.yml` (árbol Maven al dependency
  graph, que es lo que alimenta las alertas), `container-scan.yml` (Trivy sobre la imagen, semanal y
  en `main`; informa, no bloquea) y `db-backup.yml` (dump diario cifrado de la base a un bucket
  privado). **CodeQL** corre con el *default setup* de GitHub, sin workflow en el repo.
- **Gate de `main`:** un ruleset exige PR, rama al día y los checks `Backend`, `Frontend` y `E2E` en
  verde; bloquea force-push y borrado.

---

## 4. Arquitectura y comunicación

ClaseYa tiene dos componentes desplegables independientes —una **SPA** y una **API REST**— sobre una
única base **PostgreSQL**.

```mermaid
flowchart LR
  subgraph Cliente["Cliente (navegador)"]
    SPA["SPA React + TypeScript<br/>(Vite) · sesión en cookie HttpOnly"]
  end

  subgraph Backend["Backend Spring Boot · monolito modular (com.claseya)"]
    SEC["Spring Security<br/>JwtAuthenticationFilter"]
    CTRL["Controllers<br/>(solo HTTP + validación)"]
    SVC["Services<br/>(reglas de negocio, @Transactional)"]
    REPO["Repositories<br/>(Spring Data JPA)"]
  end

  DB[("PostgreSQL<br/>schema por Flyway")]
  GOOGLE["Google Identity<br/>(validación de id_token)"]

  SPA -->|"REST /api · JSON + cookie HttpOnly + CSRF"| SEC
  SEC --> CTRL --> SVC --> REPO --> DB
  SVC -.->|"verifica firma/aud/iss/exp"| GOOGLE
```

### Responsabilidades

- **Frontend (SPA):** experiencia de usuario, estado de sesión y llamadas a la API. No aplica reglas
  de negocio ni de visibilidad: esas viven en el backend. La sesión viaja en una cookie `HttpOnly`
  (`credentials: 'include'`); el JWT nunca es accesible desde JavaScript. Los métodos unsafe envían
  `X-XSRF-TOKEN` con un token pedido a `/api/auth/csrf`.
- **Backend (API REST):** expone `/api/**`, aplica seguridad, valida entradas, ejecuta las reglas de
  negocio y devuelve **DTOs (records)**, nunca entidades JPA.

### Cómo se comunican

- **En desarrollo:** el dev server de Vite hace de **proxy** de `/api` hacia `http://localhost:8080`,
  así que no hay CORS en local. La SPA usa una URL relativa (`api.ts`).
- **En producción:** Vercel sirve la SPA y hace de proxy de `/api` hacia el backend en Render, así que
  ambos comparten origen y la cookie de sesión viaja como same-site (`ADR-022`). `VITE_API_URL` queda
  vacío. La base es PostgreSQL 18 en Neon. Ver [Despliegue en Vercel](#despliegue-en-vercel-spa--api-en-el-mismo-origen).
- El contrato es **REST + JSON**. Las respuestas de listado reutilizan una forma de página genérica
  (`content / page / size / totalElements / totalPages`).

### Cómo se organiza el backend

Dentro de cada módulo, el flujo es siempre el mismo:

```
HTTP request
  → Cadena de filtros de Spring Security (JWT sin estado)
        JwtAuthenticationFilter: lee "Authorization: Bearer" si viene (y entonces ignora la cookie)
        o, si no, la cookie CLASEYA_SESSION;
        valida firma + expiración, recarga el usuario y exige status = ACTIVE
  → Controller  (mapea HTTP + @Valid)
  → Service     (@Transactional; valida ownership e invariantes)
  → Repository  (Spring Data JPA / JPQL) → PostgreSQL
  → Respuesta: records DTO
```

La identidad de quien actúa **siempre** se resuelve desde el `SecurityContext` (`security.CurrentUser`);
el cliente nunca envía `userId`/`studentId`/`senderId`/`participantIds` para decidir quién actúa.

### Manejo de errores y respuestas HTTP

Todas las excepciones se traducen a una forma uniforme `ApiError`:

```json
{ "timestamp": "...", "status": 404, "error": "Not Found", "message": "...", "path": "/api/..." }
```

| Código | Cuándo |
|---|---|
| **400** | Validación, formato o parámetro inválido |
| **401** | No autenticado / credenciales inválidas (`RestAuthenticationEntryPoint`) |
| **403** | Rol insuficiente (`RestAccessDeniedHandler`) |
| **404** | Recurso inexistente o **ajeno** (no se revela su existencia) |
| **405** | Método no permitido |
| **409** | Conflicto (duplicado, transición inválida, recurso protegido) |
| **413** | Archivo de evidencia mayor a 10 MB |
| **415** | Tipo de contenido no soportado |
| **429** | Límite de solicitudes superado (incluye `Retry-After`) |
| **503** | Servicio externo no disponible o sin configurar (email, antivirus, etc.) |

Nunca se filtran stack traces ni SQL al cliente.

### Flujo representativo: contactar a un profesor

```mermaid
sequenceDiagram
  actor Estudiante
  participant SPA as SPA React
  participant API as Backend Spring Boot
  participant DB as PostgreSQL
  actor Profesor

  Estudiante->>SPA: Elige un profesor y toca "Contactar"
  SPA->>SPA: Sin sesión o sin perfil -> pide login / perfil de estudiante
  SPA->>API: POST /api/conversations { teacherId, message }
  API->>API: Valida la cookie/JWT y resuelve la identidad (SecurityContext)
  API->>DB: ¿El profesor está ACTIVE y con anuncio PUBLISHED?
  API->>DB: Crea (o reutiliza) Conversation + participantes + primer mensaje
  DB-->>API: conversationId
  API-->>SPA: 201 Conversation
  SPA-->>Estudiante: Abre "Mensajes" en la conversación
  Profesor->>API: GET /api/conversations (con su cookie)
  Profesor->>API: POST /api/conversations/{id}/messages
  API->>DB: Persiste el mensaje
  API-->>Profesor: 201 Message
```

---

## 5. Seguridad

> Solo se documentan mecanismos verificables en `SecurityConfig`, el paquete `security` y las specs.
> Usar JWT **no** hace al sistema seguro por sí solo: estas son las medidas concretas y sus límites.

### Autenticación y sesión
- **JWT sin estado**: no hay sesión HTTP de servidor (`SessionCreationPolicy.STATELESS`). El token
  viaja en la cookie `CLASEYA_SESSION` (`HttpOnly`/`Secure`/`SameSite`) para el navegador; la suite
  de integración puede usar `Authorization: Bearer`.
- El filtro **recarga el usuario en cada request**, así que una cuenta deshabilitada deja de operar
  de inmediato, incluso con un token todavía válido.
- **Revocación**: cada JWT queda ligado a la `session_version` del usuario. Cerrar sesión o
  restablecer la contraseña la incrementa e invalida los tokens anteriores de esa cuenta (AUTH-004).
- **Contraseñas**: solo BCrypt (`password_hash`); nunca se guardan, loguean ni devuelven en texto.
- **Google OAuth**: el backend valida `id_token` (firma/JWKS, `iss`, `aud`, `exp`, `email_verified`)
  y vincula por `google_sub`. No se persisten tokens de Google.
- **Fail-fast de configuración**: fuera del perfil `local`, el backend **no arranca** si `JWT_SECRET`
  es el default de desarrollo, está vacío o tiene menos de 32 bytes (HS256).

### Autorización y protección de recursos
- Roles `ROLE_STUDENT` / `ROLE_TEACHER` / `ROLE_ADMIN` con **un único punto de mapeo**
  (`AppUserDetails`). `ADMIN` no puede auto-registrarse.
- Rutas protegidas por rol en la cadena de filtros (catálogo académico: lectura pública, escritura
  solo `ADMIN`; `/api/favorites/**` solo `STUDENT`; `/api/teachers/me/**` `TEACHER`/`ADMIN`;
  `/api/admin/**` solo `ADMIN`; etc.).
- **Ownership desde el contexto**: los recursos personales (`/me`, favoritos, conversaciones) se
  resuelven por el usuario autenticado, nunca por un id enviado por el cliente. Quien no participa
  de una conversación recibe **404**.
- **Visibilidad pública** aplicada en backend: solo se muestran profesores `ACTIVE` con anuncio
  publicado (`PUBLISHED`); el resto se comporta como 404. El filtro “Solo verificados” acota además a
  `verification_status = VERIFIED`. La regla no se delega al frontend.
- **Evidencia de verificación**: un documento de otro docente responde **404**; los binarios nunca
  viajan en JSON y se sirven como `attachment`.

### Validación de entradas
- **Bean Validation** en los DTOs de entrada y validación de negocio en los servicios.
- Paginación y orden con **whitelist** (nunca columnas arbitrarias del cliente); límites de tamaño
  de página (400 fuera de rango).
- Archivos de verificación validados por **magic bytes** (solo PDF), no por extensión, con
  **SHA-256** y nombre saneado.

### Protección de credenciales y secretos
- Los secretos vienen de **variables de entorno** (`DB_PASSWORD`, `JWT_SECRET`, `ORIGIN_SECRET`,
  `TURNSTILE_SECRET`, `EMAIL_API_KEY`, `STORAGE_SECRET_KEY`, etc.). `application.yml` contiene **defaults solo de desarrollo**,
  que no son secretos de producción.
- Los DTOs públicos y personales **no** incluyen emails de terceros, direcciones, coordenadas
  exactas, tokens ni hashes.

### CORS, errores y otras medidas
- **CORS restringido** a `cors.allowed-origins` (`FRONTEND_URL`), sin wildcard, con los headers
  `Authorization`, `Content-Type` y `X-XSRF-TOKEN`.
- **CSRF activo para cookies**: los requests unsafe autenticados por cookie exigen
  `X-XSRF-TOKEN` (doble submit); los requests con Bearer están exentos porque un sitio cross-site
  no puede poner ese header. Si llega un Bearer, es la única credencial que se usa y la cookie se
  ignora (CR-04), así que la exención nunca cubre una petición autenticada por cookie. La SPA cachea el token en memoria y lo renueva si recibe 403; el
  servidor no lo rota en cada escritura.
- **Anti-enumeración**: los fallos de login devuelven un único mensaje genérico.
- **Rate limiting (RATE-001)**: límites por IP para login/registro/Google y por usuario para contacto,
  mensajes y subida de evidencia; respuesta `429` con `Retry-After`. Es **por instancia** (sin Redis)
  y las claves se guardan hasheadas, nunca como IP/email crudos. Ver `docs/architecture/security.md`.
- **Health check**: `GET /actuator/health` es público y devuelve solo el estado (`{"status":"UP"}`);
  no expone detalles ni métricas. Si el outbox tiene filas `DEAD`, reporta `DEGRADED` (HTTP 200)
  para que el monitoreo alerta sin reiniciar la app. `GET /actuator/metrics` requiere rol **ADMIN**.
  Las sondas están separadas: `/actuator/health/liveness` (no depende de la base; la usa el
  despliegue) y `/actuator/health/readiness` (incluye la base).
- Errores estandarizados como `ApiError`, sin trazas ni SQL.

### Limitaciones y pendientes (no resueltas en el código)
- **Rate limiting distribuido**: el limitador es en memoria; con varias instancias el límite efectivo
  se multiplica. Migrar a Redis requiere una spec/ADR futura.
- Sin **refresh tokens** ni cambio de email.
- Sin MFA ni otros proveedores sociales.

---

## 6. Flujo de uso

Así vive ClaseYa una persona, sin conocer el código:

1. **Entra a la plataforma.** Abre el sitio en el navegador. No hace falta cuenta para mirar: puede
   buscar y ver perfiles como visitante.
2. **Busca o descubre profesores.** Escribe una materia en el buscador (con sugerencias) o toca una
   de las materias populares. Puede afinar por ciudad, modalidad (Online / Presencial),
   calificación, rango de precio y “Solo verificados”.
3. **Consulta perfiles.** De cada profesor ve la tarjeta con foto, rating, zona, precio por hora y
   modalidades. Al abrir el perfil encuentra la bio, las materias, la **disponibilidad semanal**
   declarada, la formación y si está **Verificado**. El precio y el estado de verificación son
   referencias, no una garantía.
4. **Toma la decisión de contactar.** Si toca **Contactar**, se le pide **iniciar sesión** (con
   Google o email y contraseña). Si es estudiante y todavía no completó su perfil, se le pide
   completarlo: sin perfil no se puede contactar (la API responde 409).
5. **Contacta dentro de la plataforma.** Al confirmar, ClaseYa crea (o reutiliza) una **conversación
   interna** y lleva al usuario a **Mensajes**. A partir de ahí, las partes se escriben por ese canal:
   no hacen falta emails ni teléfonos y ninguno queda expuesto.
6. **Qué pasa adentro y qué queda afuera.**
   - **Dentro:** registro/acceso, búsqueda, perfiles, favoritos, verificación documental del profesor
     y **mensajería** entre las partes.
   - **Fuera:** acordar el día, la hora, el lugar y el **pago**. ClaseYa no reserva, no cobra y no
     agenda: solo pone en contacto.

---

## 7. Instalación y ejecución local

### Prerrequisitos

| Herramienta | Versión |
|---|---|
| **Java JDK** | 17 |
| **Maven** | 3.9+, o el wrapper incluido (`mvnw` / `mvnw.cmd`) |
| **Node.js + npm** | 20.19+ o 22.12+ (lo exige Vite 8). La CI usa Node 22 |
| **Docker Desktop** | Para la base PostgreSQL local y para los tests de integración (Testcontainers) |

### Variables de entorno (backend)

El backend las lee de entorno; los valores por defecto de `application.yml` son **solo de
desarrollo**:

| Variable | Default (dev) | Para qué |
|---|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/claseya` | Conexión JDBC |
| `DB_USERNAME` / `DB_PASSWORD` | `claseya` / `claseya` | Credenciales de la base |
| `DB_POOL_*` / `DB_CONNECT_TIMEOUT_S` | ver `application.yml` | Pool Hikari y timeouts, ajustados para el autosuspend de Neon |
| `JWT_SECRET` | placeholder de dev | Clave de firma JWT. **Obligatoria** y ≥32 bytes fuera de `local` |
| `JWT_EXPIRATION` | `43200` | Vida del token (segundos; 12 h) |
| `COOKIE_SECURE` | `true` | Flag `Secure` de las cookies de sesión/CSRF. `false` **solo** para HTTP local |
| `COOKIE_SAME_SITE` | `Lax` | `Lax` para SPA/API same-site; `None` (+ `Secure`) si el API está en otro sitio |
| `FRONTEND_URL` | `http://localhost:3000,http://localhost:5173` | Orígenes permitidos por CORS (lista separada por comas) |
| `GOOGLE_CLIENT_ID` | *(vacío)* | Client ID de Google; necesario para el login con Google |
| `GOOGLE_ISSUER` | `https://accounts.google.com` | Emisor esperado del `id_token` |
| `DEMO_SEED` | `false` | Sembrar el dataset demo al arrancar (opt-in). **Debe ser `false` fuera de `local`/`test`** |
| `PORT` | `8080` | Puerto del servidor |
| `RATE_LIMIT_ENABLED` | `true` | Activa/desactiva el limitador (RATE-001) |
| `APP_BASE_URL` | `http://localhost:5173` | Origen público de la SPA; base de los enlaces de activación, canonical y sitemap (SEO-001) |
| `AUTH_ACTIVATION_TTL` | `PT24H` | Vigencia del token de activación |
| `AUTH_PASSWORD_RESET_TTL` | `PT30M` | Vigencia del enlace de recuperación de contraseña |
| `HUMAN_CHECK_TTL` | `PT720H` | Vigencia de la verificación humana inicial (30 días) |
| `AUTH_LOG_ACTIVATION_LINKS` | `false` | **Solo desarrollo**: escribe el enlace en el log en lugar de enviarlo |
| `MAIL_HOST` / `MAIL_PORT` | *(vacío)* / `587` | SMTP del email de activación. Sin **ningún** transporte (SMTP o Brevo), el registro responde `503` |
| `MAIL_USERNAME` / `MAIL_PASSWORD` | *(vacío)* | Credenciales SMTP |
| `MAIL_FROM` | `no-reply@claseya.app` | Remitente del email de activación |
| `EMAIL_TRANSPORT` | `smtp` | `smtp` (JavaMailSender) o `brevo` (API HTTPS). Usá `brevo` donde el hosting bloquee SMTP (NOTIF-001) |
| `EMAIL_API_URL` | `https://api.brevo.com/v3/smtp/email` | Endpoint del proveedor HTTP |
| `EMAIL_API_KEY` | *(vacío)* | API key del proveedor; **obligatoria** si `EMAIL_TRANSPORT=brevo` |
| `EMAIL_API_CALL_TIMEOUT` | `PT10S` | Timeout de conexión/lectura del envío HTTP |
| `MESSAGE_LINK_TTL` | `PT72H` | Vigencia del enlace de un solo uso del aviso de contacto (3 días; se revoca al cerrar sesión o restablecer la contraseña). El texto del correo dice "3 días": si cambiás la variable, cambialo también en `EmailTemplates` |
| `MESSAGE_LINK_LOG` | `false` | **Solo desarrollo**: escribe el enlace de contacto en el log en vez de enviarlo |
| `NOTIFICATION_WORKER_ENABLED` | `true` | Activa el envío del outbox, en la misma petición y apenas se confirma la transacción |
| `NOTIFICATION_POLL_ENABLED` | `false` | Sondeo periódico de filas pendientes (reintentos). Apagado: cada sondeo despierta a Neon |
| `NOTIFICATION_POLL_INTERVAL_MS` | `15000` | Cada cuánto sondea, si `NOTIFICATION_POLL_ENABLED=true` |
| `NOTIFICATION_BATCH_SIZE` | `10` | Filas que reclama el worker por pasada |
| `NOTIFICATION_MAX_ATTEMPTS` | `5` | Intentos antes de marcar la fila `DEAD` |
| `CAPTCHA_ENABLED` | `false` | Exige CAPTCHA (Turnstile) en el registro. **Debe ser `true` fuera de `local`/`test`** |
| `TURNSTILE_SECRET` | *(vacío)* | Secret de Turnstile; obligatorio si `CAPTCHA_ENABLED=true` |
| `TURNSTILE_VERIFY_URL` | `https://challenges.cloudflare.com/turnstile/v0/siteverify` | Endpoint de verificación |
| `STORAGE_PROVIDER` | `postgres` | `postgres` (bytea) o `s3` (R2/S3) |
| `STORAGE_ENDPOINT` | *(vacío)* | Endpoint S3-compatible (R2) |
| `STORAGE_REGION` | `auto` | Región (R2: `auto`) |
| `STORAGE_BUCKET` | *(vacío)* | Bucket privado de evidencia |
| `STORAGE_ACCESS_KEY` / `STORAGE_SECRET_KEY` | *(vacío)* | Credenciales del bucket |
| `STORAGE_PATH_STYLE` | `false` | `true` si el proveedor lo requiere |
| `SCAN_ENABLED` | `false` | Escanea con ClamAV antes de guardar evidencia. Si es `false`, la evidencia queda `UNSCANNED` (STOR-002). Si es `true` y ClamAV no responde en `CLAMAV_HOST`, las subidas devuelven `503` |
| `ALLOW_UNSCANNED_EVIDENCE` | `false` | Ack explícito para arrancar sin escáner fuera de `local`/`test` |
| `CLAMAV_HOST` / `CLAMAV_PORT` | `localhost` / `3310` | ClamAV INSTREAM |
| `CLAMAV_TIMEOUT_MS` | `5000` | Timeout del escaneo |
| `RATE_LIMIT_TRUST_FORWARDED_HEADERS` | `false` | Confía en `X-Forwarded-For` solo detrás de un proxy confiable (`Forwarded` nunca se lee) |
| `ORIGIN_SECRET` | vacío | Secreto compartido con Vercel (`X-Origin-Secret`). Si se define, el backend responde 403 a todo pedido que no lo traiga (salvo `/actuator/health/**`); evita falsificar `X-Forwarded-For` llamando directo a Render (RT-08) |
| `SENTRY_DSN` | vacío | DSN del proyecto Sentry `clase-ya-backend`. Vacío = error tracking desactivado. Solo se reportan 500 y logs ERROR, sin cuerpos, cookies, query strings, cabeceras de credenciales ni emails (`SentryEventScrubber`, RT-05) |
| `SENTRY_ENVIRONMENT` | `local` | Entorno que Sentry muestra en cada evento; en Render poné `production` |
| `BEHIND_TRUSTED_PROXY` | `false` | Declara que el backend está detrás de un proxy que sanea esos headers; obligatorio para habilitar `RATE_LIMIT_TRUST_FORWARDED_HEADERS` |
| `LOGGING_STRUCTURED_FORMAT_CONSOLE` | *(vacío)* | `ecs` para logs JSON en producción; el `requestId` viaja en el MDC |

Los límites de cada scope (`RATE_LIMIT_LOGIN_IP_LIMIT`, `RATE_LIMIT_LOGIN_ACCOUNT_LIMIT`,
`RATE_LIMIT_CONTACT_USER_LIMIT`, etc.) tienen defaults en `application.yml` y se pueden sobrescribir
por entorno. Ver `docs/architecture/security.md` y el ADR-017.

En producción idealmente la evidencia usa `STORAGE_PROVIDER=s3` + `SCAN_ENABLED=true` (ClamAV). Si el
hosting no permite un escáner (Render Free no puede), `SCAN_ENABLED=false` +
`ALLOW_UNSCANNED_EVIDENCE=true` mantiene el sistema operativo **declarando** que la evidencia no se
escaneó; ver `STOR-002` y `ADR-031`. No actives `SCAN_ENABLED` sin un ClamAV alcanzable: el escáner
falla cerrado y ninguna subida se completa. **Producción adopta esta opción sin escaneo** (decisión del 2026-12-24, `ADR-036`; rige desde el próximo despliegue exitoso).

**Guard de arranque (CFG-01 / OPS-004):** fuera de los perfiles `local` y `test`, la aplicación
**no arranca** si `CAPTCHA_ENABLED` no es `true`, si `DEMO_SEED` es `true`, o si `SCAN_ENABLED` es
`false` sin `ALLOW_UNSCANNED_EVIDENCE=true`. Tampoco arranca si `APP_BASE_URL` o `FRONTEND_URL` no
son orígenes HTTPS públicos, si `COOKIE_SECURE` es `false`, si `COOKIE_SAME_SITE` es inválido o
`None` sin Secure, o si el transporte de email no está configurado (`smtp` + `MAIL_HOST`, o
`brevo` + `EMAIL_API_KEY`). Además rechaza `AUTH_LOG_ACTIVATION_LINKS=true`,
`MESSAGE_LINK_LOG=true`, `security.csrf.enabled=false` y `security.rate-limit.enabled=false`: son
fallbacks de desarrollo que no pueden quedar activos en producción. También exige que
`BEHIND_TRUSTED_PROXY` y `RATE_LIMIT_TRUST_FORWARDED_HEADERS` sean coherentes: no se confía en
`X-Forwarded-For` sin un proxy declarado, ni se declara un proxy sin confiar en sus headers. Todos
los problemas se reportan juntos (`ProductionConfigValidator`). Es a propósito: un deploy que olvide
una variable falla fuerte en vez de servir un registro roto, enlaces a `localhost`, tokens en logs o
controles de abuso apagados sin que nadie lo haya decidido.

### Base de datos local (Docker)

El repositorio incluye `docker-compose.yml` con un `postgres:18`:

```powershell
docker compose up -d postgres
docker compose down          # detiene; los datos quedan en el volumen
```

Si ya tenías el contenedor creado a mano (`claseya-pg`), podés seguir usándolo:

```powershell
docker start claseya-pg
```

No mezcles ambos: el compose usa el mismo nombre de contenedor y un volumen propio.

### Datos demo en producción (OPS-003)

El dominio `@claseya.dev` es exclusivo del dataset demo y su contraseña (`Password123`) está
documentada en este repositorio. Fuera de los perfiles `local` y `test`, el backend **neutraliza
esas cuentas al arrancar**: las pasa a `SUSPENDED` y reemplaza su hash de contraseña por uno
aleatorio. Un JWT demo vigente deja de autenticar y un perfil demo deja de ser visible (la
visibilidad pública exige `user.status = ACTIVE`).

El guard es idempotente y **no borra filas**. La eliminación definitiva de conversaciones, mensajes,
reviews y documentos demo es una tarea operativa separada sobre la base. Si el log muestra
`SECURITY: quarantined N demo account(s)`, programá esa limpieza antes de abrir tráfico real.

Nunca ejecutes `scripts/seed-demo.ps1` ni `DEMO_SEED=true` contra una base de producción.

Las migraciones de Flyway se aplican automáticamente al levantar el backend.

### Backend

```powershell
# Asegurate de NO tener DB_URL / DB_USERNAME / DB_PASSWORD seteadas apuntando a otra base.
mvn spring-boot:run "-Dspring-boot.run.profiles=local" "-Dspring-boot.run.jvmArguments=-Duser.timezone=UTC"
```

- El perfil `local` activa la configuración de desarrollo (`application-local.yml`, **gitignoreado**)
  y el seed demo. Para un clon nuevo copiá la plantilla versionada:
  `Copy-Item src/main/resources/application-local.example.yml src/main/resources/application-local.yml`.
  Si no existe, el backend arranca igual, sin seed y sin client id de Google.
- El flag `-Duser.timezone=UTC` es obligatorio en Windows (evita el error de zona horaria de Postgres).
- Verificación rápida: `http://localhost:8080/actuator/health` y `http://localhost:8080/api/teachers`.

### Frontend

```powershell
cd frontend
npm install
Copy-Item .env.example .env      # completá VITE_GOOGLE_CLIENT_ID para habilitar el login con Google
npm run dev                       # http://localhost:5173
npm run lint                      # ESLint (TypeScript + hooks)
npm test                          # Vitest: lógica pura y componentes (sin Docker)
npm run build                     # tsc estricto + build + chequeo de CSP
```

En local **no** se define `VITE_API_URL`: el proxy de Vite envía `/api` a `http://localhost:8080`, así
que no hay CORS. Variables del frontend:

| Variable | Para qué |
|---|---|
| `VITE_GOOGLE_CLIENT_ID` | Client ID de Google (debe ser **el mismo** que `GOOGLE_CLIENT_ID` del backend) |
| `VITE_TURNSTILE_SITE_KEY` | Site key pública de Turnstile; si falta, el widget no se renderiza |
| `VITE_API_URL` | Origen del backend; **vacío** en local y en Vercel con el rewrite de `ADR-022` |
| `VITE_SENTRY_DSN` | DSN del proyecto Sentry `clase-ya-web` (público por diseño). Vacío = error tracking desactivado. Se lee **en el build**: tras cargarlo hay que redeployar. Agrega el host de ingesta a `connect-src` de la CSP (RT-05) |
| `VITE_SENTRY_ENVIRONMENT` | Entorno que Sentry muestra (por defecto `production`) |
| `VITE_VERCEL_GIT_COMMIT_SHA` | Release de Sentry; Vercel lo define si activás "Automatically expose System Environment Variables" |
| `VITE_SITE_URL` | Origen público canónico para `robots.txt` en el build. En Vercel cae a `VERCEL_PROJECT_PRODUCTION_URL`; en local, `http://localhost:5173` |

### Google OAuth (configuración externa necesaria)

El login con Google requiere un **OAuth Client ID** de tipo *Web application* en Google Cloud
Console. No hace falta `client_secret` (el SPA no lo usa). El mismo client id debe configurarse en el
backend (`GOOGLE_CLIENT_ID`) y en el frontend (`VITE_GOOGLE_CLIENT_ID`).

En **Authorized JavaScript origins** deben figurar, exactamente como los ve el navegador:

- `http://localhost:5173` (Vite en desarrollo).
- `http://127.0.0.1:5173` solo si abrís la app por la IP: Google lo trata como otro origen.
- El origen de producción (por ejemplo `https://claseya.example`), sin barra final.

Si falta el origen, Google responde `Error 400: origin_mismatch`. La SPA muestra el origen actual y
esa ruta de configuración junto al botón, para que el valor a registrar no sea una adivinanza.

### Despliegue en Vercel (SPA + API en el mismo origen)

El SPA y el API tienen que compartir el origen público. Si el SPA llama al backend en otro dominio,
la cookie CSRF (`SameSite=Lax`) no viaja entre sitios y el login responde `403 Access denied`
(ver `ADR-022`).

`frontend/vercel.json` ya proxea `/api/*` al backend:

- En Vercel, definí `BACKEND_URL` con el origen del backend, **sin barra final** (por ejemplo
  `https://claseya-api.onrender.com`).
- Quitá `VITE_API_URL` del proyecto de Vercel (si queda, el SPA vuelve a llamar al backend
  cross-site) y redeployá: es una variable de build.
- En el backend: `FRONTEND_URL=https://<proyecto>.vercel.app` (exacto, sin barra final ni espacios),
  `COOKIE_SAME_SITE=Lax`, `COOKIE_SECURE=true`, `BEHIND_TRUSTED_PROXY=true` y
  `RATE_LIMIT_TRUST_FORWARDED_HEADERS=true` (Vercel sobrescribe `X-Forwarded-For`; sin esto todos
  los usuarios comparten el bucket de rate limit).
- **RT-08 (secreto de origen):** generá un valor largo (`openssl rand -hex 32`) y cargalo **igual** como `ORIGIN_SECRET` en Vercel (variable de runtime) y en Render. `frontend/vercel.json` lo manda como `X-Origin-Secret` y el backend rechaza con 403 lo que no lo traiga, de modo que `onrender.com` ya no sirve para evadir el rate limit. Orden: primero Vercel + redeploy, después Render (si Render se activa antes, el sitio devuelve 403 hasta que Vercel lo envíe). Rotación: cambiar ambos y redeployar; hay un corte breve.
- Para SEO-001, el mismo origen canónico debe estar en `APP_BASE_URL` (backend: canonical, sitemap y
  activación), `PUBLIC_SITE_URL` (función de prerender) y `VITE_SITE_URL` (build: `robots.txt`).
  Los tres sin barra final. Si `PUBLIC_SITE_URL` falta, la función usa el origen del request en
  preview y `VERCEL_PROJECT_PRODUCTION_URL` en producción.
- Agregá `https://<proyecto>.vercel.app` a *Authorized JavaScript origins* de Google.
- Si activás CAPTCHA: `CAPTCHA_ENABLED=true` y `TURNSTILE_SECRET` en el backend;
  `VITE_TURNSTILE_SITE_KEY` en Vercel (variable de build).
- **Email:** Render Free bloquea los puertos SMTP 25/465/587, así que el transporte `smtp` no puede
  entregar nada ahí (el registro responde `202` y el mail nunca llega). En ese host usá
  `EMAIL_TRANSPORT=brevo` + `EMAIL_API_KEY`, con el remitente verificado en Brevo (NOTIF-001).
  Un plan pago de Render sí permite 587 y puede seguir con `EMAIL_TRANSPORT=smtp`.
- **Primer ADMIN:** no hay auto-registro de administradores. Promové una cuenta existente desde la
  consola SQL de Neon y verificá que esté `ACTIVE` (ADMIN-001):
  `UPDATE users SET role = 'ADMIN' WHERE lower(email) = lower('tu-correo@dominio');`.
  En local el seed ya trae `admin@claseya.dev` / `Password123`.

Si el proyecto de Vercel usa la raíz del repo como root (en lugar de `frontend/`), mové
`vercel.json` a la raíz y agregá `"buildCommand": "npm --prefix frontend run build"` y
`"outputDirectory": "frontend/dist"`.

**Subidas de evidencia:** los archivos de hasta 10 MB pasan por Vercel. Verificá ese flujo después
del cambio. Si lo corta (413), las salidas son: servir SPA y API en subdominios del mismo sitio
(`app.example.com` + `api.example.com`, donde `SameSite=Lax` funciona sin proxy), bajar el tope de
archivo o migrar la evidencia a object storage (`STOR-01`). Una subida directa cross-site no sirve:
perdería la cookie de sesión.

### SEO: prerender de rutas públicas y sitemap

`SEO-001` agrega una capa de prerender en Vercel para `/`, `/buscar` y `/profesores/:id`:

- `frontend/middleware.ts` intercepta solo esas rutas y las reescribe a la función
  `frontend/api/seo.ts`. La función pide los datos públicos al backend, inyecta título, canonical,
  Open Graph, JSON-LD y contenido principal en el `index.html` construido, y devuelve el HTML.
  El SPA sigue montando sobre `#root` y toma el control en el navegador.
- `frontend/vercel.json` proxea `/sitemap.xml` y `/sitemaps/*` al backend. El backend los genera
  con la misma regla D1 que la búsqueda: un profesor oculto no aparece.
- El build del frontend genera `dist/robots.txt` con la URL absoluta del sitemap.

Configuración de producción:

- `BACKEND_URL` en Vercel (sin barra final). La función la usa para pedir los datos públicos.
- `APP_BASE_URL` en el backend y `VITE_SITE_URL` en Vercel deben apuntar al **mismo origen público**
  (el dominio canónico). Si `VITE_SITE_URL` falta, el build usa
  `VERCEL_PROJECT_PRODUCTION_URL`; si tampoco existe, `http://localhost:5173`.
- `PUBLIC_SITE_URL` (o `APP_BASE_URL`) es el origen de los canonical en la función. Si falta, en
  preview usa el origen del request y en producción cae a `VERCEL_PROJECT_PRODUCTION_URL` (nunca al
  `Host` del request).
- El `dist/index.html` se incluye en la función vía `functions.includeFiles`; si el preview muestra
  que no está disponible, la función hace un self-fetch a `/index.html` y lo cachea en memoria.

En local, `npm run dev` sirve la SPA y el proxy de Vite manda `/api`, `/sitemap.xml` y `/sitemaps`
al backend. La función y el middleware **no** corren con Vite: para probarlos usá `npx vercel dev`
o un preview deployment. Verificación manual sugerida:

```powershell
curl.exe -A "Twitterbot" http://localhost:3000/profesores/<uuid>
curl.exe http://localhost:3000/sitemap.xml
```

Los perfiles se cachean 60 s (`s-maxage=60`); un profesor despublicado puede seguir en HTML cacheado
hasta ese TTL, pero la API y el **sitemap generado** lo excluyen de inmediato. La copia CDN del
sitemap puede durar hasta 24 h y solo contiene la URL (sin nombre ni datos); el perfil responde 404.
Si la función no puede leer el backend o la plantilla, devuelve el shell del SPA con metadatos por
defecto (`200`, `no-store`).

### Datos de demo (solo desarrollo)

Con el perfil `local`, el backend siembra el dataset demo al arrancar (`app.demo-seed.enabled=true`),
ejecutando `db/seed/demo-data.sql` (idempotente y no destructivo). Contraseña de las cuentas demo:
`Password123` (por ejemplo `admin@claseya.dev`, `profe01..profe55@claseya.dev`,
`alumno01..alumno35@claseya.dev`). También se puede sembrar sin levantar la app:

```powershell
scripts\seed-demo.ps1   # requiere el contenedor claseya-pg corriendo
```

---

## 8. Pruebas y calidad

### Backend

- **Unitarios** (sin Spring ni base): p. ej. `JwtServiceTest`, `JwtSecretValidatorTest`,
  `GoogleIdTokenVerifierTest`, `VerificationAggregatorTest`, `AvailabilityValidationTest`.
- **Integración** (`@SpringBootTest` + MockMvc + **Testcontainers PostgreSQL 18**): stack completo
  —auth, OAuth, catálogo académico, perfiles, búsqueda de profesores, tarjetas, favoritos,
  mensajería, disponibilidad y el circuito de verificación—. Ejecutan contra una base real y
  verifican casos de error, ownership (IDOR), roles y visibilidad.

```powershell
mvn -B clean test                              # suite completa (requiere Docker Desktop activo)
mvn -B test -Dtest=AuthIntegrationTest         # una clase
scripts/test.ps1                               # preflight de Docker + mvn -B clean test
scripts/verify.ps1                             # verificación reproducible (reporta PASS/FAIL)
```

> El repositorio incluye el **Maven Wrapper** (`mvnw`/`mvnw.cmd`, Maven 3.9.16): usalo si no tenés
> Maven instalado (`.\mvnw.cmd -B clean test`).

### Frontend

- **Build/chequeo de tipos:** `npm run build` (ejecuta `tsc` + `vite build`).
- **End-to-end (Playwright):** levanta el stack real (backend con perfil `local` + Vite) sobre la base
  demo y recorre flujos críticos (sesión, búsqueda, perfil de profesor, favoritos, mensajería,
  “Mi anuncio”, transparencia de datos y routing/deep links).

```powershell
# desde la raíz; requiere Docker y el contenedor claseya-pg
npx playwright install chromium   # primera vez
scripts\e2e.ps1                   # levanta su propio backend (determinista)
scripts\e2e.ps1 -ReuseBackend     # reutiliza un backend ya levantado (más rápido)
```

> La cobertura se mide con JaCoCo y se exige en `verify` (piso de 85 % de líneas y 70 % de ramas).
> La referencia verificable sigue siendo la suite de integración y los E2E con Docker activo.

---

## 9. Estructura del proyecto

```
clase-ya/
├─ src/main/java/com/claseya/        # Backend (monolito modular)
│  ├─ model/                 Entidades JPA + enums (no depende de nada)
│  ├─ common/               ApiError, GlobalExceptionHandler, excepciones tipadas, utilidades
│  ├─ user/                 UserRepository (lookup de identidad compartido)
│  ├─ security/             Cadena de filtros, JwtService, JwtAuthenticationFilter,
│  │                        AppUserDetails, CurrentUser, JwtSecretValidator, handlers 401/403
│  ├─ auth/                 Registro / login (BCrypt + AuthenticationManager)
│  ├─ oauth/                Login con Google (validación de id_token)
│  ├─ academic/             Catálogo: University, AcademicUnit, Career, Subject, CareerSubject
│  ├─ student/              StudentProfile
│  ├─ teacher/              Perfil, materias, modalidades, formación, búsqueda y detalle públicos
│  ├─ availability/         Disponibilidad semanal declarada del profesor
│  ├─ favorite/             Favoritos de estudiantes
│  ├─ messaging/            Conversaciones, participantes, mensajes y estado de lectura
│  ├─ verification/         Circuito de verificación académica (profesor + admin)
│  ├─ review/               Opiniones, respuesta del profesor y moderación
│  ├─ safety/               Reportes y bloqueos entre usuarios
│  ├─ notification/         Outbox de emails, worker y transportes SMTP/Brevo
│  └─ bootstrap/            DemoDataSeeder (solo desarrollo)
├─ src/main/resources/
│  ├─ application.yml        Configuración (defaults solo de desarrollo)
│  ├─ db/migration/          Migraciones Flyway V1..V25 (schema)
│  └─ db/seed/demo-data.sql  Dataset demo (idempotente, solo desarrollo)
├─ src/test/java/com/claseya/  Tests unitarios e integración (Testcontainers)
├─ frontend/                 SPA React + TypeScript + Vite
│  ├─ src/api.ts             Cliente de la API REST (tipado)
│  ├─ src/auth/              Contexto de sesión (cookie HttpOnly + /api/auth/me)
│  ├─ src/pages/             Landing, búsqueda, perfil, mensajes, Mi anuncio, cuenta, admin y legales
│  ├─ src/components/        Componentes de UI y de profesor
│  ├─ api/ + middleware.ts   Prerender SEO en Vercel
│  └─ tests/                 Suite E2E de Playwright
├─ docs/                     Specs, ADRs, arquitectura, seguridad, testing, runbooks y guías
├─ scripts/                  test.ps1 · verify.ps1 · e2e.ps1 · load.ps1 · seed-demo.ps1
├─ .github/                  Workflows de CI, escaneo y backup; Dependabot
├─ docker-compose.yml        PostgreSQL 18 para desarrollo local
└─ Dockerfile                Imagen del backend (multi-stage)
```

Módulos hoja: `model` y `common`. El resto puede usar `model`, `common`, `security` y `user`. Existe
reutilización deliberada de helpers de presentación entre módulos (favoritos y mensajería reutilizan
`TeacherSummaryAssembler` y la forma de página genérica), siempre a nivel de **servicio/DTO**.

---

## 10. Estado y próximos pasos

### Implementado
- Autenticación (email/contraseña + Google OAuth) y autorización por roles.
- Catálogo académico (CRUD admin) y perfiles de estudiante y profesor.
- Publicación del anuncio (“Mi anuncio”) con materias, modalidades, formación y disponibilidad.
- Búsqueda pública con filtros, orden estable y paginación; perfil público con distintivo de
  verificación.
- Favoritos y mensajería interna (con contacto que abre conversación).
- Circuito de verificación académica con evidencia documental, auditoría y decisiones de admin.
- Opiniones/rating: una por par estudiante↔profesor, respuesta del profesor y moderación admin.
- Reportes, bloqueos y panel de administración (cuentas, verificaciones, opiniones y reportes).
- Emails de activación, recuperación y aviso de contacto, con outbox y reintentos.
- Operación: sondas de salud, Sentry, backup diario cifrado y runbook de recuperación.

### Pendiente antes del lanzamiento
El estado de cada punto y su evidencia están en el
[tracker de remediación](docs/production-readiness/07-remediation-tracker.md). Los principales:
- **Evidencia documental:** definir el escaneo antivirus y la política de retención (RT-07).
- **Configuración de producción:** terminar de archivar la verificación (RT-01).
- **Cuentas y abuso:** unicidad del email sin distinguir mayúsculas (RT-17), bloqueo por intentos
  fallidos (RT-23) y límites por destinatario en los emails de cuenta (RT-24).
- **Privacidad:** borrado o anonimización de cuentas (RT-20) y purga de datos (RT-19).
- **Entornos:** no hay staging (RT-16).

### Sin implementar, sin fecha
- **Notificaciones in-app**, **chat en tiempo real (WebSockets)**, **MFA** y **refresh tokens**.

### Fuera del alcance actual (documentado, no descartado a futuro)
- **Reservas, agenda online y Calendly** quedaron **deprecadas como rumbo de producto**; las specs y
  documentos se conservan como historia.
- **Pagos** procesados por la plataforma (el acuerdo es entre las partes).
- Búsqueda full-text (Elasticsearch), caché (Redis) y PostGIS: solo si el catálogo o la geografía lo
  exigen; hoy todo es PostgreSQL.

---

## 11. Autor y repositorio

- **Repositorio:** https://github.com/AgustinMohr/clase-ya
- **Autor:** Agustin Mohr ([@AgustinMohr](https://github.com/AgustinMohr)).

ClaseYa es un proyecto **personal y académico** de desarrollo full-stack: nace como un caso de
estudio para llevar a la práctica, de punta a punta, un producto real —modelo de dominio, seguridad,
base de datos versionada con Flyway, arquitectura modular, tests de integración y E2E— guiado por un
flujo de trabajo de **spec-driven development**.

**Licencia:** el repositorio no declara una licencia por el momento. Si necesitás usarlo, contactá al
autor.

---

**Documentación adicional:** [`docs/development-workflow.md`](docs/development-workflow.md) (flujo de
trabajo), [`docs/product/`](docs/product/) (producto), [`docs/architecture/`](docs/architecture/)
(arquitectura, seguridad, ADRs), [`docs/specs/`](docs/specs/) (specs activas),
[`docs/runbooks/`](docs/runbooks/) (recuperación) y [`SECURITY.md`](SECURITY.md) (reporte de
vulnerabilidades).
