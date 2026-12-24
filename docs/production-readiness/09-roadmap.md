# 09 — Roadmap a producción

- Fecha: 2026-12-16
- Base: `07-remediation-tracker.md` (estado al 2026-12-09) y revisión del repositorio en `dev` (`6183180`).
- Propósito: ordenar en fases lo que falta para pasar de **NO-GO** a **beta cerrada** y luego a **lanzamiento público**. El detalle técnico, la evidencia y los criterios de cierre de cada ítem siguen en `07`; este documento no los repite.
- Responsable: **Prop.** = propietario (paneles de Render, GitHub, Neon, Brevo, R2, Vercel o una decisión); **Agente** = cambio en el repositorio vía PR a `dev`.
- Esfuerzo: S ≤ medio día · M 1–3 días · L > 3 días (orientativo, igual que en `07`).

---

## Estado de partida

- P1: 7 de 10 cerrados. **Abiertos: RT-01 (config de Render), RT-02 (protección de `main`), RT-07 (evidencia documental).**
- P2: 7 cerrados, 18 abiertos. P3: 2 cerrados, resto en backlog.
- `dev` tiene 39 commits que no están en `main` (PostgreSQL 18 en tests, Sentry 8.67, AWS SDK, Vite, Bucket4j, fix de test inestable). Producción no los tiene.
- **Riesgo detectado al armar este roadmap:** el propietario informó `SCAN_ENABLED=true` en Render. El escáner falla cerrado (`ClamAvDocumentScanner`): si no hay un ClamAV alcanzable en `CLAMAV_HOST`, **toda subida de evidencia devuelve 503** y ningún docente puede verificarse. Hay que comprobarlo primero (paso F0.4).

---

## Fase 0 — Cerrar los P1 → habilita **beta cerrada**

Objetivo: ningún P1 abierto y producción en el mismo código que `dev`.

| Paso | Ítem | Acción | Resp. | Esf. |
|---|---|---|---|---|
| F0.1 | RT-02 | GitHub → Settings → Rules: ruleset para `main` con los checks obligatorios `Backend (Maven + Testcontainers)`, `Frontend (typecheck + build + audit)` y `E2E (Playwright + demo seed)`, sin force-push ni borrado. Sin revisión obligatoria (decisión del propietario del 2026-11-23). Activar secret scanning y push protection. | Prop. | S |
| F0.2 | RT-02 | Añadir `.github/CODEOWNERS`; abrir un PR de prueba con un check fallando y confirmar que no se puede mergear. | Agente + Prop. | S |
| F0.3 | RT-45 | PR `dev` → `main` con CI verde; verificar el deploy en Render (commit desplegado = HEAD de `main`, `/actuator/health/readiness` en 200, Sentry sin errores nuevos). | Agente prepara, Prop. mergea | S |
| F0.4 | RT-07 | **Comprobar subida real de evidencia en producción** con una cuenta docente de prueba. Si devuelve 503 → no hay ClamAV: aplicar la decisión D1. | Prop. | S |
| F0.5 | RT-07 | Según D1: (a) desplegar ClamAV como servicio privado en Render y configurar `CLAMAV_HOST`/`CLAMAV_PORT`, probar con EICAR; o (b) `SCAN_ENABLED=false` + aceptación escrita del riesgo con bucket privado. En ambos casos `ALLOW_UNSCANNED_EVIDENCE=false` salvo que se elija (b). | Prop. | S–M |
| F0.6 | RT-07 | R2: bucket privado, sin acceso público, clave con permisos mínimos (solo ese bucket), lifecycle según la retención decidida en D2. Plan para los `bytea` legados (si los hay). | Prop. | S |
| F0.7 | RT-07 | Endurecer `DocumentContentValidator` (rechazar PDF con `/JavaScript`, `/Launch`, `/EmbeddedFile`), con tests. Requiere spec (N2). | Agente | M |
| F0.8 | RT-01 | Render → Environment: archivar captura **sin valores** de `SPRING_PROFILES_ACTIVE` (vacío), `DEMO_SEED=false`, `AUTH_LOG_ACTIVATION_LINKS=false`, `MESSAGE_LINK_LOG=false`, `CAPTCHA_ENABLED=true`, `BEHIND_TRUSTED_PROXY`, `STORAGE_PROVIDER`, `SCAN_ENABLED`. Registrar una cuenta de prueba y confirmar que el enlace de activación **no** aparece en los logs. | Prop. | S |
| F0.9 | — | Actualizar `07` con las evidencias y marcar RT-01, RT-02 y RT-07 como CLOSED. | Agente | S |

**Gate beta cerrada:** F0.1–F0.9 completos; flujo registro → activación → login → búsqueda → mensaje → subida de evidencia → revisión admin probado a mano en producción.

---

## Fase 1 — Seguridad de cuentas y abuso → requisito para **abrir al público**

| Paso | Ítem | Acción | Resp. | Esf. |
|---|---|---|---|---|
| F1.1 | RT-17 | Email único sin distinguir mayúsculas: consulta previa de duplicados en Neon (`lower(email)`), migración `V26` con índice único sobre `lower(email)`, normalización en registro/login/OAuth, test. | Agente (+ Prop. corre la consulta) | S |
| F1.2 | RT-24 | Buckets de rate limit propios para recuperación, reenvío y activación, con límite por destinatario (hash del email). | Agente | M |
| F1.3 | RT-23 | El bloqueo por intentos fallidos no debe dejar fuera al dueño legítimo: bloqueo por cuenta+IP o exigir CAPTCHA en lugar de 429. Según D3. | Agente | M |
| F1.4 | RT-25 | `HumanGate` no debe bloquear toda la SPA si el backend cae; decidir si el backend exige la cookie humana en rutas sensibles (D4). | Agente | M |
| F1.5 | RT-26 | Reglas de subida/edición de credenciales en `UNDER_REVIEW`/`VERIFIED` (D5), guardas y tests. | Agente | M |
| F1.6 | RT-27 | Mismo orden de bloqueo (perfil → credencial) en subida y decisión; test de concurrencia cruzada. | Agente | M |
| F1.7 | RT-29 | `photoUrl`: allowlist de hosts o solo subida propia (D6); `referrerPolicy="no-referrer"` y `img-src` acotado en CSP. | Agente | M |
| F1.8 | RT-22 | Caché con TTL para el sitemap y límite en GET públicos. | Agente | M |

