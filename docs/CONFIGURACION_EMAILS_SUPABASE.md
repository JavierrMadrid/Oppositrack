# 📧 Configuración de Emails de Verificación en Supabase

**Objetivo**: Configurar el envío de emails de confirmación para nuevos usuarios

---

## 🎯 ¿Cuándo Necesitas Esto?

- ✅ **Producción**: Para verificar que los usuarios usen emails reales
- ✅ **Seguridad**: Prevenir creación masiva de cuentas falsas
- ✅ **Compliance**: Cumplir con regulaciones de protección de datos
- ❌ **Desarrollo**: No es necesario, ralentiza el testing

---

## ⚙️ Configuración en Supabase Dashboard

### Paso 1: Habilitar Confirmación de Email

1. Ve a tu proyecto: https://frdcxiimlaefxcmnpoli.supabase.co
2. En el panel izquierdo, navega a: **Authentication** > **Providers**
3. Haz clic en **Email** para expandir las opciones
4. Activa: **Enable email confirmations** ✅

**Efecto**:
- Los nuevos usuarios NO podrán iniciar sesión hasta confirmar su email
- Se enviará un email automático con un enlace de confirmación
- El estado del usuario será `unconfirmed` hasta que haga clic

---

### Paso 2: Configurar SMTP (Servidor de Email)

Por defecto, Supabase usa su propio servidor SMTP, pero tiene límites:
- 🔴 **Desarrollo**: 3 emails por hora (muy limitado)
- 🟡 **Free tier**: 30 emails por hora

Para producción, debes configurar tu propio servidor SMTP.

#### Opción A: Usar Gmail (Desarrollo/Testing)

1. En **Authentication** > **Email Provider**
2. Scroll hasta **SMTP Settings**
3. Activa **Enable Custom SMTP** ✅
4. Configura:
   ```
   Host: smtp.gmail.com
   Port: 587
   Username: tu-email@gmail.com
   Password: [Contraseña de aplicación de Gmail]
   Sender email: tu-email@gmail.com
   Sender name: Oppositrack
   ```

**⚠️ Nota**: Necesitas crear una "Contraseña de aplicación" en Gmail:
1. Ve a https://myaccount.google.com/security
2. Habilita verificación en 2 pasos
3. Genera una contraseña de aplicación para "Mail"

#### Opción B: Usar SendGrid (Recomendado para Producción)

SendGrid ofrece **100 emails gratis por día** permanentemente.

1. Crea cuenta en: https://sendgrid.com
2. Verifica tu identidad
3. Crea una API Key
4. En Supabase, configura:
   ```
   Host: smtp.sendgrid.net
   Port: 587
   Username: apikey
   Password: [Tu SendGrid API Key]
   Sender email: noreply@tudominio.com
   Sender name: Oppositrack
   ```

#### Opción C: Usar Resend (Moderno y Fácil)

Resend ofrece **100 emails gratis por día** + mejor deliverability.

1. Crea cuenta en: https://resend.com
2. Verifica tu dominio (o usa `onboarding@resend.dev` para testing)
3. Crea una API Key
4. En Supabase, configura:
   ```
   Host: smtp.resend.com
   Port: 587
   Username: resend
   Password: [Tu Resend API Key]
   Sender email: noreply@tudominio.com
   Sender name: Oppositrack
   ```

---

### Paso 3: Personalizar Plantilla de Email

1. En **Authentication** > **Email Templates**
2. Selecciona **Confirm signup**
3. Personaliza el contenido:

