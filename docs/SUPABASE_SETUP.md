# Configuración de Supabase

Este documento describe cómo configurar Supabase para el proyecto Oppositrack.

## Requisitos previos

- Una cuenta de Supabase (https://supabase.com)
- Acceso al proyecto de Supabase ya creado

## Configuración de la base de datos

### 1. Ejecutar el esquema SQL

1. Ve a tu proyecto de Supabase: https://frdcxiimlaefxcmnpoli.supabase.co
2. Navega a **SQL Editor** en el panel izquierdo
3. Crea una nueva query
4. Copia y pega el contenido del archivo `docs/supabase-schema.sql`
5. Ejecuta la query (botón "Run" o Ctrl+Enter)

Esto creará:
- La tabla `profiles` para almacenar información adicional de usuarios
- Políticas de seguridad (RLS) para proteger los datos
- Índices para mejorar el rendimiento
- Triggers para actualizar automáticamente el timestamp `updated_at`

### 2. Configurar autenticación

1. Ve a **Authentication** > **Providers** en el panel de Supabase
2. Asegúrate de que el proveedor **Email** esté habilitado
3. Configura las URLs de redirección si es necesario (para producción)

### 3. Verificar las credenciales

Las credenciales ya están configuradas en el código:

```kotlin
// composeApp/src/commonMain/kotlin/com/oppositrack/core/data/SupabaseClient.kt
private const val SUPABASE_URL = "https://frdcxiimlaefxcmnpoli.supabase.co"
private const val SUPABASE_KEY = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9..."
```

**Nota de seguridad**: En producción, estas credenciales deberían almacenarse en variables de entorno o en archivos de configuración no versionados.

## Estructura de la base de datos

### Tabla `profiles`

| Campo | Tipo | Descripción |
|-------|------|-------------|
| `id` | UUID | ID del usuario (referencia a auth.users) |
| `email` | TEXT | Email del usuario |
| `name` | TEXT | Nombre completo del usuario |
| `role` | TEXT | Rol: 'TRAINER' o 'CLIENT' |
| `subscription_type` | TEXT | Tipo de suscripción: 'FREE', 'TRAINER_BASIC', 'TRAINER_PRO' |
| `profile_image_url` | TEXT | URL de la imagen de perfil (opcional) |
| `phone_number` | TEXT | Número de teléfono (opcional) |
| `created_at` | TIMESTAMPTZ | Fecha de creación |
| `updated_at` | TIMESTAMPTZ | Fecha de última actualización |
| `subscription_expires_at` | TIMESTAMPTZ | Fecha de expiración de suscripción (opcional) |

## Flujo de autenticación

### Registro
1. Usuario envía email, password, name, y role
2. Se crea un usuario en Supabase Auth
3. Se crea un perfil en la tabla `profiles` con información adicional
4. Se devuelve el usuario completo al frontend

### Login
1. Usuario envía email y password
2. Se autentica con Supabase Auth
3. Se recupera el perfil de la tabla `profiles`
4. Se devuelve el usuario completo al frontend

### Obtener usuario actual
1. Se verifica la sesión actual en Supabase Auth
2. Se recupera el perfil de la tabla `profiles`
3. Se devuelve el usuario completo

## Políticas de seguridad (RLS)

Las políticas de Row Level Security (RLS) aseguran que:

- Los usuarios solo pueden leer su propio perfil
- Los usuarios solo pueden crear su propio perfil (durante el registro)
- Los usuarios solo pueden actualizar su propio perfil
- Nadie puede eliminar perfiles directamente (se eliminan en cascada al eliminar el usuario de auth)

## Pruebas

Para probar la integración:

1. Compila y ejecuta la aplicación
2. Intenta registrar un nuevo usuario
3. Verifica en Supabase:
   - **Authentication** > **Users**: Debería aparecer el usuario
   - **Table Editor** > **profiles**: Debería aparecer el perfil
4. Intenta hacer login con las credenciales creadas
5. Verifica que puedes ver el perfil del usuario en la app

## Troubleshooting

### Error: "relation 'profiles' does not exist"
- Asegúrate de haber ejecutado el script SQL completo en el SQL Editor

### Error: "new row violates row-level security policy"
- Verifica que las políticas RLS estén creadas correctamente
- Asegúrate de estar autenticado antes de intentar crear/leer perfiles

### Error: "JWT expired"
- El token de sesión ha expirado. Cierra sesión y vuelve a iniciar sesión

### Error al crear perfil durante registro
- Verifica que el usuario se haya creado en auth.users
- Si el usuario existe pero no el perfil, elimina el usuario de auth.users e intenta registrarte nuevamente

## Próximos pasos

Después de configurar la autenticación, considera:

1. Implementar repositorios reales para otras entidades (Trainings, Groups, etc.)
2. Crear las tablas correspondientes en Supabase
3. Configurar Storage de Supabase para imágenes de perfil y adjuntos
4. Implementar notificaciones en tiempo real con Supabase Realtime
5. Configurar backups automáticos en Supabase

## Recursos adicionales

- [Documentación de Supabase Auth](https://supabase.com/docs/guides/auth)
- [Documentación de Supabase RLS](https://supabase.com/docs/guides/auth/row-level-security)
- [supabase-kt Documentation](https://github.com/supabase-community/supabase-kt)
