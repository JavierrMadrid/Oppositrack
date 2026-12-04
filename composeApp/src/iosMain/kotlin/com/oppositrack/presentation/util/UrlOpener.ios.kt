package com.oppositrack.presentation.util

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import platform.Foundation.NSURL
import platform.UIKit.UIApplication

@Composable
actual fun rememberUrlOpener(onError: (String) -> Unit): (String) -> Unit {
    return remember {
        { url ->
            val nsUrl = NSURL.URLWithString(url)
            if (nsUrl == null) {
                onError("El enlace del archivo no es válido")
            } else {
                UIApplication.sharedApplication.openURL(
                    nsUrl,
                    emptyMap<Any?, Any>(),
                    { success ->
                        if (!success) onError("No hay ninguna app para abrir este archivo")
                    }
                )
            }
        }
    }
}
