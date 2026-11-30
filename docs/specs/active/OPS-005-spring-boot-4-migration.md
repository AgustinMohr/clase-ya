# OPS-005 — Migración a Spring Boot 4.1

**Estado:** aprobada por el propietario (2026-11-30), en implementación. **Decisión de arquitectura:** `ADR-035`.

## 1. ID

`OPS-005` — Migración del backend de Spring Boot 3.5.16 a 4.1.x.

## 2. Objetivo

Salir de la línea 3.5, que no tiene corrección abierta para CVE-2026-47884 y CVE-2026-47890
(`spring-webmvc` 6.2.19), sin cambiar el comportamiento observable del producto.

## 3. Contexto

- Trivy marca ambos CVE como `critical`. La corrección abierta es Spring Framework 7.0.9 o posterior.
- Búsqueda en `pom.xml` y `src/main`: sin `XsltView`, SSE, motores de vistas ni WebFlux. No se
  observan las condiciones de explotación (fuentes secundarias; falta revisar el aviso oficial).
- Compilación de prueba descartable (2026-11-30, Boot 4.1.3, sobre `dev`): resuelve dependencias y
  `mvn test-compile` termina en `BUILD SUCCESS` tras cambios de paquetes en unos 28 archivos.
  **No se ejecutó ningún test** (Docker apagado).

## 4. Actores

Sistema (backend), operador (propietario). Sin cambios para STUDENT, TEACHER ni ADMIN.

## 5. Requisitos funcionales

- **RF-1** El backend corre sobre Spring Boot 4.1.x (Spring Framework ≥ 7.0.9) con Java 17.
- **RF-2** El contrato de la API no cambia: mismos paths, status, nombres de campos, omisión de
  `null`, formato de fechas y forma de `ApiError`.
- **RF-3** Autenticación, autorización, CSRF, CORS, cookies, rate limiting y `OriginSecretFilter` se
  comportan igual.
- **RF-4** Flyway aplica y valida `V1..V{n}` sin migraciones nuevas; `ddl-auto=validate` arranca.
- **RF-5** Las sondas `/actuator/health`, `/liveness` y `/readiness` responden igual.
- **RF-6** Sentry sigue reportando los 500 y los logs `ERROR`, con el mismo scrubbing.
- **RF-7** Login con Google, correo (Brevo/SMTP), Turnstile y almacenamiento S3 siguen funcionando.

## 6. Requisitos no funcionales

- El arranque en frío en Render queda dentro de `start-period=300s`. Medir antes y después.
- Sin consultas nuevas por request (revisar las consultas con `EntityGraph` bajo Hibernate 7).
- Cobertura JaCoCo dentro de los mínimos actuales (85 % líneas, 70 % ramas).

## 7. Seguridad

- Spring Security 6.5 → 7.1: la matriz de acceso actual es el contrato y no se relaja.
- Se quitan los overrides de versiones de Boot 3.5 (Jackson, Tomcat, Netty, Log4j, PostgreSQL) y se
  conserva un override solo si el escaneo lo exige.
- `jjwt-jackson` sigue usando Jackson 2 en runtime junto a Jackson 3: aceptado, se revisa con Trivy.

## 8. Invariantes

- No se edita ninguna migración histórica.
- Ningún DTO expone campos nuevos.
- Los fallos de login siguen devolviendo el mensaje genérico.

## 9. API contract

Sin cambios.

## 10. Datos afectados

Ninguno. Sin `V{n+1}`. Cambia Flyway (12.x) y Hibernate (7.4): verificar contra PostgreSQL 16 en
tests y contra PostgreSQL 18 (Neon) en un branch descartable antes de producción.

## 11. Plan y change budget

| Archivos | Cambio |
|---|---|
| `pom.xml` | parent 4.1.x; `starter-webmvc`; `starter-restclient` (detectado en implementación: auto-configuración de `RestClient.Builder`); `starter-flyway`; `sentry-spring-boot-4-starter` + Sentry 8.66.0; starters de test `webmvc-test` y `security-test`; artefactos `testcontainers-postgresql` y `testcontainers-junit-jupiter` (2.0.x) |
| Java `main` (6) | `tools.jackson.databind.ObjectMapper`; nuevos paquetes de `HealthIndicator` y `ErrorController` |
| Java `test` (~22) | Jackson 3, `AutoConfigureMockMvc`, API deprecada de `PostgreSQLContainer` |
| `application.yml` | solo propiedades renombradas que se detecten (`spring-boot-properties-migrator` temporal, no se commitea) |
| `README.md`, `AGENTS.md` (local) | versión del stack |

Dependencias nuevas: solo los reemplazos listados. Migraciones: ninguna.
Fuera del presupuesto: cualquier cambio de seguridad, schema o contrato obliga a detenerse.

Orden: rama desde `dev` → compilar → `mvn -B clean verify` → E2E → Trivy → PR a `dev` → prueba
contra branch de Neon → PR `dev` → `main` → verificación en producción.

## 12. Criterios de aceptación

- **CA-1** `mvn -B clean verify` en verde, con el mismo número de tests o más (RF-1..RF-6).
- **CA-2** `ApiContractIntegrationTest` en verde sin relajar aserciones; test que fije el formato de
  fechas y la omisión de `null` si hoy no existe (RF-2).
- **CA-3** E2E de Playwright en verde (RF-2, RF-3).
- **CA-4** Trivy sin CVE-2026-47884 ni CVE-2026-47890.
- **CA-5** Arranque contra un branch de Neon (copia de producción) sin errores de Flyway ni de
  validación (RF-4).
- **CA-6** En producción: sondas 200, login por contraseña y Google, registro con correo, un
  mensaje entre cuentas, subida de un documento y sin errores nuevos en Sentry durante 24 h.

## 13. Rollback

Volver a desplegar en Render el último despliegue 3.5.16. Es seguro porque no hay migraciones; se
verifica en CA-5 que Flyway 12 no altere `flyway_schema_history` de forma incompatible con la
versión anterior. Sacar snapshot de Neon antes del despliegue.

## 14. Out of scope

Spring Boot 4.2, Java 21 o posterior, reemplazar `jjwt`, funciones nuevas de Framework 7,
actualizar dependencias no obligadas por la migración, cambios de frontend.

## 15. Definition of Done

DoD de `AGENTS.md` más CA-1..CA-6 y el tracker actualizado.
