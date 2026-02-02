# Oppositrack

Aplicación multiplataforma (Android + iOS) para la gestión y seguimiento de entrenamientos para oposiciones con pruebas físicas en España.

## 🎯 Características

- **Modelo Freemium**: Clientes gratuitos pueden auto-gestionar entrenamientos, entrenadores con suscripción pueden gestionar grupos
- **Oposiciones predefinidas**: Catálogo de oposiciones españolas (Policía, Bomberos, Guardia Civil, etc.)
- **Seguimiento de progreso**: Métricas, estadísticas y tendencias de rendimiento
- **Sistema de grupos**: Entrenadores crean grupos e invitan clientes
- **Autenticación**: Login y registro de usuarios

## 🏗️ Arquitectura

### Clean Architecture + MVI

```
📱 Presentation (UI + ViewModel + MVI)
    ↓
💼 Domain (Models + Use Cases + Repository Interfaces)
    ↓
🗄️ Data (Repository Implementations + Data Sources)
    ↓
🔧 Core (Result Wrapper + Base Classes)
```

### Principios Aplicados
- ✅ **SOLID**: Separación clara de responsabilidades
- ✅ **Dependency Inversion**: El dominio no depende de detalles
- ✅ **MVI Pattern**: Estado predecible y unidireccional
- ✅ **Functional Error Handling**: Result<T> en lugar de excepciones
- ✅ **Dependency Injection**: Koin para DI multiplataforma

## 📦 Stack Tecnológico

### Core
- **Kotlin Multiplatform** 2.3.0
- **Compose Multiplatform** 1.10.0
- **Kotlin Coroutines** 1.10.1
- **Kotlinx Serialization** 1.8.0
- **Kotlinx DateTime** 0.6.1

### Arquitectura
- **Koin** 4.1.0 (Dependency Injection)
- **Navigation Compose** 2.9.0-alpha09 (Navegación)

### Networking & HTTP
- **Ktor Client** 3.0.2 (Cliente HTTP multiplataforma)
- **Supabase Kotlin** 3.3.0 (Backend as a Service - Auth, Database, Storage)

### UI & Resources
- **Coil** 3.0.4 (Carga de imágenes)
- **Material3** (Design System)

## 🔧 Configuración de Supabase

El proyecto utiliza Supabase como backend para autenticación y base de datos.

### Pasos de configuración:

1. **Ejecutar el esquema SQL**: Copia el contenido de `docs/supabase-schema.sql` y ejecútalo en el SQL Editor de Supabase
2. **Verificar autenticación**: Asegúrate de que el proveedor de Email esté habilitado en Authentication > Providers
3. **Leer documentación completa**: Ver `docs/SUPABASE_SETUP.md` para instrucciones detalladas

## 🧪 Testing

### Credenciales de Prueba

Después de configurar Supabase, puedes registrar nuevos usuarios directamente en la app.

**Nota**: Las credenciales mock anteriores (client@test.com, trainer@test.com) ya no funcionan con Supabase. Debes registrar nuevos usuarios.

## 📱 Compilar y Ejecutar

### Android
```bash
./gradlew :composeApp:installDebug
```

### iOS
1. Abrir `iosApp/iosApp.xcodeproj` en Xcode
2. Seleccionar simulador o dispositivo
3. Ejecutar (Cmd + R)

## 🚀 Estado del Proyecto

### ✅ Implementado (Fase 1)
- [x] Configuración de dependencias (Koin, Ktor, Navigation, etc.)
- [x] Core architecture (Result wrapper, Base classes)
- [x] Domain models (User, Opposition, Training, TestResult, Group)
- [x] Repository interfaces
- [x] Use cases principales (Login, Register, Trainings, Progress)
- [x] Dependency Injection con Koin
- [x] Navegación con Navigation Compose
- [x] Autenticación (Login/Register) con mock repository
- [x] Pantallas UI (Login, Register, Home)
- [x] **Integración con Supabase (Auth + Database)**
- [x] SupabaseAuthRepository con autenticación real

### 🔜 Próximos Pasos

#### Fase 2 - Backend Real
- [x] Integrar Supabase (Auth, Database, Storage) ✅
- [x] Implementar SupabaseAuthRepository ✅
- [ ] Configurar esquema de base de datos en Supabase (ver docs/SUPABASE_SETUP.md)
- [ ] Implementar repositorios reales para Trainings, Groups, etc.
- [ ] SQLDelight para cache local
- [ ] Sincronización online/offline

#### Fase 3 - Features Completas
- [ ] CRUD de entrenamientos
- [ ] Sistema de comentarios
- [ ] Adjuntos (imágenes, PDFs, videos)
- [ ] Dashboard de progreso con gráficas
- [ ] Gestión de grupos (crear, invitar, administrar)
- [ ] Notificaciones push
- [ ] Perfil de usuario editable

---

**Versión**: 0.1.0
**Estado**: En desarrollo inicial
**Última actualización**: 2026-02-02