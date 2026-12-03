# Agentes y skills de IA

Oppositrack usa OpenCode con un agente orquestador y dos subagentes especializados. La configuración vive en el repositorio para que el flujo sea reproducible.

## Agentes

| Agente | Modo | Modelo | Responsabilidad |
|---|---|---|---|
| `orchestrator` | primary | `opencode-go/deepseek-v4.1-flash#max` | Coordina, resuelve cambios pequeños y delega tareas largas. |
| `backend` | subagent | `opencode-go/deepseek-v4.1-flash#high` | Dominio, datos, Supabase, Gradle, tests, compilación KMP. |
| `ux` | subagent | `opencode-go/deepseek-v4.1-flash#high` | Pantallas Compose, Material 3, accesibilidad, adaptabilidad, copy. |

Archivos:

```
.opencode/
├── opencode.json              # default_agent = orchestrator
└── agents/
    ├── orchestrator.md
    ├── backend.md
    └── ux.md
```

El orquestador puede lanzar `backend` y `ux`, y ningún otro subagente. Los subagentes no pueden lanzar más subagentes.

`.opencode/opencode.json` fija `default_agent: orchestrator`, así que las sesiones nuevas de este proyecto arrancan con el orquestador. En una sesión ya abierta, cámbialo con el selector de agente o con `/agent`.

### Cuándo usa cada uno

- **Orchestrator**: cambios de 1-2 archivos, sin cambios de arquitectura, contratos o dependencias. Verifica siempre el diff y el build.
- **Backend**: `domain/`, `data/`, `core/`, `di/`, SQL, Supabase, Gradle, dependencias, tests de lógica, CI.
- **UX**: `presentation/`, tema, componentes, navegación, accesibilidad, adaptabilidad, copy y auditorías de usabilidad.

### Flujo de una tarea

> El estado de producto, la fase actual y el siguiente paso viven en
> [ROADMAP.md](ROADMAP.md). Antes de retomar, lee su sección 0 y la bitácora.

1. El orquestador lee el contexto mínimo.
2. Si la tarea es larga, la divide por contrato y la delega con criterios de aceptación y comandos de verificación.
3. El subagente implementa y reporta archivos, decisiones, PASS/FAIL y riesgos.
4. El orquestador revisa el diff real y ejecuta el build/tests.
5. Si hace falta, pide una segunda ronda al mismo subagente.

## Skills

Las skills son instrucciones bajo demanda: no ocupan contexto hasta que el agente las carga. Están instaladas en `.agents/skills/` y registradas en `skills-lock.json` (66 entradas gestionadas por el CLI; `kotlin-multiplatform` se copió manualmente desde otro proyecto). En total hay 67 skills.

### Fuentes principales

| Fuente | Aportación |
|---|---|
| `android/skills` (Google) | Skills oficiales de Android: AGP 9, Compose, testing, perfiles, R8, edge-to-edge. |
| `kotlin/kotlin-agent-skills` (JetBrains) | Migración oficial de KMP a AGP 9 (`kotlin-tooling-agp9-migration`). |
| `chrisbanes/skills` | Kotlin, coroutines, estado y rendimiento de Compose. |
| `Kushpawan/kmp-mobile-skills` | KMP completo: capas de datos, Koin, navegación, pantallas, build, tests, seguridad. |
| `affaan-m/ecc` | Clean Architecture, patrones Kotlin, testing, Supabase/Postgres. |
| `wshobson/agents` | Material Design 3 y accesibilidad. |
| `ceorkm/mobile-app-ui-design` | Diseño de producto móvil y flujos UX. |
| `wondelai/skills` | Heurísticas de usabilidad (Nielsen, Krug). |
| `alinaqi/maggy`, `thebushidocollective/han` | Referencias generales de Kotlin Android y Jetpack Compose. |
| `vitorpamplona/amethyst` | Decisiones de abstracción KMP y `expect/actual` (copiada manualmente). |

### Skills más útiles por área

**Backend**

- `kmp-data-layer`, `kmp-api-endpoint`, `kmp-koin-di`, `kmp-expect-actual`
- `kmp-gradle-version-catalog`, `kmp-build-check`, `kmp-build-failure-triage`
- `kmp-testing-patterns`, `kmp-code-review`, `kmp-module-health`
- `kotlin-patterns`, `kotlin-coroutines-flows`, `kotlin-testing`
- `supabase-postgres-best-practices`, `agp-9-upgrade`, `kotlin-tooling-agp9-migration`, `testing-setup`

**UX/UI**

- `mobile-app-ui-design`, `mobile-android-design`, `ux-heuristics`, `accessibility-compliance`
- `compose-multiplatform-screen`, `compose-design-system-component`, `compose-multiplatform-navigation`
- `compose-state-and-effects`, `compose-component-design`, `compose-animations`, `compose-performance`
- `adaptive`, `edge-to-edge`, `mobile-accessibility-test-ids`

## Gestión de skills

```bash
# Ver skills instaladas
npx skills list

# Buscar una skill
npx skills find "kotlin multiplatform"

# Actualizar las skills del proyecto
npx skills update -p

# Restaurar desde el lockfile en otra máquina
npx skills install
```

Las skills se ejecutan con los permisos del agente. Antes de instalar una skill nueva, revisa su `SKILL.md` y su procedencia; el CLI muestra un análisis de riesgo, pero no sustituye una revisión.

## Añadir un agente o una skill

- Agente: crea `.opencode/agents/<id>.md` con frontmatter V2 (`description`, `mode`, `model`, `permissions`) y el prompt en el cuerpo.
- Skill: instala con `npx skills add <repo> -s <skill> -a opencode --copy` y comprueba que aparece en `.agents/skills/`.
- Tras cambiar configuración de OpenCode, no hace falta reiniciar: se recarga en caliente. Usa `/reload` si el cliente no lo detecta.
