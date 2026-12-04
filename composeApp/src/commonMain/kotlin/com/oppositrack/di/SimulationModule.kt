package com.oppositrack.di

import com.oppositrack.data.repository.SimulationReportRepositoryImp
import com.oppositrack.domain.repository.SimulationReportRepository
import com.oppositrack.domain.usecase.simulation.ConvertPriorityToTrainingUseCase
import com.oppositrack.domain.usecase.simulation.CreateFullSimulationUseCase
import com.oppositrack.domain.usecase.simulation.GenerateSimulationReportUseCase
import com.oppositrack.domain.usecase.simulation.GetFullSimulationSummaryUseCase
import com.oppositrack.domain.usecase.simulation.GetSimulationReportUseCase
import com.oppositrack.domain.usecase.simulation.GetSimulationScoreUseCase
import com.oppositrack.domain.usecase.simulation.SignSimulationReportUseCase
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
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

    // P-15 · informe post-simulacro, firma y conversion de prioridades
    singleOf(::SimulationReportRepositoryImp) bind SimulationReportRepository::class
    singleOf(::GenerateSimulationReportUseCase)
    singleOf(::GetSimulationReportUseCase)
    singleOf(::SignSimulationReportUseCase)
    singleOf(::ConvertPriorityToTrainingUseCase)
}
