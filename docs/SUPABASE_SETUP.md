# 🔧 Configuración de Supabase - Oppositrack

Este documento describe el proceso completo para configurar Supabase en el proyecto Oppositrack.

---

## 📋 Requisitos Previos

- ✅ Cuenta de Supabase (https://supabase.com)
- ✅ Proyecto de Supabase ya creado: `frdcxiimlaefxcmnpoli.supabase.co`
- ✅ Credenciales configuradas en el código

---

## 🗄️ Configuración de la Base de Datos

### Paso 1: Ejecutar el Esquema Completo

El esquema incluye **11 tablas** con todas las políticas de seguridad (RLS), triggers y funciones necesarias.

#### 1.1. Acceder al SQL Editor de Supabase

1. Ve a tu proyecto: https://frdcxiimlaefxcmnpoli.supabase.co
2. En el panel izquierdo, navega a **SQL Editor**
3. Haz clic en **+ New query**

#### 1.2. Ejecutar el script del esquema

1. Abre el archivo: `/docs/supabase-complete-schema.sql`
2. Copia **TODO** el contenido del archivo
3. Pégalo en el SQL Editor de Supabase
4. Haz clic en **Run** (o presiona `Ctrl/Cmd + Enter`)
5. ⏳ Espera a que termine la ejecución (puede tardar 30-60 segundos)

✅ **Resultado esperado**: Deberías ver el mensaje "Success. No rows returned"

#### 1.3. Verificar las tablas creadas

1. Ve a **Table Editor** en el panel izquierdo
2. Deberías ver estas 11 tablas:
   - ✅ `profiles`
   - ✅ `opposition_types`
   - ✅ `physical_tests`
   - ✅ `trainer_groups`
   - ✅ `group_memberships`
   - ✅ `trainings`
   - ✅ `training_exercises`
   - ✅ `test_results`
   - ✅ `comments`
   - ✅ `attachments`
   - ✅ `notifications`

---

### Paso 2: Insertar Datos Iniciales

Este script inserta las **10 oposiciones españolas** predefinidas y sus **~40 pruebas físicas**.

#### 2.1. Ejecutar el script de datos iniciales

1. En el SQL Editor, crea una **nueva query**
2. Abre el archivo: `/docs/supabase-initial-data.sql`
3. Copia **TODO** el contenido
4. Pégalo en el SQL Editor
5. Haz clic en **Run**
6. ⏳ Espera a que termine

✅ **Resultado esperado**: Al final verás un mensaje similar a:

```
=================================================
DATOS INICIALES INSERTADOS CORRECTAMENTE
=================================================
Oposiciones insertadas: 10
Pruebas físicas insertadas: 40
=================================================
```

#### 2.2. Verificar los datos insertados

1. Ve a **Table Editor** > `opposition_types`
2. Deberías ver 10 oposiciones:
   - Policía Nacional - Escala Básica
   - Guardia Civil - Escala de Cabos y Guardias
   - Bomberos - Comunidad de Madrid
   - Bomberos - Ayuntamiento de Barcelona
   - Mossos d'Esquadra - Escala Básica
   - Ertzaintza - Escala Básica
   - Fuerzas Armadas - Tropa y Marinería
   - UME - Unidad Militar de Emergencias
   - Policía Local - Ayuntamiento de Madrid
   - Instituciones Penitenciarias - Ayudante

3. Ve a **Table Editor** > `physical_tests`
4. Deberías ver ~40 pruebas físicas con sus criterios de aprobación

---

### Paso 3: Configurar Autenticación

#### 3.1. Habilitar Email Provider

1. Ve a **Authentication** > **Providers**
2. Asegúrate de que el proveedor **Email** esté habilitado
3. Configuración recomendada:
   - ✅ Enable email confirmations: **Desactivado** (para desarrollo)
   - ✅ Secure email change: **Activado**
   - ✅ Enable phone confirmations: **Desactivado**

#### 3.2. Configurar URLs de redirección (Opcional - Producción)

En **Authentication** > **URL Configuration**:
- **Site URL**: Tu dominio principal
- **Redirect URLs**: URLs permitidas después de autenticación

---

### Paso 4: Configurar Storage (Opcional - Para adjuntos)

Para habilitar la carga de imágenes, videos y PDFs:

#### 4.1. Crear bucket público

1. Ve a **Storage** en el panel izquierdo
2. Haz clic en **Create bucket**
3. Nombre: `attachments`
4. **Public bucket**: ✅ Activado
5. Haz clic en **Create bucket**

#### 4.2. Configurar políticas de Storage

Ejecuta en el SQL Editor:

```sql
-- Permitir a usuarios autenticados subir archivos
INSERT INTO storage.policies (name, bucket_id, definition)
VALUES (
  'Users can upload attachments',
  'attachments',
  '(bucket_id = ''attachments''::text) AND (auth.role() = ''authenticated''::text)'
);

-- Permitir lectura pública
INSERT INTO storage.policies (name, bucket_id, definition)
VALUES (
  'Public can read attachments',
  'attachments',
  '(bucket_id = ''attachments''::text)'
);
```

---

## 🏗️ Estructura de la Base de Datos

### Tablas Principales

| Tabla | Descripción | RLS |
|-------|-------------|-----|
| `profiles` | Información extendida de usuarios | ✅ |
| `opposition_types` | Tipos de oposiciones españolas (10 predefinidas) | ✅ Read-only |
| `physical_tests` | Pruebas físicas de cada oposición (~40 predefinidas) | ✅ Read-only |
| `trainer_groups` | Grupos creados por entrenadores | ✅ |
| `group_memberships` | Relación cliente-grupo-oposición | ✅ |
| `trainings` | Entrenamientos programados o completados | ✅ |
| `training_exercises` | Ejercicios dentro de cada entrenamiento | ✅ |
| `test_results` | Resultados de pruebas físicas de clientes | ✅ |
| `comments` | Comentarios en entrenamientos | ✅ |
| `attachments` | Archivos adjuntos (imágenes, videos, PDFs) | ✅ |
| `notifications` | Sistema de notificaciones | ✅ |

### Políticas de Seguridad (RLS)

Todas las tablas tienen **Row Level Security (RLS)** habilitado:

#### Perfiles (`profiles`)
- ✅ Los usuarios pueden leer/actualizar su propio perfil
- ✅ Los usuarios pueden crear su perfil durante el registro
- ❌ No se pueden eliminar perfiles (se borran en cascada con auth.users)

#### Oposiciones y Pruebas (`opposition_types`, `physical_tests`)
- ✅ Todos los usuarios autenticados pueden leerlas (datos públicos)
- ❌ No se pueden modificar (datos predefinidos)

#### Grupos (`trainer_groups`, `group_memberships`)
- ✅ Entrenadores pueden crear, leer, actualizar y eliminar sus grupos
- ✅ Clientes pueden leer grupos a los que pertenecen
- ✅ Clientes pueden unirse/salir de grupos
- ✅ Entrenadores pueden gestionar membresías de sus grupos

#### Entrenamientos (`trainings`, `training_exercises`)
- ✅ Entrenadores pueden crear entrenamientos para sus clientes
- ✅ Clientes pueden crear sus propios entrenamientos (auto-gestión)
- ✅ Usuarios solo ven entrenamientos en los que están involucrados
- ✅ Entrenadores y clientes pueden actualizar entrenamientos correspondientes

#### Resultados (`test_results`)
- ✅ Clientes pueden registrar sus propios resultados
- ✅ Entrenadores pueden ver resultados de sus clientes
- ✅ Clientes pueden actualizar/eliminar sus propios resultados

#### Comentarios y Adjuntos (`comments`, `attachments`)
- ✅ Usuarios pueden comentar/adjuntar en entrenamientos que les corresponden
- ✅ Solo se ven comentarios/adjuntos de entrenamientos accesibles
- ✅ Autores pueden actualizar/eliminar sus propios comentarios/adjuntos

#### Notificaciones (`notifications`)
- ✅ Los usuarios solo ven sus propias notificaciones
- ✅ Los usuarios pueden marcar como leídas sus notificaciones
- ✅ Los usuarios pueden eliminar sus notificaciones

---

## 🔐 Credenciales del Proyecto

Las credenciales ya están configuradas en:
```kotlin
// composeApp/src/commonMain/kotlin/com/oppositrack/core/data/SupabaseClient.kt
private const val SUPABASE_URL = "https://frdcxiimlaefxcmnpoli.supabase.co"
private const val SUPABASE_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
```

⚠️ **Nota de seguridad**: En producción, estas credenciales deberían almacenarse en:
- Variables de entorno
- Archivos de configuración no versionados (`.env`, `secrets.properties`)
- Servicios de gestión de secretos (AWS Secrets Manager, Google Secret Manager)

---

## ✅ Verificación de la Configuración

### Test 1: Registro de Usuario

1. Compila y ejecuta la aplicación
2. Registra un nuevo usuario
3. Ve a Supabase > **Authentication** > **Users**
   - ✅ Debería aparecer el usuario
4. Ve a **Table Editor** > **profiles**
   - ✅ Debería aparecer el perfil con role y subscription_type

### Test 2: Login

1. Intenta hacer login con las credenciales creadas
2. ✅ Deberías ver la pantalla Home con el nombre del usuario

### Test 3: Oposiciones

1. En el futuro, cuando se implemente la UI:
2. Ve a **Table Editor** > **opposition_types**
   - ✅ Deberías ver 10 oposiciones
3. Haz clic en una oposición y ve a **physical_tests**
   - ✅ Deberías ver las pruebas asociadas

---

## 🐛 Troubleshooting

### Error: "relation 'XXX' does not exist"
**Causa**: La tabla no se creó correctamente

**Solución**:
1. Verifica que ejecutaste `supabase-complete-schema.sql` completo
2. Revisa el output del SQL Editor por errores
3. Si hay errores, corrige y vuelve a ejecutar

---

### Error: "new row violates row-level security policy"
**Causa**: Las políticas RLS no permiten la operación

**Solución**:
1. Verifica que estás autenticado (hay una sesión activa)
2. Revisa que las políticas RLS se crearon correctamente:
   ```sql
   SELECT * FROM pg_policies WHERE schemaname = 'public';
   ```
3. Verifica que el `auth.uid()` coincide con el user_id de la operación

---

### Error: "JWT expired" o "Invalid JWT"
**Causa**: El token de sesión ha expirado

**Solución**:
1. Cierra sesión en la app
2. Vuelve a iniciar sesión
3. El token se refrescará automáticamente

---

### Error al crear perfil durante registro
**Causa**: El usuario se creó en auth.users pero falló la creación del perfil

**Solución**:
1. Ve a **Authentication** > **Users**
2. Elimina el usuario problemático
3. Intenta registrarte nuevamente
4. Si persiste, revisa los logs de Supabase

---

### Datos iniciales no aparecen
**Causa**: No se ejecutó `supabase-initial-data.sql` correctamente

**Solución**:
1. Ejecuta este query para verificar:
   ```sql
   SELECT COUNT(*) FROM opposition_types;
   SELECT COUNT(*) FROM physical_tests;
   ```
2. Si el count es 0, ejecuta `supabase-initial-data.sql` nuevamente
3. El script usa `ON CONFLICT DO NOTHING`, así que es seguro re-ejecutarlo

---

## 🚀 Próximos Pasos

Después de completar la configuración:

### Fase 1: Backend (Completado)
- [x] Crear todas las tablas
- [x] Configurar RLS
- [x] Insertar datos iniciales

### Fase 2: Implementación de Repositorios
- [ ] Implementar `OppositionRepository` (lectura de oposiciones y pruebas)
- [ ] Implementar `TrainingRepository` (CRUD de entrenamientos)
- [ ] Implementar `GroupRepository` (gestión de grupos)
- [ ] Implementar `TestResultRepository` (registro y progreso)
- [ ] Implementar `UserRepository` (perfil y suscripciones)

### Fase 3: Features Adicionales
- [ ] Configurar Storage para imágenes de perfil
- [ ] Configurar Storage para adjuntos en entrenamientos
- [ ] Implementar Realtime para comentarios en tiempo real
- [ ] Configurar email templates personalizados
- [ ] Configurar backups automáticos

---

## 📚 Recursos Adicionales

### Documentación Oficial
- [Supabase Auth](https://supabase.com/docs/guides/auth)
- [Supabase Database](https://supabase.com/docs/guides/database)
- [Row Level Security (RLS)](https://supabase.com/docs/guides/auth/row-level-security)
- [Supabase Storage](https://supabase.com/docs/guides/storage)
- [Supabase Realtime](https://supabase.com/docs/guides/realtime)

### Supabase Kotlin Client
- [GitHub Repository](https://github.com/supabase-community/supabase-kt)
- [Documentación](https://supabase.com/docs/reference/kotlin/introduction)

### SQL y PostgreSQL
- [PostgreSQL Documentation](https://www.postgresql.org/docs/)
- [Row Level Security en PostgreSQL](https://www.postgresql.org/docs/current/ddl-rowsecurity.html)

---

## 📞 Soporte

Si encuentras problemas:

1. **Revisa los logs de Supabase**:
   - Ve a **Logs** en el panel de Supabase
   - Filtra por tipo de error

2. **Consulta la documentación**:
   - Revisa los enlaces de recursos adicionales

3. **Comunidad de Supabase**:
   - [Discord de Supabase](https://discord.supabase.com)
   - [GitHub Discussions](https://github.com/supabase/supabase/discussions)

---

**¡La configuración de Supabase está completa! 🎉**

Ahora puedes continuar con la implementación de los repositorios y la UI.
