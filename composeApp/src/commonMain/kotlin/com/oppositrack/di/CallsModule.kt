package com.oppositrack.di

import com.oppositrack.data.repository.OppositionCallRepositoryImp
import com.oppositrack.domain.repository.OppositionCallRepository
import com.oppositrack.domain.usecase.call.CreateOppositionCallUseCase
import com.oppositrack.domain.usecase.call.DeleteOppositionCallUseCase
import com.oppositrack.domain.usecase.call.GetUpcomingOppositionCallsUseCase
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.bind
import org.koin.dsl.module

/**
 * F-05 · Calendario de convocatorias.
 *
 * Módulo independiente para que el orquestador lo añada a `appModules` cuando
 * la UI esté lista. No modifica `AppModule`.
 */
val callsModule = module {
    singleOf(::OppositionCallRepositoryImp) bind OppositionCallRepository::class

    singleOf(::GetUpcomingOppositionCallsUseCase)
    singleOf(::CreateOppositionCallUseCase)
    singleOf(::DeleteOppositionCallUseCase)
}
