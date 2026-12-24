# ADR-036 — Evidencia documental sin antivirus durante el MVP

**Estado:** Aceptado (2026-12-24, decisión del propietario: opción (b) de D1, sin costo).
**Origen:** CR-03 de la revisión de código del 2026-12-24; decisión D1 de `09-roadmap.md`.
**Relacionado:** RT-07, RT-18, RT-42, `STOR-002`.

## Contexto

Producción tenía `SCAN_ENABLED=true`, pero no hay ningún servicio ClamAV desplegado. Con el escaneo
activo, `ClamAvDocumentScanner` falla cerrado, así que **toda subida de evidencia respondía 503** y
los profesores no podían pedir verificación. Desplegar ClamAV en Render es un servicio privado de
pago (~1–2 GB de RAM), y el propietario no quiere costos por ahora.

## Decisión

1. En Render: `SCAN_ENABLED=false` y `ALLOW_UNSCANNED_EVIDENCE=true`. `ProductionConfigValidator`
   solo admite esta combinación con el reconocimiento explícito, así que el riesgo queda declarado
   en la configuración.
2. Los documentos se guardan con `scan_status=UNSCANNED` (`NoopDocumentScanner`). No se marca
   ninguno como `CLEAN` sin escaneo real.
3. Se acepta el riesgo residual mientras dure el MVP, con estas mitigaciones vigentes en el código:
   - solo PDF (magic number `%PDF-`), 10 MB por archivo, hasta 5 archivos o 25 MB por credencial;
   - nombre de archivo saneado;
   - almacenamiento en R2 vía `S3DocumentStorage`, que no genera URLs públicas ni firmadas: la
     descarga pasa siempre por el backend, solo para el profesor dueño o un admin, como
     `attachment` y con `nosniff`, nunca inline. **Falta verificar** que el bucket de R2 no tenga
     acceso público habilitado (RT-07 punto 5.2);
   - rate limit `UPLOAD_USER` por usuario.
4. Práctica operativa para el admin: abrir la evidencia en el visor de PDF del navegador (que corre
   en un sandbox), no en un lector de escritorio con JavaScript habilitado, y no reenviarla.

## Riesgo aceptado

Un profesor podría subir un PDF malicioso (exploit del lector o JavaScript embebido). La víctima
posible es el admin que lo abre, no otros usuarios: la evidencia nunca se publica. La probabilidad
es baja (cuenta activa, flujo de verificación, archivos limitados) y la mitigación principal es la
práctica del punto 4.

## Cuándo revisar esta decisión

- Al pasar a un plan pago de Render o tener presupuesto para ClamAV: volver a la opción (a)
  (`SCAN_ENABLED=true`, `CLAMAV_HOST`, prueba con EICAR) y `ALLOW_UNSCANNED_EVIDENCE=false`.
- Si aumenta el volumen de verificaciones o hay más de un admin revisando.
- Ante cualquier incidente con un archivo subido.

## Alternativas descartadas

- **(a) ClamAV como servicio privado en Render:** es la opción correcta a largo plazo, pero tiene
  costo mensual.
- **Mantener `SCAN_ENABLED=true` sin ClamAV:** deja la verificación documental inutilizable (503).
- **Escaneo con un servicio externo de terceros:** agrega un proveedor y envía documentos con datos
  personales fuera de la infraestructura actual.

## Consecuencias

- Positivas: la subida de evidencia vuelve a funcionar en producción, sin costo.
- Negativas: la evidencia no se escanea; queda pendiente el endurecimiento de la validación de PDF
  (`/JavaScript`, `/Launch`; RT-07 punto 5.3, roadmap F0.7) como mitigación adicional sin costo.
