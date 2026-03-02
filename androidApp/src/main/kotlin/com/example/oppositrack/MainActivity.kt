package com.example.oppositrack

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import com.oppositrack.App
import com.oppositrack.core.data.SupabaseClientProvider

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        // Manejar deep link al arrancar la app desde un enlace de verificación
        handleSupabaseDeepLink(intent)

        setContent {
            App()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        // Manejar deep link cuando la app ya está abierta (launchMode="singleTask")
        handleSupabaseDeepLink(intent)
    }

    private fun handleSupabaseDeepLink(intent: Intent) {
        val uri = intent.data ?: return
        if (uri.scheme != "oppositrack") return
        // Delegar al singleton común (parseFragmentAndImportSession internamente)
        SupabaseClientProvider.handleDeepLink(uri.toString())
    }
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