```html
<!DOCTYPE html>
<html>
<head>
    <meta charset="UTF-8">
    <title>Confirma tu cuenta - Oppositrack</title>
</head>
<body style="font-family: Arial, sans-serif; line-height: 1.6; color: #333; max-width: 600px; margin: 0 auto; padding: 20px;">
    
    <div style="background: linear-gradient(135deg, #667eea 0%, #764ba2 100%); padding: 30px; text-align: center; border-radius: 10px 10px 0 0;">
        <h1 style="color: white; margin: 0; font-size: 28px;">¡Bienvenido a Oppositrack!</h1>
    </div>
    
    <div style="background: #f9f9f9; padding: 30px; border-radius: 0 0 10px 10px;">
        <h2 style="color: #667eea; margin-top: 0;">Confirma tu dirección de email</h2>
        
        <p>Hola,</p>
        
        <p>Gracias por registrarte en <strong>Oppositrack</strong>, tu plataforma para preparar oposiciones.</p>
        
        <p>Para activar tu cuenta, por favor haz clic en el botón de abajo:</p>
        
        <div style="text-align: center; margin: 30px 0;">
            <a href="{{ .ConfirmationURL }}" 
               style="background: linear-gradient(135deg, #667eea 0%, #764ba2 100%); 
                      color: white; 
                      padding: 15px 40px; 
                      text-decoration: none; 
                      border-radius: 5px; 
                      font-weight: bold; 
                      display: inline-block;">
                Confirmar mi cuenta
            </a>
        </div>
        
        <p style="color: #666; font-size: 14px;">
            Si no creaste esta cuenta, puedes ignorar este email de forma segura.
        </p>
        
        <p style="color: #666; font-size: 14px;">
            Si el botón no funciona, copia y pega este enlace en tu navegador:<br>
            <a href="{{ .ConfirmationURL }}" style="color: #667eea;">{{ .ConfirmationURL }}</a>
        </p>
    </div>
    
    <div style="text-align: center; margin-top: 20px; color: #999; font-size: 12px;">
        <p>
            © 2026 Oppositrack. Todos los derechos reservados.<br>
            <a href="https://tudominio.com" style="color: #667eea;">tudominio.com</a>
        </p>
    </div>
    
</body>
</html>
```

**Variables disponibles**:
- `{{ .ConfirmationURL }}`: Enlace de confirmación (OBLIGATORIO)
- `{{ .Email }}`: Email del usuario
- `{{ .Token }}`: Token de confirmación (si quieres construir tu propia URL)
- `{{ .TokenHash }}`: Hash del token
- `{{ .SiteURL }}`: URL de tu sitio configurada en Supabase

---

### Paso 4: Configurar URL de Redirección

1. En **Authentication** > **URL Configuration**
2. Configura:
   ```
   Site URL: https://tudominio.com
   ```
3. En **Redirect URLs**, añade:
   ```
   https://tudominio.com/auth/callback
   myapp://auth/callback (para deep linking móvil)
   ```

---

## 📱 Manejo en la Aplicación

### Flujo Actual (Sin Confirmación)

```kotlin
// Usuario se registra
auth.signUpWith(Email) { ... }

// ✅ Sesión disponible inmediatamente
val session = auth.currentSessionOrNull()

// ✅ Usuario puede usar la app
```

### Flujo con Confirmación Habilitada

```kotlin
// Usuario se registra
auth.signUpWith(Email) { ... }

// ❌ Sesión NO disponible
val session = auth.currentSessionOrNull() // null

// ❌ Usuario NO puede usar la app hasta confirmar email
```

### Modificación Necesaria en el Código

Cuando habilites confirmación de email, actualiza `SupabaseAuthRepositoryImp.kt`:

```kotlin
override suspend fun register(
    email: String,
    password: String,
    name: String,
    role: UserRole
): Result<User> {
    return try {
        // Sign up with Supabase Auth
        auth.signUpWith(Email) {
            this.email = email
            this.password = password
        }

        // IMPORTANTE: Con confirmación habilitada, NO habrá sesión
        val session = auth.currentSessionOrNull()
        
        if (session == null) {
            // Email confirmation está habilitado
            // Usuario creado pero NO puede iniciar sesión aún
            return Result.success(
                // Retornar un usuario temporal o null
                User(id = "", email = email, name = name, ...),
                "Te hemos enviado un email a $email. Por favor, verifica tu correo para activar tu cuenta."
            )
        }

        // Continuar con creación de perfil solo si hay sesión...
        // (Este código se ejecutará solo con confirmación deshabilitada)
    } catch (e: Exception) {
        Result.error(e, "Error al registrar usuario: ${e.message}")
    }
}
```

---

## 🎨 Pantalla de "Email Enviado"

Cuando habilites confirmación, considera crear una pantalla dedicada:

