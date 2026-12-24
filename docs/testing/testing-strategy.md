# ClaseYa — Estrategia de testing (tal como se ejecuta)

Documenta cómo se ejecutan realmente los tests del proyecto.

## Tipos de tests

- **Unitarios** (sin Spring ni DB, con mocks donde hace falta): JWT (`JwtServiceTest`,
  `JwtSecretValidatorTest`), rate limiting (`security/ratelimit/*Test`), política de contraseñas,
  CAPTCHA de Turnstile, validación del `id_token` de Google y almacenamiento/escaneo de evidencia
  (`S3DocumentStorageTest`, `ClamAvDocumentScannerTest`, `VerificationDocumentServiceTest`).
- **Integración** (`*IntegrationTest`, con `@SpringBootTest` + MockMvc + Testcontainers):
  prueban el stack completo sobre PostgreSQL 18 real (auth, dominio académico, perfiles, búsqueda,
  favoritos, mensajería, disponibilidad, verificación, reviews/rating, admin, outbox, sitemap/SEO,
  endurecimiento HTTP y contratos de payload (`ApiContractIntegrationTest`). La
  suite actual tiene **552 métodos de test** (unitarios + integración, conteo estático) y **2 reglas
  ArchUnit** (`ArchitectureTest`: sin ciclos y `teacher` no depende de availability/verification).
  El frontend suma **138 tests de Vitest** (lógica pura, transporte HTTP, metadatos SEO y componentes)
  y **46 E2E** de Playwright (conteos del 2026-12-24; backend y E2E por conteo estático).
- **SEO-001**: `SitemapIntegrationTest` cubre visibilidad D1, XML, chunks, 404 y cache headers;
  `src/seo/metadata.test.ts` cubre canonical/indexabilidad y los builders del servidor
  (importados de `api/seo.ts`), incluido JSON-LD, escaping y ausencia de PII;
  `src/seo/handler.test.ts` cubre el routing y el fail-open de la función de Vercel;
  `src/hooks/usePageMeta.test.tsx` cubre canonical/robots y la limpieza de JSON-LD obsoleto;
  `src/seo/robots.test.ts` cubre `robots.txt`. La función de Vercel se valida en un preview
  deployment (no corre bajo Vitest).

## Infraestructura compartida

- `AbstractPostgresTest`: arranca **un contenedor** `postgres:18` por JVM (singleton + shutdown
  hook; se evita el ciclo por-clase de Testcontainers que colgaba en Windows) y registra
  datasource + `jwt.secret`/`jwt.expiration` de test vía `@DynamicPropertySource`.
- `AbstractWebIntegrationTest`: `@SpringBootTest` + `@AutoConfigureMockMvc`, helpers HTTP
  (`postJson`, `putJson`, `getJson`, `deleteJson` con charset UTF-8 explícito), creación de
  usuarios/tokens (`createUser`, `bearer`, `adminBearer`) y parseo JSON.
- `ArchitectureTest` (ArchUnit) no requiere Docker: verifica que los módulos no tengan ciclos y que
  `teacher` no dependa de `availability`/`verification`.

## Load smoke (k6)

- `scripts/load.ps1` ejecuta `scripts/load/search-and-inbox.js` con la imagen Docker
  `grafana/k6:2.3.0` (fijable con `-K6Image`); no agrega dependencias Maven/npm.
- Mide `GET /api/teachers` y `GET /api/conversations` con `p95 < 800 ms` y
  `http_req_failed < 1 %` como presupuesto inicial.
- Requiere un backend corriendo y `claseya-pg`; para el dataset de ~5.000 profesores se apunta
  `-BaseUrl` a staging. Detalle: `docs/testing/load-testing.md`.

## Convenciones

- Clases de integración anotadas `@Transactional` → cada test hace rollback y no necesita limpieza
  manual; los datos se crean vía repositorios en el propio test (semillas locales por clase).
- Naming: `verbo_caso_resultado` (p. ej. `student_canCreateOwnProfile_thenGetMe`,
  `duplicateFavorite_returns409`).
- Verificación de respuestas con AssertJ + `jsonPath` sobre el body DTO (no se devuelven entidades).
- `application.yml` de la app usa `spring.jackson.default-property-inclusion: non_null`: los
  asserts sobre campos nulos deben usar `.has("campo")`, no `.get(...).isNull()`.
- El charset y la zona horaria están forzados en `pom.xml` para el JVM de tests
  (`-Duser.timezone=UTC`, `-Dfile.encoding=UTF-8`) y Docker API (`-Dapi.version=1.43`).

## Comandos

```powershell
mvn -B clean test          # suite completa (requiere Docker Desktop activo)
mvn -B test -Dtest=XxxIntegrationTest    # una clase
mvn -B test "-Dtest=XxxIntegrationTest#metodo"  # un método
scripts/test.ps1           # preflight de docker + mvn -B clean test
scripts/verify.ps1         # verificación reproducible, reporta PASS/FAIL
scripts/load.ps1           # load smoke k6 (requiere backend + claseya-pg)
```

Docker Desktop debe estar corriendo para los tests de integración (Testcontainers). No se dejan
procesos en segundo plano ni se usa `spring-boot:run` para verificar.

## Reglas

- Tests obligatorios para todo cambio de comportamiento.
- El patrón de verificación de una feature incluye: casos felices, errores esperados, ownership/
  IDOR, roles, visibilidad y "sin datos privados en la respuesta".
- Los asserts de seguridad (401/403/404 de no-revelación) van en la suite de integración.