---

## Fase 2 — Datos, privacidad y operación → requisito para **abrir al público**

| Paso | Ítem | Acción | Resp. | Esf. |
|---|---|---|---|---|
| F2.1 | RT-20 | Borrado/anonimización de cuenta a pedido del usuario (derecho de supresión, Ley 25.326). Política (D7) + spec + endpoint + UI. | Prop. decide, Agente implementa | L |
| F2.2 | RT-19 | Purga programada de outbox enviado, tokens vencidos y, según D2, mensajes y evidencia. | Agente | M |
| F2.3 | RT-15 | Logs estructurados (`LOGGING_STRUCTURED_FORMAT_CONSOLE=ecs`) y emails enmascarados en logs de envío. | Agente | S |
| F2.4 | RT-18 | Reclasificar `scan_status = CLEAN` legado que nunca se escaneó (consulta previa + migración). | Agente (+ Prop. consulta) | S |
| F2.5 | RT-13 | Trivy bloqueante para CRITICAL y también en PR que toquen `Dockerfile`/`pom.xml`; imágenes base con versión exacta; Dependabot para `docker`. | Agente | S |
| F2.6 | RT-16 | Staging: segundo servicio de Render desde `dev` + branch de Neon, variables propias, sin datos reales. | Prop. (+ Agente documenta) | M |
| F2.7 | RT-21 | `EXPLAIN` de búsqueda por materia/ciudad en un branch de Neon con datos sintéticos; índices solo con evidencia. | Agente + Prop. | M |

**Gate lanzamiento público:** Fases 0, 1 y 2 completas (F2.6 y F2.7 pueden quedar como riesgo aceptado por escrito si el tráfico inicial es bajo).

---

## Fase 3 — Robustez del frontend y UX → mejora continua tras el lanzamiento

| Paso | Ítem | Acción | Resp. | Esf. |
|---|---|---|---|---|
| F3.1 | RT-30 | Cliente HTTP: timeout propio para subidas, reintento solo en fallo CSRF real, respuestas no JSON como `ApiError`. | Agente | M |
| F3.2 | RT-32 | `AbortSignal` en búsqueda y mensajes; estados de error visibles en lugar de `.catch(() => undefined)`. | Agente | M |
| F3.3 | RT-31 | Idempotencia de POST (registro, mensaje, reseña, reporte), según D8. | Agente | M |
| F3.4 | `TODO.md` | Autocompletado de materias; delay al elegir modalidad; transición claro/oscuro; mensaje al intentar agregarse a uno mismo a favoritos; subida de formación sin botón "subir"; diseño de los correos de activación y recuperación. | Agente | M |
| F3.5 | RT-33..RT-35 | Matriz de roles, acceso cruzado a documentos, tests de auth en frontend, E2E con estado aislado. Se hacen junto a cada fix de las fases anteriores cuando aplique. | Agente | L |

## Fase 4 — Backlog P3

RT-36 a RT-44 (CSP sin `unsafe-inline`, revocación por `jti`, accesibilidad, limpieza de archivos de trabajo en la raíz: `review.md`, `review2.md`, `hallazgos-2026-11-11.md`, `comandos.txt`, etc.). Se toman por oportunidad.

---

## Decisiones pendientes del propietario

Sin estas decisiones no se escribe el código correspondiente.

| ID | Decisión | Opciones | Bloquea |
|---|---|---|---|
| D1 | Escaneo de evidencia | (a) ClamAV como servicio privado en Render (coste mensual, ~1–2 GB de RAM); (b) sin escaneo, bucket privado y riesgo aceptado por escrito. **Decidido 2026-12-24: (b)**, ver ADR-036 | F0.5, RT-07 |
| D2 | Retención | Cuánto se guardan la evidencia tras la decisión, los mensajes y las cuentas inactivas | F0.6, F2.2 |
| D3 | Bloqueo de cuenta | Cuenta+IP, o CAPTCHA en lugar de bloqueo | F1.3 |
| D4 | Human check | Exigirlo en el backend en rutas sensibles, o solo degradar `HumanGate` | F1.4 |
| D5 | Credenciales en revisión/verificadas | Bloquear cambios, o permitirlos y volver el estado a `PENDING` | F1.5 |
| D6 | Fotos de perfil | Allowlist de hosts o solo subida propia | F1.7 |
| D7 | Borrado de cuenta | Borrado duro, anonimización, o mixto (anonimizar reseñas y mensajes) | F2.1 |
| D8 | Idempotencia | Clave de idempotencia en el contrato de la API, o aceptar duplicados raros | F3.3 |

---

## Orden de ejecución

```
F0.1 → F0.3 → F0.4 → (D1) F0.5 → F0.6 → F0.8 → F0.9   ⇒ beta cerrada
            └→ F0.2, F0.7 en paralelo
F1.1 → F1.2 → F1.3 … F1.8  ┐
F2.3, F2.4, F2.5           ├⇒ lanzamiento público
(D7) F2.1, (D2) F2.2, F2.6 ┘
Fase 3 y 4: continuo
```

Cada paso de código: una rama, PR a `dev`, CI verde y actualización de `07` al cerrar.
