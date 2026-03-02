# Scripts SQL — Oppositrack

Este directorio contiene los scripts SQL para configurar la base de datos Supabase.
Los 24 scripts anteriores han sido consolidados en **4 archivos**.

---

## Scripts disponibles

| Archivo | Cuándo ejecutarlo |
|---------|-------------------|
| `01-setup-completo.sql` | **Base de datos nueva** — crea todo desde cero |
| `02-storage.sql` | Tras el setup — configura el bucket de fotos de perfil |
| `03-seed-pruebas.sql` | Opcional — inserta pruebas físicas oficiales de oposiciones |
| `04-diagnostico.sql` | Siempre — consultas de solo lectura para verificar el estado |

---

## Instalación completa (base de datos nueva)

1. Abre el **SQL Editor** de tu proyecto Supabase
2. Ejecuta `01-setup-completo.sql` → crea tablas, RLS, triggers y 10 oposiciones base
3. Ejecuta `02-storage.sql` → configura el bucket de imágenes de perfil
4. *(Opcional)* Ejecuta `03-seed-pruebas.sql` → carga las pruebas físicas oficiales

---

## Qué incluye cada script

### `01-setup-completo.sql`
- Extensiones (`uuid-ossp`, `pgcrypto`)
- **15 tablas** en su estructura final:
  `profiles`, `opposition_types`, `physical_tests`, `trainer_groups`,
  `group_memberships`, `trainer_invitations`, `training_templates`,
  `template_exercises`, `trainings`, `training_exercises`, `test_results`,
  `comments`, `attachments`, `notifications`
- Índices optimizados
- Funciones y triggers:
  - `update_updated_at_column` — mantiene `updated_at` automático
  - `validate_trainer_assignment` — valida la relación cliente-entrenador
  - `update_user_opposition` — RPC segura para cambiar la oposición
  - `handle_new_auth_user` — auto-crea el perfil al registrarse
  - `mark_expired_invitations` — marca invitaciones caducadas
  - `mark_all_notifications_read` — marca todas las notificaciones como leídas
  - `get_template_exercises` — devuelve ejercicios de una plantilla con detalles
- RLS (Row Level Security) en todas las tablas, sin recursión
- 10 oposiciones base (Policía Nacional, Guardia Civil, Bomberos, etc.)

### `02-storage.sql`
- Bucket `profile-images` (público, máx. 5 MB, formatos: jpeg/png/webp)
- Políticas RLS de Storage: lectura pública, escritura solo del propio usuario

### `03-seed-pruebas.sql`
- Oposiciones adicionales (Mossos d'Esquadra, Ertzaintza, Policía Local específicas, etc.)
- Pruebas físicas oficiales con criterios de aprobación por género y tramo de edad

### `04-diagnostico.sql`
- Resumen del estado de la base de datos
- Listado de entrenadores y clientes con sus relaciones
- Verificación de políticas RLS activas
- Diagnóstico de invitaciones
- Script comentado para asignación manual cliente-entrenador

---

## Esquema final de tablas

### `profiles`
| Columna | Tipo | Descripción |
|---------|------|-------------|
| id | UUID PK | = auth.users.id |
| email | TEXT UNIQUE | Email del usuario |
| name | TEXT | Nombre completo |
| role | TEXT | `TRAINER` / `CLIENT` |
| subscription_type | TEXT | `FREE` / `TRAINER_BASIC` / `TRAINER_PRO` |
| opposition_id | UUID FK | Oposición objetivo |
| trainer_id | UUID FK | Entrenador asignado (auto-referencia) |
| gender | TEXT | `MALE` / `FEMALE` |
| age | INTEGER | 14–80 años |
| weight | REAL | kg (CLIENT) |
| height | REAL | cm (CLIENT) |
| location | TEXT | Localidad |
| description | TEXT | Bio (TRAINER) |
| social_links | JSONB | Redes sociales (TRAINER) |
| additional_info | TEXT | Notas libres del cliente |
| profile_image_url | TEXT | URL foto de perfil |
| phone_number | TEXT | Teléfono |

### `trainings` — tipos (`training_type`)
| Valor | Descripción | Requisitos |
|-------|-------------|------------|
| `FREE` | Entrenamiento libre del cliente | — |
| `TEST_SIMULATION` | Simulación de prueba oficial | `physical_test_id` requerido |
| `TRAINER_ASSIGNED` | Asignado por entrenador desde plantilla | `trainer_id` requerido |
| `NOTE` | Nota de calendario con color | — |

---

## Cómo ejecutar en Supabase

**Dashboard (recomendado)**
1. Ve a tu proyecto → **SQL Editor**
2. Pega el contenido del archivo
3. Haz clic en **Run**

**CLI (psql)**
```bash
psql "postgresql://postgres:[password]@[host]:5432/postgres" \
  -f docs/sql/01-setup-completo.sql
```

---

## Instrucciones adicionales (manual en Supabase Dashboard)

Después de ejecutar los scripts, activa la verificación de email:
- **Authentication → Providers → Email → "Confirm email"**: activar

Esto es necesario para que el trigger `handle_new_auth_user` funcione correctamente.
