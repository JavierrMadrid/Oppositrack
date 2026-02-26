# 🎓 Módulo de Entrenador — Oppositrack

**Actualizado**: 2026-02-25
**Estado**: ✅ COMPLETO — Todas las funcionalidades implementadas y en producción

---

## Funcionalidades Implementadas

### ✅ Gestión del Calendario
- Vista semanal con entrenamientos propios + de clientes
- Soporte para todos los tipos: `FREE`, `TRAINER_ASSIGNED`, `TEST_SIMULATION`, `NOTE`
- Clientes que se auto-asignan entrenamientos aparecen en el calendario del entrenador
- Navegación al calendario mensual (`TrainerMonthlyCalendar`)
- Acciones al pulsar un día: crear entrenamiento, asignar a cliente, crear simulación, nota

### ✅ Gestión de Clientes
- Lista completa de clientes con búsqueda y filtros por grupo
- Detalle de cliente con 3 tabs:
  - **Info**: datos personales, grupos, oposición, próximos y últimos entrenamientos
  - **Pagos**: placeholder para futura integración
  - **Estadísticas**: gráficas y progreso reutilizando `StatsContent`
- Historial completo de entrenamientos por cliente (paginado, buscable)
- Historial de resultados de pruebas físicas por cliente

### ✅ Creación de Entrenamientos
- **Entrenamiento libre** (`FREE`/`TRAINER_ASSIGNED`): con ejercicios desde plantilla o manual
- **Simulación de prueba** para cliente individual: carga oposición del cliente
- **Simulación de prueba para grupo**: muestra aviso inline si el grupo no tiene oposición configurada; botón desactivado hasta que se configure
- **Notas** (`NOTE`): con color, texto libre, guardadas con `trainer_id` para aparecer en el calendario del entrenador

### ✅ Plantillas
- Lista de plantillas reutilizables
- Aplicar plantilla al crear un entrenamiento
- Crear/editar plantillas propias

### ✅ Estadísticas
- Acceso a las estadísticas de cualquier cliente desde `ClientDetail → Tab Estadísticas`
- Navega al historial de resultados del cliente

---

## Arquitectura

### ViewModels del Módulo

```
TrainerCalendarViewModel
├── Carga: getTrainingsForTrainer(trainerId)
├── Carga: getTrainingsForClients(clientIds)   ← entrenamientos auto-asignados de clientes
├── Merge: (trainerTrainings + clientTrainings).distinctBy { it.id }
└── Reactivo: observeTrainingsForTrainer()

TrainerMonthlyCalendarViewModel
├── Carga (paralelo):
│   ├── getTrainingsForTrainer(trainerId)
│   └── getTrainingsForClients(clientIds)
└── Caché 5 min

ClientDetailViewModel
├── Carga: cliente, grupos, entrenamientos
├── recentAssignedTrainings: últimos entrenamientos (ordenados desc)
└── upcomingTrainings: entrenamientos futuros (ordenados asc)

CreateGroupTestSimulationViewModel
├── Carga grupo y verifica oppositionTypeId
├── Si null → oppositionMissing = true (no error screen)
└── Si ok → carga physicalTests del opposition
```

### Consideración de Notas del Entrenador

Las notas creadas por un entrenador se guardan con:
```kotlin
clientId = trainer.userId   // para queries por client_id
trainerId = trainer.userId  // para aparecer en getTrainingsForTrainer()
trainingType = NOTE
color = "#FF9800"            // hex seleccionado
```

Esto garantiza que aparezcan en:
- `getTrainingsForTrainer(trainerId)` → calendario semanal y mensual del entrenador
- NO aparecen en listas de clientes (no son entrenamientos de clientes)

---

## Flujos de Usuario

### Crear simulación de prueba para un grupo

```
Pulsar día en calendario
  → Seleccionar "Crear simulación para grupo"
  → CreateGroupTestSimulationScreen
    → [Si grupo sin oposición]: banner de aviso + botón desactivado
    → [Si grupo con oposición]: dropdown de pruebas → crear → volver al calendario
```

### Ver progreso de un cliente

```
Clients → ClientDetail
  → Tab "Estadísticas"
    → StatsContent (con clientId del cliente)
    → Botón "Ver historial completo" → ResultHistoryScreen(clientId)
```

### Crear nota en el calendario

```
Pulsar día en calendario → "Nueva nota"
  → CreateNoteScreen
    → Texto + color
    → Guardar (overlay de carga)
    → Nota aparece en calendario del entrenador ese día
```

---

## Migraciones Relacionadas

- `migration-2026-02-25-add-note-type-and-color.sql` — soporte para tipo NOTE y campo color
- `migration-2026-02-25-fix-trainer-view-client-own-trainings.sql` — RLS para que entrenador vea entrenamientos que el cliente se auto-asigna

---

**Mantenido por**: Claude Code Agent
**Última revisión**: 2026-02-25
