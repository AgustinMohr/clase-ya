## Flujo de trabajo y reglas de Git

El proyecto utiliza una estrategia GitFlow simplificada.

### 1. Estrategia de ramas

**Ramas permanentes:**
- `main`: Código estable y listo para producción.
- `dev`: Rama de integración para cambios aprobados.

**Ramas temporales:**

| Prefijo | Propósito | Rama base |
|---|---|---|
| `feat/` | Nuevas funcionalidades | `dev` |
| `fix/` | Corrección de errores | `dev` |
| `refactor/` | Mejoras de código | `dev` |
| `test/` | Pruebas | `dev` |
| `docs/` | Documentación | `dev` |
| `chore/` | Mantenimiento | `dev` |
| `hotfix/` | Correcciones críticas en producción | `main` |

Utilizar nombres descriptivos en kebab-case. Ejemplo: `feat/teacher-search`.

### 2. Antes de realizar cambios

Inspeccionar siempre:

```bash
git status --short --branch
git branch --show-current
git log -5 --oneline
```

Reglas:
- Nunca trabajar directamente sobre `main`.
- Trabajar en una rama por tarea, creada desde `dev`; los cambios llegan a `dev` por Pull Request.
- Respetar la rama y el estado actual del repositorio.
- Nunca sobrescribir, descartar ni modificar cambios ajenos a la tarea actual.
- Nunca asumir que el árbol de trabajo está limpio.

### 3. Permisos de Git

La regla vigente es la de `CLAUDE.md` (sección *Git & Delivery*). Si este documento y `CLAUDE.md` difieren, vale `CLAUDE.md`.

**Permitido sin autorización:** comandos de lectura (`status`, `branch`, `log`, `diff`, `show`, `remote -v`), `fetch` y `pull`, crear o cambiar de rama de trabajo, preparar archivos y crear commits en esa rama.

**Requiere autorización explícita del usuario:**
- Hacer `push`, crear o integrar Pull Requests y desplegar.
- Realizar merges, rebases o cherry-picks.
- Eliminar ramas o modificar la configuración de Git.

Nunca ejecutar operaciones destructivas como `reset --hard`, `clean -fd`, `push --force` ni comandos que descarten cambios sin autorización explícita.

Nunca agregar todos los archivos indiscriminadamente con `git add .`.

### 4. Flujo de desarrollo

Para cada tarea:

1. **Inspeccionar:** Comprender la implementación existente, la arquitectura y el estado del repositorio.
2. **Planificar:** Identificar archivos afectados, pasos de implementación, riesgos y pruebas necesarias. Para cambios complejos (comportamiento, seguridad, esquema o contrato), presentar el plan antes de implementar.
3. **Implementar:** Respetar el alcance de la tarea, seguir las convenciones existentes y evitar refactorizaciones ajenas al objetivo o dependencias innecesarias.
4. **Validar:** Ejecutar los tests relevantes de backend y frontend, los builds y `git diff --check`.
5. **Revisar:** Inspeccionar el diff completo para detectar regresiones, secretos, archivos generados y cambios no relacionados.
6. **Informar:** Resumir los cambios, archivos modificados, resultados de las pruebas, riesgos y estado de Git.

Nunca eliminar ni debilitar tests para conseguir que pasen. Nunca afirmar que una validación fue exitosa sin haberla ejecutado.

### 5. Commits

Seguir la convención Conventional Commits:

- `feat:` nuevas funcionalidades.
- `fix:` corrección de errores.
- `refactor:` reestructuración del código.
- `test:` pruebas.
- `docs:` documentación.
- `chore:` mantenimiento.
- `perf:` mejoras de rendimiento.

Ejemplos:
- `feat: add teacher search filters`
- `fix: handle expired JWT sessions`

Revisar los cambios preparados antes de confirmar un commit; no incluir archivos temporales, secretos ni artefactos generados.

### 6. Integración y releases

- Las ramas de funcionalidades y correcciones se integran en `dev` mediante Pull Requests.
- Utilizar Squash and Merge para las ramas temporales.
- Las versiones de producción siguen el flujo `dev → main` mediante un Pull Request.
- Verificar CI, tests y builds antes de publicar.
- Preferir Merge Commit para integrar `dev → main`.
- Las correcciones críticas de producción se originan en `main` y también deben integrarse en `dev`.

Nunca realizar merges, pushes ni despliegues sin autorización explícita.

### 7. Desarrollo en paralelo

Cuando varios agentes trabajen simultáneamente:
- Utilizar ramas Git y Git Worktrees independientes.
- Nunca compartir un mismo directorio de trabajo entre agentes.
- Evitar modificaciones simultáneas sobre los mismos archivos.
- Coordinar los contratos de API y las dependencias.
- Preferir el desarrollo secuencial cuando el paralelismo agregue complejidad innecesaria.

### 8. Principios fundamentales

1. Preservar todos los cambios existentes del usuario.
2. Nunca trabajar directamente sobre `main`.
3. Nunca realizar operaciones destructivas de Git de forma autónoma.
4. Nunca hacer push, merge ni deploy sin autorización explícita.
5. Nunca ocultar tests fallidos, conflictos o problemas pendientes.
6. Inspeccionar siempre el diff final.
7. El usuario conserva el control sobre el historial de Git y las publicaciones en producción.