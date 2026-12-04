package com.oppositrack.presentation.util

/**
 * V-05 · claves de ViewModel por cliente.
 *
 * En el detalle maestro-detalle de tablet se cambia de cliente sin salir de la
 * composición. `koinViewModel` reutiliza por defecto la instancia creada para el
 * mismo `ViewModelStoreOwner`, así que sin una key estable el panel derecho
 * seguiría mostrando los datos del cliente anterior. La key incluye el id para
 * que cada cliente tenga su propia instancia.
 */
fun clientDetailViewModelKey(clientId: String): String = "client-detail-$clientId"

/** Clave del ViewModel de estadísticas de un cliente concreto (ver [clientDetailViewModelKey]). */
fun clientStatsViewModelKey(clientId: String): String = "client-stats-$clientId"
