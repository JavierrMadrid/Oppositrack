package com.oppositrack.di

import com.oppositrack.data.repository.SupabaseAuthRepository
import com.oppositrack.domain.repository.AuthRepository
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.auth.LoginUseCase
import com.oppositrack.domain.usecase.auth.RegisterUseCase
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
    // Repositories
    singleOf(::SupabaseAuthRepository) bind AuthRepository::class
}

val domainModule = module {
    // Auth Use Cases
    singleOf(::LoginUseCase)
    singleOf(::RegisterUseCase)
    singleOf(::GetCurrentUserUseCase)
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
