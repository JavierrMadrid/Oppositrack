package com.oppositrack.di

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.data.remote.datasource.OppositionDataSource
import com.oppositrack.data.repository.OppositionRepositoryImpl
import com.oppositrack.data.repository.SupabaseAuthRepository
import com.oppositrack.domain.repository.AuthRepository
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.auth.LoginUseCase
import com.oppositrack.domain.usecase.auth.RegisterUseCase
import com.oppositrack.domain.usecase.opposition.GetAllOppositionsUseCase
import com.oppositrack.domain.usecase.opposition.GetOppositionByIdUseCase
import com.oppositrack.domain.usecase.opposition.GetPhysicalTestByIdUseCase
import com.oppositrack.domain.usecase.opposition.GetPhysicalTestsForOppositionUseCase
import com.oppositrack.domain.usecase.opposition.SearchOppositionsUseCase
import com.oppositrack.presentation.auth.login.LoginViewModel
import com.oppositrack.presentation.auth.register.RegisterViewModel
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module

/**
 * Koin modules for dependency injection
 */

val dataModule = module {
    // Supabase Client
    single { SupabaseClientProvider.client }

    // Data Sources
    singleOf(::OppositionDataSource)

    // Repositories
    singleOf(::SupabaseAuthRepository) bind AuthRepository::class
    singleOf(::OppositionRepositoryImpl) bind OppositionRepository::class
}

val domainModule = module {
    // Auth Use Cases
    singleOf(::LoginUseCase)
    singleOf(::RegisterUseCase)
    singleOf(::GetCurrentUserUseCase)

    // Opposition Use Cases
    singleOf(::GetAllOppositionsUseCase)
    singleOf(::GetOppositionByIdUseCase)
    singleOf(::GetPhysicalTestsForOppositionUseCase)
    singleOf(::GetPhysicalTestByIdUseCase)
    singleOf(::SearchOppositionsUseCase)
}

val presentationModule = module {
    // ViewModels
    viewModelOf(::LoginViewModel)
    viewModelOf(::RegisterViewModel)
}

val appModules = listOf(
    dataModule,
    domainModule,
    presentationModule
)