```kotlin
@Composable
fun EmailSentScreen(
    email: String,
    onResendEmail: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Email,
            contentDescription = null,
            modifier = Modifier.size(120.dp),
            tint = MaterialTheme.colorScheme.primary
        )
        
        Spacer(modifier = Modifier.height(24.dp))
        
        Text(
            text = "Verifica tu email",
            style = MaterialTheme.typography.headlineMedium
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Text(
            text = "Hemos enviado un email de confirmación a:",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
        
        Text(
            text = email,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.primary
        )
        
        Spacer(modifier = Modifier.height(16.dp))
        
        Text(
            text = "Por favor, revisa tu bandeja de entrada y haz clic en el enlace para activar tu cuenta.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        
        Spacer(modifier = Modifier.height(32.dp))
        
        OutlinedButton(
            onClick = onResendEmail,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Reenviar email")
        }
        
        Spacer(modifier = Modifier.height(8.dp))
        
        TextButton(onClick = onBack) {
            Text("Volver al login")
        }
    }
}
```

---

## 🔄 Reenviar Email de Confirmación

Implementa esta función en tu repositorio:

```kotlin
override suspend fun resendConfirmationEmail(email: String): Result<Unit> {
    return try {
        auth.resend(
            type = Email,
            email = email
        )
        Result.success(Unit, "Email de confirmación reenviado")
    } catch (e: Exception) {
        Result.error(e, "Error al reenviar email")
    }
}
```

---

## 🔗 Deep Linking (Opcional - Para Apps Móviles)

Para que el enlace del email abra tu app directamente:

### Android

1. En `AndroidManifest.xml`:

```xml
<activity android:name=".MainActivity">
    <intent-filter android:autoVerify="true">
        <action android:name="android.intent.action.VIEW" />
        <category android:name="android.intent.category.DEFAULT" />
        <category android:name="android.intent.category.BROWSABLE" />
        <data
            android:scheme="https"
            android:host="tudominio.com"
            android:pathPrefix="/auth/callback" />
    </intent-filter>
    
    <intent-filter>
        <action android:name="android.intent.action.VIEW" />
        <category android:name="android.intent.category.DEFAULT" />
        <category android:name="android.intent.category.BROWSABLE" />
        <data android:scheme="oppositrack" />
    </intent-filter>
</activity>
```

2. Maneja el deep link en tu `MainActivity`:

```kotlin
override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    
    handleDeepLink(intent)
}

override fun onNewIntent(intent: Intent?) {
    super.onNewIntent(intent)
    handleDeepLink(intent)
}

private fun handleDeepLink(intent: Intent?) {
    val data = intent?.data
    if (data != null && data.fragment?.contains("access_token") == true) {
        // Supabase ha confirmado el email
        // Redirigir a la pantalla principal
    }
}
```

---

## ✅ Checklist de Activación

- [ ] Configurar SMTP (Gmail, SendGrid o Resend)
- [ ] Habilitar "Enable email confirmations"
- [ ] Personalizar plantilla de email
- [ ] Configurar Site URL y Redirect URLs
- [ ] Actualizar código para manejar sesión nula
- [ ] Crear pantalla "Email Enviado"
- [ ] Implementar función de reenvío
- [ ] (Opcional) Configurar deep linking
- [ ] Probar flujo completo end-to-end
- [ ] Verificar que emails llegan correctamente
- [ ] Verificar que links funcionan

---

## 🧪 Testing

1. **Registra un usuario de prueba**
2. **Verifica que recibe el email** (revisa spam si no llega)
3. **Haz clic en el enlace** del email
4. **Verifica que la cuenta se activa** en Supabase Dashboard
5. **Intenta hacer login** en la app

---

## ❓ Troubleshooting

### "No recibo el email"

- ✅ Verifica configuración SMTP
- ✅ Revisa carpeta de spam
- ✅ Verifica que el email del remitente está verificado
- ✅ Revisa logs en Supabase Dashboard > Logs

### "El enlace no funciona"

- ✅ Verifica que Site URL esté configurado correctamente
- ✅ Verifica que Redirect URLs incluyan la URL del enlace
- ✅ Revisa que no haya expirado (válido 24 horas por defecto)

### "Error al confirmar"

- ✅ Verifica que el token no ha sido usado ya
- ✅ Verifica que el usuario no está ya confirmado
- ✅ Revisa logs de errores en Supabase

---

**Nota**: Para desarrollo, mantén la confirmación de email **DESHABILITADA** para facilitar el testing rápido. Habilítala solo cuando estés listo para producción.
