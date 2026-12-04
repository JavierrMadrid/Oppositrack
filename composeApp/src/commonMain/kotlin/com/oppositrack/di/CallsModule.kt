package com.oppositrack.di

import com.oppositrack.data.repository.CallChecklistRepositoryImp
import com.oppositrack.data.repository.CallScoringRepositoryImp
import com.oppositrack.data.repository.OppositionCallRepositoryImp
import com.oppositrack.domain.repository.CallChecklistRepository
import com.oppositrack.domain.repository.CallScoringRepository
import com.oppositrack.domain.repository.OppositionCallRepository
import com.oppositrack.domain.usecase.call.CreateChecklistReminderUseCase
import com.oppositrack.domain.usecase.call.CreateOppositionCallUseCase
import com.oppositrack.domain.usecase.call.DeleteOppositionCallUseCase
import com.oppositrack.domain.usecase.call.GetApplicableCallScoreUseCase
import com.oppositrack.domain.usecase.call.GetCallChecklistUseCase
import com.oppositrack.domain.usecase.call.GetCallScoringUseCase
import com.oppositrack.domain.usecase.call.GetUpcomingOppositionCallsUseCase
import com.oppositrack.domain.usecase.call.SaveCallChecklistUseCase
import com.oppositrack.domain.usecase.call.SaveCallScoringUseCase
import com.oppositrack.domain.usecase.call.ToggleChecklistItemUseCase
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

    // P-13 · baremo de la convocatoria (cortes, coeficientes y fuente)
    singleOf(::CallScoringRepositoryImp) bind CallScoringRepository::class
    singleOf(::GetCallScoringUseCase)
    singleOf(::SaveCallScoringUseCase)
    singleOf(::GetApplicableCallScoreUseCase)

    // P-16 · checklist de inscripcion y recordatorio diario
    singleOf(::CallChecklistRepositoryImp) bind CallChecklistRepository::class
    singleOf(::GetCallChecklistUseCase)
    singleOf(::SaveCallChecklistUseCase)
    singleOf(::ToggleChecklistItemUseCase)
    singleOf(::CreateChecklistReminderUseCase)
}
