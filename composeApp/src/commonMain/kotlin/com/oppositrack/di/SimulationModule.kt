package com.oppositrack.di

import com.oppositrack.domain.usecase.simulation.CreateFullSimulationUseCase
import com.oppositrack.domain.usecase.simulation.GetFullSimulationSummaryUseCase
import com.oppositrack.domain.usecase.simulation.GetSimulationScoreUseCase
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module

/**
 * F-03 / F-04 · Simulacro completo y su resumen global.
 *
 * Módulo independiente para que el orquestador lo añada a `appModules` cuando
 * la UI esté lista. No modifica `AppModule` ni depende de la capa de presentación.
 */
val simulationModule = module {
    singleOf(::CreateFullSimulationUseCase)
    singleOf(::GetFullSimulationSummaryUseCase)
    // P-14 · nota estimada, delta al corte y prueba que mas penaliza
    singleOf(::GetSimulationScoreUseCase)
}
