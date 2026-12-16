# ADR-035 — Migrar el backend a Spring Boot 4.1

**Estado:** Aceptado (2026-11-30, aprobado por el propietario). Enmienda 2026-12-09: el propietario adoptó 4.2.0 (PR #105, mergeado en `dev`); `main` debe alinearse con `dev` tras repetir CA-5 con 4.2.0.
**Origen:** CVE-2026-47884 y CVE-2026-47890 en `spring-webmvc` 6.2.19.
**Relacionado:** `OPS-005`, `ADR-018`.

## Contexto

La corrección abierta de ambos CVE está en Spring Framework 7.0.x, que corresponde a Spring Boot 4.
No se observan en el código las condiciones de explotación, así que no es una emergencia, pero la
línea 3.5 no ofrece ese arreglo sin soporte comercial.

## Decisión

1. Migrar a **Spring Boot 4.1.x** (último parche), no a 4.2.0, recién publicada.
2. Usar los **starters modulares** de Boot 4, no `spring-boot-starter-classic`.
3. Pasar el código propio a **Jackson 3**, sin `spring-boot-jackson2`, que está deprecado. Las
   diferencias de serialización se controlan con tests de contrato; si aparece una que cambie la API,
   se evalúa `spring.jackson.use-jackson2-defaults` antes de aceptar el cambio.
4. Mantener Java 17.

## Alternativas descartadas

- **Quedarse en 3.5 y aceptar el riesgo por escrito:** menor trabajo, pero sin parches abiertos
  futuros.
- **Compilaciones parcheadas de terceros o soporte comercial:** costo o proveedor nuevo.
- **Puente con `starter-classic` y `jackson2`:** menos cambios hoy, segunda migración después.

## Consecuencias

- Positivas: parches abiertos, dependencias al día, se eliminan overrides manuales del `pom.xml`.
- Negativas: cambian Security, Hibernate, Jackson, Tomcat, Flyway y Testcontainers a la vez; el
  riesgo está en el comportamiento en runtime, que solo cubren los tests y la verificación en un
  entorno real.
- No hay staging (RT-16): la validación previa a producción usa un branch de Neon.
