# Estado de ejecución autónoma

Documento de handoff para continuar el trabajo sin depender del historial de la
conversación. Se actualiza al cerrar cada fase.

## Reglas de esta ejecución

- Terminar Fase 1, luego Fase 2 y después Fase 3, en orden, sin preguntar para
  avanzar.
- Al cerrar cada fase: tests + build Android + build iOS + smoke test en el AVD
  `divvyup`. Apagar el emulador al terminar la fase.
- El emulador debe quedar apagado al finalizar todo.
- No leer ni modificar `local.properties` ni secretos.
- Las migraciones se crean como archivo y se aplican desde el SQL Editor de
  Supabase porque el MCP está en `read_only`. Son idempotentes.
- Si una feature depende de un servicio externo sin credenciales (pagos, Health,
  widgets nativos), se implementa hasta donde permita el repo y se documenta el
  bloqueo sin detener el resto.

## Fase 1 · Foco y pulido

### Implementado
- F-01 fecha de examen y cuenta atrás.
- F-02 objetivo personal por prueba.
- F-08 modo sesión: cronómetro, checks por ejercicio y descanso.
- F-09 RPE y notas de sesión.
- F-14 duplicar un entrenamiento.
- V-01 espaciado, V-02 skeletons, V-03 iconografía, V-04 cifras tabulares.
- V-05 navigation rail en tablet (>= 600 dp) y ancho de lectura máximo.
- V-10/V-11 rediseño de Estadísticas.
- V-12 marca protagonista en Registrar resultado (mejor/anterior/objetivo,
  delta, récord y háptico).

### Pendiente conocido
- V-05 dos paneles maestros-detalle (calendario + detalle, clientes + detalle).
  Requiere un rediseño de navegación; no se hace en esta pasada.

### Verificación Fase 1
- 239 tests, 0 fallos; Android e iOS compilando.
- Smoke test en AVD `divvyup`: app abierta como entrenador, calendario con 11
  entrenamientos y rail visible en tamaño tablet (1600x2560, 240 dpi).
  El emulador se apagó tras la prueba.

## Fase 2 · Diferenciación

Objetivo: capacidades que no se cubren con una hoja de cálculo.

- **F-03 Simulacro completo**: implementado como grupo de entrenamientos
  `TEST_SIMULATION` unidos por `simulation_group_id`, con creación y resumen.
- **F-04 Resumen global**: parcial; cuenta aptos/suspendidos/pendientes. La
  nota/baremo queda pendiente de datos oficiales.
- **F-15 Panel de alertas del entrenador**: implementado (inactivo, racha
  rota, dos suspensos y estancamiento) en la lista de clientes.
- **F-16 Chat entrenador-cliente**: implementado 1:1 con tabla `messages`, RLS,
  pantalla de chat y accesos desde ficha de cliente y “Mi Entrenador”.
- **F-24 Tarjeta compartible**: implementada como texto con share nativo;
  imagen renderizada pendiente.
- **F-27 Export CSV**: implementado en historiales de resultados y
  entrenamientos (CSV con `;` para Excel España, compartido como texto).

### Verificación Fase 2
- 331 tests, 0 fallos; Android e iOS compilando.
- Migraciones `messages` y `trainings.simulation_group_id` aplicadas y
  verificadas en remoto.
- Smoke test en AVD `divvyup`: app abierta como entrenador, lista de clientes,
  ficha de cliente y pantalla de chat (estado vacío) sin crash. El emulador se
  apagó después.

## Fase 3 · Escala

- **F-05 Calendario de convocatorias**: implementado con datos/RLS/UI;
  cliente lee y usa la fecha, entrenador crea/borra. Sin seed ni recordatorios.
- **F-22 Onboarding**: implementado (3 páginas tras el registro, sin flag local).
  El plan inicial automático no se implementa.
- **F-23 Logros**: implementado (6 logros evaluados localmente, pantalla y
  entrada desde Perfil solo para clientes). Retos semanales pendientes.
- **F-11 Offline**: bloqueado por alcance. Requiere SQLDelight/Room, repositorios
  locales y resolución de conflictos; no es un cambio de una sesión.
- **F-12 Widget / F-13 Health / F-21 Pagos**: bloqueados por integración externa
  (Glance/WidgetKit, Health Connect/HealthKit, RevenueCat/Stripe y claves).

### Verificación Fase 3
- 399 tests, 0 fallos; Android e iOS compilando.
- Migración `opposition_calls` aplicada y verificada en remoto.
- Smoke test en AVD `divvyup`: Perfil → Convocatorias (entrenador), selector de
  oposición, estado vacío y formulario de alta abierto/cancelado sin escritura.
  El emulador se apagó después.

### Cierre
- Fase 1, Fase 2 y Fase 3 cerradas en lo que permite el repositorio.
- Bloqueos explícitos: F-04 baremo (datos oficiales), F-11 offline, F-12 widget,
  F-13 Health y F-21 pagos (APIs/credenciales externas).

## Verificación

```bash
./gradlew :composeApp:testAndroidHostTest
./gradlew :androidApp:assembleDebug
./gradlew :composeApp:compileKotlinIosSimulatorArm64
```

Emulador:

```bash
export ANDROID_HOME=$HOME/.local/opt/android-sdk
export ANDROID_AVD_HOME=$HOME/.config/android-avd
$ANDROID_HOME/emulator/emulator -avd divvyup -no-window -no-audio -no-boot-anim -gpu swiftshader_indirect
# instalar APK, lanzar, captura y logcat
$ANDROID_HOME/platform-tools/adb emu kill
```
