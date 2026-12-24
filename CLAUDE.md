# CLAUDE.md — ClaseYa

## Reglas indispensables
1. **La seguridad no se negocia.** Nunca debilitar autenticación, autorización, protección de datos ni validaciones para facilitar una implementación.
2. **Primero la integridad de los datos.** Preservar invariantes de negocio, consistencia transaccional y datos existentes.
3. **Respetar la arquitectura existente.** Sin arquitecturas, tecnologías ni abstracciones nuevas sin una necesidad demostrable.
4. **Verificación con evidencia.** Una tarea no está terminada sin verificaciones apropiadas y resultados reales.
5. **Simplicidad antes que ingeniería.** Resolver el problema actual con la menor complejidad posible, sin comprometer calidad ni seguridad.

## Límites de esta notebook (8 GB de RAM)
- No ejecutes compilaciones, pruebas ni servidores en paralelo.
- Antes de usar Maven, npm o Playwright, revisá si ya hay uno corriendo.
- Mientras desarrollás, ejecutá solo las pruebas relacionadas con el cambio. La suite completa y la cobertura, solo al final o si la pido.
- Playwright: un solo worker.
- Al terminar, cerrá los servidores y procesos que hayas iniciado.

## 1. Project Context
- **Propósito:** directorio y contacto seguro entre estudiantes y profesores particulares.
- **Problema:** encontrar un profesor confiable por materia y zona sin exponer datos personales.
- **Usuarios y roles:** visitante (busca sin cuenta), `STUDENT` (incluye padres o tutores que gestionan a un menor), `TEACHER` y `ADMIN`. Nadie puede registrarse como `ADMIN`.
- **Existente:** registro con activación por email, recuperación de contraseña y Google OAuth; perfiles; anuncio del profesor (materias, modalidades, precio, disponibilidad); búsqueda pública con filtros; favoritos; contacto y mensajería interna; verificación documental con revisión de un admin; opiniones; reportes y bloqueos; panel admin; SEO.
- **Pendiente:** ver `docs/production-readiness/07-remediation-tracker.md` (RT-*) y `09-roadmap.md`. No implementados: notificaciones in-app, chat en tiempo real, MFA, refresh tokens.
- **Límites del producto:** ClaseYa **no** gestiona reservas, agenda ni pagos; eso se acuerda entre las partes.
- **Stack:** Spring Boot 4 + Java 17 + PostgreSQL 18 (Neon) con Flyway; React + TypeScript + Vite. Deploy: Render (API) y Vercel (SPA + proxy `/api`).

## 2. Engineering Principles
Simplicity First · YAGNI · KISS · SOLID · DRY · Separation of Concerns · Maintainability · Fail Fast · Minimal Dependencies.
- Preferir soluciones simples, explícitas y mantenibles.
- No introducir abstracciones ni patrones sin necesidad, ni por moda.
- No introducir complejidad para resolver problemas hipotéticos.
- No agregar dependencias sin justificación.
- No refactorizar fuera del alcance de la tarea.
- No modificar funcionalidades existentes sin analizar sus consecuencias.
- No sacrificar seguridad ni integridad para simplificar.

## 3. Architecture Rules
- **Backend:** monolito modular en `com.claseya.<dominio>`. Respetar los límites entre módulos; `model` y `common` son hojas.
- **Capas:** Controller (HTTP y `@Valid`) → Service (reglas de negocio y `@Transactional`) → Repository.
- **API:** DTOs (records); nunca exponer entidades JPA. Errores con la forma `ApiError`. Respetar los contratos REST existentes.
- **Identidad:** resolver al usuario siempre desde el `SecurityContext` (`CurrentUser`); nunca desde ids enviados por el cliente.
- **Persistencia:** PostgreSQL es la fuente de verdad. Flyway es dueño del esquema: migración nueva `V<n>__*.sql`, nunca editar una existente. Hibernate en `validate`.
- **Frontend:** separar UI, estado y llamadas a la API (`api.ts`). Las reglas de visibilidad y de negocio no viven en el frontend.
- **Integridad del dominio:** las reglas de negocio se aplican en el backend; la validación del frontend es solo UX.
- **Integridad de los datos:** proteger las invariantes importantes también en la base (NOT NULL, UNIQUE, FK, CHECK) y con transacciones.
- **Compatibilidad hacia atrás:** antes de cambiar contratos de API, DTOs o el esquema, analizar el impacto sobre consumidores y datos existentes.

## 4. Development Workflow
1. **Understand:** entender el pedido; leer el código y las specs relacionadas (`docs/specs/`); identificar reglas de negocio, dependencias e impacto.
2. **Plan:** definir la solución, los archivos afectados, los riesgos y los tests. Para cambios complejos (comportamiento, seguridad, esquema o contrato), presentar el plan antes de implementar.
3. **Implement:** de forma incremental, respetando la arquitectura y sin cambios ajenos a la tarea; agregar o actualizar tests.
4. **Verify:** tests relevantes, compilación, revisión de seguridad, revisión del diff y regresiones.
5. **Report:** qué se hizo, archivos modificados, tests ejecutados con su resultado, y limitaciones o riesgos pendientes.

## 5. Testing & Verification
- Lógica de negocio → unit tests. Repositorios y persistencia → integración (Testcontainers). API REST → integración y contrato (MockMvc). Componentes → Vitest + Testing Library. Flujos completos → Playwright cuando corresponda. Cambios transversales → la suite de regresión pertinente.
- Todo cambio: build, lint o typecheck según corresponda. Una compilación exitosa no alcanza.
- Todo bug corregido lleva, cuando sea viable, un test que reproduzca el comportamiento defectuoso.
- Corregir la causa raíz. Nunca borrar un test porque falla ni cambiar una aserción para ocultar un bug.
- No afirmar que se ejecutaron tests que no se ejecutaron. Si no se pueden ejecutar, explicar por qué.
- Comandos: backend `./mvnw -B test -Dtest=<Clase>` (completo: `./mvnw -B clean verify`, requiere Docker); frontend `npm run lint`, `npm test`, `npm run build`; E2E `scripts/e2e.ps1`.

## 6. Security & Data Integrity
- **Autenticación y autorización:** RBAC, mínimo privilegio, autorización en el servidor, validación de ownership y prevención de IDOR (un recurso ajeno responde 404).
- **Privacidad:** minimización de datos; nada de PII en logs, respuestas ni errores; protección de datos sensibles; manejo seguro de archivos; privacidad por diseño.
- **Seguridad de la aplicación:** OWASP Top 10; validación de entradas y codificación de salidas; consultas parametrizadas (sin SQL concatenado); CSRF y XSS; sesión segura (cookie `HttpOnly`); secretos solo en variables de entorno, nunca en el código ni en logs.
- No desactivar controles existentes (CSRF, rate limit, CAPTCHA, escaneo, `ProductionConfigValidator`) para hacer pasar algo.
- **Ante cualquier duda que pueda comprometer la privacidad, la autorización o la integridad de los datos: detenerse, investigar y consultar antes de seguir.**

## 7. Git & Delivery
- Ramas: `main` = producción; `dev` = integración y pruebas; `feat/*` = funcionalidades; `fix/*` = correcciones. Los PRs van a `dev`.
- No trabajar directamente sobre `main`. Respetar la rama y el estado actual del repo; no sobrescribir cambios del usuario.
- Nada de comandos destructivos de Git sin autorización (`reset --hard`, `push --force`, borrar ramas, etc.).
- No hacer push, merge ni deploy sin autorización explícita.
- Cambios acotados; revisar `git diff` antes de entregar.
- No incluir archivos temporales, secretos ni artefactos generados.
