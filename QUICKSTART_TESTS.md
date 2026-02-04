# 🚀 Quick Start - Validación de Backend

## Pasos Rápidos (5 minutos)

### 1️⃣ Ejecutar Script SQL

1. Abre [Supabase Dashboard](https://app.supabase.com)
2. Ve a **SQL Editor**
3. Copia y pega el contenido de `docs/test-data-setup.sql`
4. Click **Run**
5. Verifica que aparecen 8 filas en el resultado

### 2️⃣ Verificar Datos Creados

En SQL Editor, ejecuta:
```sql
SELECT * FROM profiles WHERE email LIKE 'test%';
```

Deberías ver 3 usuarios:
- test-client@oppositrack.com
- test-trainer@oppositrack.com
- test-client2@oppositrack.com

### 3️⃣ Ejecutar Tests

```bash
# Todos los tests
./gradlew test

# Solo TestResultRepository (recomendado empezar aquí)
./gradlew test --tests "TestResultRepositoryTest"
```

### 4️⃣ Ver Resultados

Si todo está OK, verás:
```
✅ Found 3 test results for client
✅ Progress: 3 tests, avg=235.166..., trend=IMPROVING

BUILD SUCCESSFUL
```

---

## Tests Listos para Ejecutar ✅

| Test | Archivo | Estado |
|------|---------|--------|
| ✅ getTestResultsForClient | TestResultRepositoryTest.kt | **DESCOMENTADO** |
| ✅ getClientProgressForTest | TestResultRepositoryTest.kt | **DESCOMENTADO** |
| ⏳ Otros tests | *Test.kt | Comentados (opcionales) |

---

## Si algo falla

### "Connection refused"
→ Verifica `SupabaseClient.kt` tiene URL y key correctas

### "404 Not Found"
→ Re-ejecuta el script SQL

### "Build failed"
→ Ejecuta: `./gradlew clean build`

---

## Documentación Completa

Para guía detallada: `docs/VALIDACION_BACKEND.md`

---

**¡Listo!** Con estos tests validados, sabes que tu backend funciona correctamente. 🎉
