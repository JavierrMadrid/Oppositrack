package com.oppositrack.di

import com.oppositrack.core.data.SupabaseClientProvider
import com.oppositrack.core.platform.createPushTokenProvider
import com.oppositrack.core.widget.TrainingReminderManager
import com.oppositrack.core.widget.WidgetCache
import com.oppositrack.data.repository.AccountDataRepositoryImp
import com.oppositrack.data.repository.AdjustmentRequestRepositoryImp
import com.oppositrack.data.repository.ChatRepositoryImp
import com.oppositrack.data.repository.CommentRepositoryImp
import com.oppositrack.data.repository.GroupChallengeRepositoryImp
import com.oppositrack.data.repository.GroupRepositoryImp
import com.oppositrack.data.repository.NotificationRepositoryImp
import com.oppositrack.data.repository.OppositionRepositoryImp
import com.oppositrack.data.repository.PendingInvitationRepositoryImp
import com.oppositrack.data.repository.PinnedMessageRepositoryImp
import com.oppositrack.data.repository.PushTokenRepositoryImp
import com.oppositrack.data.repository.SupabaseAuthRepositoryImp
import com.oppositrack.data.repository.TestGoalRepositoryImp
import com.oppositrack.data.repository.WeeklyReviewRepositoryImp
import com.oppositrack.data.repository.TestResultRepositoryImp
import com.oppositrack.data.repository.TrainerInvitationRepositoryImp
import com.oppositrack.data.repository.TrainingPlanRepositoryImp
import com.oppositrack.data.repository.TrainingRepositoryImp
import com.oppositrack.data.repository.TrainingTemplateRepositoryImp
import com.oppositrack.data.repository.UserRepositoryImp
import com.oppositrack.domain.repository.AccountDataRepository
import com.oppositrack.domain.repository.AdjustmentRequestRepository
import com.oppositrack.domain.repository.AuthRepository
import com.oppositrack.domain.repository.ChatRepository
import com.oppositrack.domain.repository.CommentRepository
import com.oppositrack.domain.repository.GroupChallengeRepository
import com.oppositrack.domain.repository.GroupRepository
import com.oppositrack.domain.repository.NotificationRepository
import com.oppositrack.domain.repository.OppositionRepository
import com.oppositrack.domain.repository.PendingInvitationRepository
import com.oppositrack.domain.repository.PinnedMessageRepository
import com.oppositrack.domain.repository.PushTokenRepository
import com.oppositrack.domain.repository.TestGoalRepository
import com.oppositrack.domain.repository.WeeklyReviewRepository
import com.oppositrack.domain.repository.TestResultRepository
import com.oppositrack.domain.repository.TrainerInvitationRepository
import com.oppositrack.domain.repository.TrainingPlanRepository
import com.oppositrack.domain.repository.TrainingRepository
import com.oppositrack.domain.repository.TrainingTemplateRepository
import com.oppositrack.domain.repository.UserRepository
import com.oppositrack.domain.usecase.auth.AcceptLegalConsentUseCase
import com.oppositrack.domain.usecase.auth.GetCurrentUserUseCase
import com.oppositrack.domain.usecase.auth.GetLegalConsentStatusUseCase
import com.oppositrack.domain.usecase.auth.LoginUseCase
import com.oppositrack.domain.usecase.auth.LogoutUseCase
import com.oppositrack.domain.usecase.auth.RegisterUseCase
import com.oppositrack.domain.usecase.auth.SignInWithGoogleUseCase
import com.oppositrack.domain.usecase.account.DeleteAccountUseCase
import com.oppositrack.domain.usecase.account.ExportAccountDataUseCase
import com.oppositrack.domain.usecase.opposition.GetAllOppositionsUseCase
import com.oppositrack.domain.usecase.opposition.GetOppositionByIdUseCase
import com.oppositrack.domain.usecase.opposition.GetPhysicalTestByIdUseCase
import com.oppositrack.domain.usecase.opposition.GetPhysicalTestsForOppositionUseCase
import com.oppositrack.domain.usecase.opposition.SearchOppositionsUseCase
import com.oppositrack.domain.usecase.training.CreateTrainingUseCase
import com.oppositrack.domain.usecase.training.GetMyTrainingsUseCase
import com.oppositrack.domain.usecase.training.GetMyTrainingsBasicUseCase
import com.oppositrack.domain.usecase.training.GetTrainingDetailUseCase
import com.oppositrack.domain.usecase.training.CompleteTrainingUseCase
import com.oppositrack.domain.usecase.training.AddCommentUseCase
import com.oppositrack.domain.usecase.training.AddResultCommentUseCase
import com.oppositrack.domain.usecase.training.AddSessionMediaUseCase
import com.oppositrack.domain.usecase.training.DeleteSessionMediaUseCase
import com.oppositrack.domain.usecase.training.GetCommentsForResultUseCase
import com.oppositrack.domain.usecase.training.GetRecentTrainerFeedbackUseCase
import com.oppositrack.domain.usecase.training.UpdateTrainingUseCase
import com.oppositrack.domain.usecase.training.DeleteTrainingUseCase
import com.oppositrack.domain.usecase.training.UpdateTrainingFeedbackUseCase
import com.oppositrack.domain.usecase.training.DuplicateTrainingUseCase
import com.oppositrack.domain.usecase.training.StartTrainingSessionUseCase
import com.oppositrack.domain.usecase.training.SetExerciseCompletedUseCase
import com.oppositrack.domain.usecase.progress.RecordTestResultUseCase
import com.oppositrack.domain.usecase.progress.GetMyProgressUseCase
import com.oppositrack.domain.usecase.progress.GetProgressForTestUseCase
import com.oppositrack.domain.usecase.progress.GetHistoricalResultsUseCase
import com.oppositrack.domain.usecase.progress.GetStatsOverviewUseCase
import com.oppositrack.domain.usecase.group.JoinGroupByCodeUseCase
import com.oppositrack.domain.usecase.group.GetMyGroupsUseCase
import com.oppositrack.domain.usecase.group.CreateGroupUseCase
import com.oppositrack.domain.usecase.group.UpdateGroupUseCase
import com.oppositrack.domain.usecase.group.DeleteGroupUseCase
import com.oppositrack.domain.usecase.group.GetGroupMembersUseCase
import com.oppositrack.domain.usecase.group.GetGroupByIdUseCase
import com.oppositrack.domain.usecase.group.AddClientToGroupUseCase
import com.oppositrack.domain.usecase.group.RemoveClientFromGroupUseCase
import com.oppositrack.domain.usecase.group.GetGroupByInvitationCodeUseCase
import com.oppositrack.domain.usecase.group.GetGroupMemberCountsUseCase
import com.oppositrack.domain.usecase.group.GetGroupPulseUseCase
import com.oppositrack.domain.usecase.group.CreateGroupChallengeUseCase
import com.oppositrack.domain.usecase.group.DeleteGroupChallengeUseCase
import com.oppositrack.domain.usecase.trainer.CreateTrainerInvitationUseCase
import com.oppositrack.domain.usecase.trainer.GetTrainerClientsUseCase
import com.oppositrack.domain.usecase.trainer.GetClientDetailUseCase
import com.oppositrack.domain.usecase.trainer.JoinTrainerByCodeUseCase
import com.oppositrack.domain.usecase.trainer.UnlinkFromTrainerUseCase
import com.oppositrack.domain.usecase.trainer.RemoveClientUseCase
import com.oppositrack.domain.usecase.notification.GetMyNotificationsUseCase
import com.oppositrack.domain.usecase.invitation.DefaultPendingInvitationHandler
import com.oppositrack.domain.usecase.invitation.PendingInvitationHandler
import com.oppositrack.domain.usecase.notification.GetUnreadNotificationCountUseCase
import com.oppositrack.domain.usecase.notification.RegisterPushTokenUseCase
import com.oppositrack.domain.usecase.notification.UnregisterPushTokenUseCase
import com.oppositrack.domain.usecase.notification.DeleteAllNotificationsUseCase
import com.oppositrack.domain.usecase.notification.MarkAllNotificationsReadUseCase
import com.oppositrack.domain.usecase.notification.MarkNotificationReadUseCase
import com.oppositrack.domain.usecase.chat.GetChatMessagesUseCase
import com.oppositrack.domain.usecase.chat.GetChatUnreadCountUseCase
import com.oppositrack.domain.usecase.chat.MarkChatReadUseCase
import com.oppositrack.domain.usecase.chat.ObserveChatMessagesUseCase
import com.oppositrack.domain.usecase.chat.SendChatMessageUseCase
import com.oppositrack.domain.usecase.user.UpdateUserOppositionUseCase
import com.oppositrack.domain.usecase.user.GetUserByIdUseCase
import com.oppositrack.domain.usecase.user.UpdateExamDateUseCase
import com.oppositrack.domain.usecase.user.UpdateProfileUseCase
import com.oppositrack.domain.usecase.goal.GetTestGoalsUseCase
import com.oppositrack.domain.usecase.goal.SetTestGoalUseCase
import com.oppositrack.domain.usecase.goal.DeleteTestGoalUseCase
import com.oppositrack.domain.usecase.weeklyreview.GetWeekReviewUseCase
import com.oppositrack.domain.usecase.weeklyreview.MarkWeekReviewedUseCase
import com.oppositrack.domain.usecase.weeklyreview.UnmarkWeekReviewedUseCase
import com.oppositrack.domain.usecase.adjustment.*
import com.oppositrack.domain.usecase.pinned.*
import com.oppositrack.domain.usecase.plan.*
import com.oppositrack.domain.usecase.template.*
import com.oppositrack.presentation.achievements.AchievementsViewModel
import com.oppositrack.presentation.adjustment.AdjustmentRequestsViewModel
import com.oppositrack.presentation.adjustment.CreateAdjustmentRequestViewModel
import com.oppositrack.presentation.calls.OppositionCallDetailViewModel
import com.oppositrack.presentation.calls.OppositionCallsViewModel
import com.oppositrack.presentation.auth.login.LoginViewModel
import com.oppositrack.presentation.auth.register.RegisterViewModel
import com.oppositrack.presentation.onboarding.JoinInvitationViewModel
import com.oppositrack.presentation.splash.SplashViewModel
import com.oppositrack.presentation.calendar.CalendarViewModel
import com.oppositrack.presentation.calendar.MonthlyCalendarViewModel
import com.oppositrack.presentation.trainer.calendar.TrainerMonthlyCalendarViewModel
import com.oppositrack.presentation.note.CreateNoteViewModel
import com.oppositrack.presentation.note.NoteDetailViewModel
import com.oppositrack.presentation.history.TrainingHistoryViewModel
import com.oppositrack.presentation.history.ResultHistoryViewModel
import com.oppositrack.presentation.dashboard.ClientDashboardViewModel
import com.oppositrack.presentation.home.HomeViewModel
import com.oppositrack.presentation.main.MainViewModel
import com.oppositrack.presentation.notifications.NotificationsViewModel
import com.oppositrack.presentation.profile.ProfileViewModel
import com.oppositrack.presentation.profile.edit.EditProfileViewModel
import com.oppositrack.presentation.stats.StatsViewModel
import com.oppositrack.presentation.opposition.SelectOppositionViewModel
import com.oppositrack.presentation.training.select.SelectTrainingTypeViewModel
import com.oppositrack.presentation.training.create_free.CreateFreeTrainingViewModel
import com.oppositrack.presentation.training.create_test.CreateTestSimulationViewModel
import com.oppositrack.presentation.training.create_test.CreateGroupTestSimulationViewModel
import com.oppositrack.presentation.training.create_test.EditTestSimulationViewModel
import com.oppositrack.presentation.training.full_simulation.CreateFullSimulationViewModel
import com.oppositrack.presentation.training.full_simulation.FullSimulationSummaryViewModel
import com.oppositrack.presentation.training.detail.TrainingDetailViewModel
import com.oppositrack.presentation.training.edit.EditTrainingViewModel
import com.oppositrack.presentation.group.preview.GroupPreviewViewModel
import com.oppositrack.presentation.group.pulse.GroupPulseViewModel
import com.oppositrack.presentation.trainer.TrainerInfoViewModel
import com.oppositrack.presentation.trainer.groups.ManageGroupsViewModel
import com.oppositrack.presentation.trainer.groupdetail.GroupDetailViewModel
import com.oppositrack.presentation.trainer.clients.TrainerClientsViewModel
import com.oppositrack.presentation.trainer.calendar.TrainerCalendarViewModel
import com.oppositrack.presentation.chat.ChatViewModel
import com.oppositrack.presentation.trainer.clientdetail.ClientDetailViewModel
import com.oppositrack.presentation.trainer.plan.GeneratePlanViewModel
import com.oppositrack.presentation.trainer.plan.TrainingPlanViewModel
import com.oppositrack.presentation.trainer.templates.TrainingTemplatesViewModel
import com.oppositrack.presentation.trainer.templates.detail.TemplateDetailViewModel
import com.oppositrack.presentation.template.list.TemplateListViewModel
import com.oppositrack.presentation.template.assign.AssignTemplateViewModel
import com.oppositrack.presentation.result.RecordResultViewModel
import com.oppositrack.presentation.trainings.TrainingsListViewModel
import com.oppositrack.presentation.settings.ChangePasswordViewModel
import com.oppositrack.presentation.settings.SettingsViewModel
import com.oppositrack.domain.model.TestUnit
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.module.dsl.viewModelOf
import org.koin.dsl.bind
import org.koin.dsl.module
import kotlin.time.Instant

/**
 * Koin modules for dependency injection
 */

val dataModule = module {
    // Supabase Client
    single { SupabaseClientProvider.client }

    // Repositories
    singleOf(::SupabaseAuthRepositoryImp) bind AuthRepository::class
    singleOf(::OppositionRepositoryImp) bind OppositionRepository::class
    singleOf(::TrainingRepositoryImp) bind TrainingRepository::class
    singleOf(::TestResultRepositoryImp) bind TestResultRepository::class
    singleOf(::UserRepositoryImp) bind UserRepository::class
    singleOf(::GroupRepositoryImp) bind GroupRepository::class
    // P-18 · retos colectivos de grupo
    singleOf(::GroupChallengeRepositoryImp) bind GroupChallengeRepository::class
    singleOf(::TrainerInvitationRepositoryImp) bind TrainerInvitationRepository::class
    singleOf(::NotificationRepositoryImp) bind NotificationRepository::class
    singleOf(::TrainingTemplateRepositoryImp) bind TrainingTemplateRepository::class
    singleOf(::TestGoalRepositoryImp) bind TestGoalRepository::class
    // P-05 · estado de revisión semanal
    singleOf(::WeeklyReviewRepositoryImp) bind WeeklyReviewRepository::class
    // P-07 · solicitudes de ajuste cliente -> entrenador
    singleOf(::AdjustmentRequestRepositoryImp) bind AdjustmentRequestRepository::class
    // P-08 · mensaje fijado por cliente o grupo
    singleOf(::PinnedMessageRepositoryImp) bind PinnedMessageRepository::class
    // P-09 · plan de entrenamiento por semanas (borrador DRAFT; P-10 publica)
    singleOf(::TrainingPlanRepositoryImp) bind TrainingPlanRepository::class
    // F-16 · chat entrenador-cliente
    singleOf(::ChatRepositoryImp) bind ChatRepository::class
    // P-06 · comentarios anclados a sesion o marca
    singleOf(::CommentRepositoryImp) bind CommentRepository::class
    // Push (FCM Android; iOS pendiente de APNs)
    single { createPushTokenProvider() }
    singleOf(::PushTokenRepositoryImp) bind PushTokenRepository::class
    // RGPD: exportación y borrado de cuenta vía Edge Functions
    singleOf(::AccountDataRepositoryImp) bind AccountDataRepository::class
    // P-01: código de invitación pendiente en auth.user_metadata
    singleOf(::PendingInvitationRepositoryImp) bind PendingInvitationRepository::class
    // P-20 · caché local del widget y ajuste del recordatorio diario
    single { WidgetCache() }
    single { TrainingReminderManager() }
}

val domainModule = module {
    // Auth Use Cases
    singleOf(::LoginUseCase)
    singleOf(::LogoutUseCase)
    singleOf(::RegisterUseCase)
    singleOf(::GetCurrentUserUseCase)
    singleOf(::SignInWithGoogleUseCase)
    singleOf(::GetLegalConsentStatusUseCase)
    singleOf(::AcceptLegalConsentUseCase)

    // Account / RGPD
    singleOf(::ExportAccountDataUseCase)
    singleOf(::DeleteAccountUseCase)

    // P-01: procesa la invitación después del registro o de confirmar el email
    singleOf(::DefaultPendingInvitationHandler) bind PendingInvitationHandler::class

    // Opposition Use Cases
    singleOf(::GetAllOppositionsUseCase)
    singleOf(::GetOppositionByIdUseCase)
    singleOf(::GetPhysicalTestsForOppositionUseCase)
    singleOf(::GetPhysicalTestByIdUseCase)
    singleOf(::SearchOppositionsUseCase)

    // Training Use Cases
    singleOf(::GetMyTrainingsUseCase)
    singleOf(::GetMyTrainingsBasicUseCase)
    singleOf(::CreateTrainingUseCase)
    singleOf(::GetTrainingDetailUseCase)
    singleOf(::CompleteTrainingUseCase)
    singleOf(::AddCommentUseCase)
    // P-06 · feedback anclado a una marca y feed de Inicio
    singleOf(::AddResultCommentUseCase)
    singleOf(::GetCommentsForResultUseCase)
    singleOf(::GetRecentTrainerFeedbackUseCase)
    singleOf(::UpdateTrainingUseCase)
    singleOf(::DeleteTrainingUseCase)
    // F-09 · feedback de sesión
    singleOf(::UpdateTrainingFeedbackUseCase)
    // F-14 · duplicar entrenamiento
    singleOf(::DuplicateTrainingUseCase)
    // F-08 · soporte de modo sesión
    singleOf(::StartTrainingSessionUseCase)
    singleOf(::SetExerciseCompletedUseCase)
    // P-17 · notas de voz y vídeos cortos anclados a una sesión
    singleOf(::AddSessionMediaUseCase)
    singleOf(::DeleteSessionMediaUseCase)

    // Progress Use Cases
    singleOf(::RecordTestResultUseCase)
    singleOf(::GetMyProgressUseCase)
    singleOf(::GetProgressForTestUseCase)
    singleOf(::GetHistoricalResultsUseCase)
    // P0 rendimiento · estadísticas en una sola carga (batch)
    singleOf(::GetStatsOverviewUseCase)

    // Group Use Cases
    singleOf(::JoinGroupByCodeUseCase)
    singleOf(::GetMyGroupsUseCase)
    singleOf(::CreateGroupUseCase)
    singleOf(::UpdateGroupUseCase)
    singleOf(::DeleteGroupUseCase)
    singleOf(::GetGroupMembersUseCase)
    singleOf(::GetGroupByIdUseCase)
    singleOf(::AddClientToGroupUseCase)
    singleOf(::RemoveClientFromGroupUseCase)
    singleOf(::GetGroupByInvitationCodeUseCase)
    // P0 rendimiento · conteo de miembros en batch
    singleOf(::GetGroupMemberCountsUseCase)
    // P-18 · pulso de grupo y retos colectivos. Los agregados se calculan en
    // servidor con la RPC get_group_pulse para no depender de la RLS de los
    // demás miembros.
    single {
        GetGroupPulseUseCase(
            getCurrentUserUseCase = get(),
            groupRepository = get(),
            groupChallengeRepository = get(),
            pinnedMessageRepository = get(),
            userRepository = get()
        )
    }
    singleOf(::CreateGroupChallengeUseCase)
    singleOf(::DeleteGroupChallengeUseCase)

    // Trainer Use Cases
    singleOf(::CreateTrainerInvitationUseCase)
    singleOf(::GetTrainerClientsUseCase)
    singleOf(::GetClientDetailUseCase)
    singleOf(::JoinTrainerByCodeUseCase)
    singleOf(::UnlinkFromTrainerUseCase)
    singleOf(::RemoveClientUseCase)

    // User Use Cases
    singleOf(::UpdateUserOppositionUseCase)
    singleOf(::GetUserByIdUseCase)
    singleOf(::UpdateProfileUseCase)
    singleOf(::UpdateExamDateUseCase)

    // Goal Use Cases (F-02)
    singleOf(::GetTestGoalsUseCase)
    singleOf(::SetTestGoalUseCase)
    singleOf(::DeleteTestGoalUseCase)

    // Weekly review Use Cases (P-05)
    singleOf(::MarkWeekReviewedUseCase)
    singleOf(::GetWeekReviewUseCase)
    singleOf(::UnmarkWeekReviewedUseCase)

    // Adjustment request Use Cases (P-07)
    singleOf(::CreateAdjustmentRequestUseCase)
    singleOf(::GetPendingAdjustmentsForTrainerUseCase)
    singleOf(::GetAdjustmentsForClientUseCase)
    singleOf(::ResolveAdjustmentRequestUseCase)
    singleOf(::CancelAdjustmentRequestUseCase)
    // P-11 · cola con contexto. Se construye a mano para que el Clock use su
    // valor por defecto (Clock.System) sin registrarlo en el grafo.
    single {
        GetPendingAdjustmentsWithContextUseCase(
            getCurrentUserUseCase = get(),
            adjustmentRequestRepository = get(),
            trainingRepository = get(),
            testResultRepository = get(),
            userRepository = get(),
            oppositionRepository = get()
        )
    }

    // Training plan Use Cases (P-09/P-10)
    singleOf(::GeneratePlanDraftUseCase)
    singleOf(::GetActivePlanUseCase)
    singleOf(::UpdatePlanWeekUseCase)
    singleOf(::SetWeekTemplatesUseCase)
    singleOf(::DeletePlanDraftUseCase)
    singleOf(::PublishPlanUseCase)
    singleOf(::UnpublishPlanUseCase)
    singleOf(::GetPublishedPlanForClientUseCase)

    // Pinned message Use Cases (P-08)
    singleOf(::GetPinnedMessagesForClientUseCase)
    singleOf(::GetPinnedMessagesForTrainerClientUseCase)
    singleOf(::GetPinnedMessageForGroupUseCase)
    singleOf(::PinClientMessageUseCase)
    singleOf(::PinGroupMessageUseCase)
    singleOf(::UnpinMessageUseCase)

    // Chat Use Cases (F-16)
    singleOf(::GetChatMessagesUseCase)
    singleOf(::SendChatMessageUseCase)
    singleOf(::MarkChatReadUseCase)
    singleOf(::GetChatUnreadCountUseCase)
    singleOf(::ObserveChatMessagesUseCase)

    // Notification Use Cases
    singleOf(::GetMyNotificationsUseCase)
    singleOf(::GetUnreadNotificationCountUseCase)
    // Push tokens
    singleOf(::RegisterPushTokenUseCase)
    singleOf(::UnregisterPushTokenUseCase)
    singleOf(::MarkNotificationReadUseCase)
    singleOf(::MarkAllNotificationsReadUseCase)
    singleOf(::DeleteAllNotificationsUseCase)

    // Template Use Cases
    singleOf(::GetTrainerTemplatesUseCase)
    singleOf(::GetTemplateByIdUseCase)
    singleOf(::CreateTemplateUseCase)
    singleOf(::UpdateTemplateUseCase)
    singleOf(::DeleteTemplateUseCase)
    singleOf(::AssignTemplateUseCase)
    singleOf(::AssignTemplateForWeeksUseCase)
    singleOf(::CreateTrainingFromTemplateUseCase)
    // P-12 · duplicado de la semana anterior de un grupo
    singleOf(::DuplicateGroupWeekUseCase)
}

val presentationModule = module {
    // ViewModels
    viewModelOf(::LoginViewModel)
    viewModelOf(::SplashViewModel)
    viewModelOf(::RegisterViewModel)
    viewModelOf(::JoinInvitationViewModel)
    viewModelOf(::CalendarViewModel)
    viewModelOf(::ClientDashboardViewModel)
    viewModelOf(::HomeViewModel)
    viewModelOf(::MainViewModel)
    viewModelOf(::ProfileViewModel)
    viewModelOf(::NotificationsViewModel)
    // P-07 · solicitudes de ajuste (misma pantalla para cliente y entrenador)
    viewModelOf(::AdjustmentRequestsViewModel)
    viewModel { (trainingId: String?) ->
        CreateAdjustmentRequestViewModel(
            trainingId = trainingId,
            createAdjustmentRequestUseCase = get()
        )
    }
    viewModelOf(::EditProfileViewModel)
    viewModelOf(::SelectOppositionViewModel)
    viewModelOf(::SelectTrainingTypeViewModel)
    viewModelOf(::ChangePasswordViewModel)
    viewModelOf(::SettingsViewModel)
    // F-23 · logros del cliente
    viewModelOf(::AchievementsViewModel)
    // F-05 · calendario de convocatorias
    viewModelOf(::OppositionCallsViewModel)

    // P-13 · detalle de convocatoria y editor de baremo
    viewModel { (callId: String) ->
        OppositionCallDetailViewModel(
            callId = callId,
            getCurrentUserUseCase = get(),
            oppositionCallRepository = get(),
            getPhysicalTestsForOppositionUseCase = get(),
            getCallScoringUseCase = get(),
            saveCallScoringUseCase = get(),
            getCallChecklistUseCase = get(),
            saveCallChecklistUseCase = get(),
            toggleChecklistItemUseCase = get(),
            createChecklistReminderUseCase = get()
        )
    }

    // CreateFreeTrainingViewModel with optional parameters
    factory<CreateFreeTrainingViewModel> { (preselectedClientId: String?, preselectedDate: String?) ->
        CreateFreeTrainingViewModel(
            preselectedClientId = preselectedClientId,
            preselectedDate = preselectedDate,
            getCurrentUserUseCase = get(),
            createTrainingUseCase = get()
        )
    }

    // CreateTestSimulationViewModel with optional parameters
    factory<CreateTestSimulationViewModel> { (preselectedClientId: String?, preselectedDate: String?) ->
        CreateTestSimulationViewModel(
            preselectedClientId = preselectedClientId,
            preselectedDate = preselectedDate,
            getCurrentUserUseCase = get(),
            getUserByIdUseCase = get(),
            getPhysicalTestsForOppositionUseCase = get(),
            createTrainingUseCase = get()
        )
    }

    // CreateGroupTestSimulationViewModel with optional parameters
    factory { (preselectedGroupId: String, preselectedDate: String?) ->
        CreateGroupTestSimulationViewModel(
            preselectedGroupId = preselectedGroupId,
            preselectedDate = preselectedDate,
            getCurrentUserUseCase = get(),
            getGroupByIdUseCase = get(),
            getPhysicalTestsForOppositionUseCase = get(),
            createTrainingUseCase = get()
        )
    }

    // F-03 · simulacro completo (solo cliente). Recibe el día elegido en el
    // calendario, o null cuando se abre desde Inicio/Estadísticas.
    viewModel { (selectedDate: String?) ->
        CreateFullSimulationViewModel(
            preselectedDate = selectedDate,
            getCurrentUserUseCase = get(),
            getPhysicalTestsForOppositionUseCase = get(),
            createFullSimulationUseCase = get()
        )
    }

    // F-04 · resumen global del simulacro (grupo + cliente) y P-15 · informe
    // post-simulacro. El ViewModel resuelve el rol y el cliente real del grupo
    // antes de pedir resumen, nota e informe.
    factory { (clientId: String, groupId: String) ->
        FullSimulationSummaryViewModel(
            clientId = clientId,
            groupId = groupId,
            getCurrentUserUseCase = get(),
            trainingRepository = get(),
            userRepository = get(),
            getFullSimulationSummaryUseCase = get(),
            getSimulationScoreUseCase = get(),
            getSimulationReportUseCase = get(),
            generateSimulationReportUseCase = get(),
            signSimulationReportUseCase = get(),
            convertPriorityToTrainingUseCase = get()
        )
    }

    factory {
        TrainerInfoViewModel(
            getCurrentUserUseCase = get(),
            getUserByIdUseCase = get(),
            getMyGroupsUseCase = get(),
            unlinkFromTrainerUseCase = get()
        )
    }

    // ChatViewModel (F-16) — conversación con el otro participante
    factory { (otherUserId: String, otherUserName: String) ->
        ChatViewModel(
            getCurrentUserUseCase = get(),
            getChatMessagesUseCase = get(),
            sendChatMessageUseCase = get(),
            markChatReadUseCase = get(),
            observeChatMessagesUseCase = get(),
            otherUserId = otherUserId,
            otherUserName = otherUserName
        )
    }

    // GroupPreviewViewModel — requires invitationCode parameter
    factory { (invitationCode: String) ->
        GroupPreviewViewModel(
            invitationCode = invitationCode,
            getCurrentUserUseCase = get(),
            getGroupByInvitationCodeUseCase = get(),
            joinGroupByCodeUseCase = get()
        )
    }
    viewModelOf(::ManageGroupsViewModel)
    viewModelOf(::TrainerClientsViewModel)
    viewModelOf(::TrainerCalendarViewModel)
    viewModelOf(::TrainingsListViewModel)
    viewModelOf(::TrainingTemplatesViewModel)

    // TemplateDetailViewModel with optional parameters for both template and training modes
    factory { (templateId: String?, mode: com.oppositrack.presentation.trainer.templates.detail.DetailMode, clientId: String?, groupId: String?, scheduledDate: Instant?) ->
        TemplateDetailViewModel(
            templateId = templateId,
            mode = mode,
            clientId = clientId,
            groupId = groupId,
            scheduledDate = scheduledDate,
            getTemplateByIdUseCase = get(),
            createTemplateUseCase = get(),
            updateTemplateUseCase = get(),
            createTrainingUseCase = get(),
            getGroupMembersUseCase = get(),
            getCurrentUserUseCase = get(),
            oppositionRepository = get()
        )
    }

    // TrainingDetailViewModel with parameters
    factory { (trainingId: String, isEditMode: Boolean) ->
        TrainingDetailViewModel(
            getTrainingDetailUseCase = get(),
            completeTrainingUseCase = get(),
            deleteTrainingUseCase = get(),
            getCurrentUserUseCase = get(),
            startTrainingSessionUseCase = get(),
            setExerciseCompletedUseCase = get(),
            updateTrainingFeedbackUseCase = get(),
            duplicateTrainingUseCase = get(),
            addCommentUseCase = get(),
            addSessionMediaUseCase = get(),
            deleteSessionMediaUseCase = get(),
            trainingRepository = get(),
            userRepository = get(),
            oppositionRepository = get(),
            testResultRepository = get(),
            trainingId = trainingId,
            isEditMode = isEditMode
        )
    }

    // EditTrainingViewModel with parameters
    factory { (trainingId: String) ->
        EditTrainingViewModel(
            getTrainingDetailUseCase = get(),
            updateTrainingUseCase = get(),
            oppositionRepository = get(),
            trainingId = trainingId
        )
    }

    // EditTestSimulationViewModel with parameters
    factory { (trainingId: String) ->
        EditTestSimulationViewModel(
            trainingId = trainingId,
            getTrainingDetailUseCase = get(),
            getPhysicalTestsForOppositionUseCase = get(),
            getUserByIdUseCase = get(),
            getGroupByIdUseCase = get(),
            updateTrainingUseCase = get()
        )
    }

    // ClientDetailViewModel with parameters
    factory { (clientId: String) ->
        ClientDetailViewModel(
            clientId = clientId,
            getClientDetailUseCase = get(),
            removeClientUseCase = get(),
            // P-05 · revisión semanal
            getWeekReviewUseCase = get(),
            markWeekReviewedUseCase = get(),
            unmarkWeekReviewedUseCase = get(),
            // P-08 · mensaje fijado
            getPinnedMessagesForTrainerClientUseCase = get(),
            pinClientMessageUseCase = get(),
            unpinMessageUseCase = get(),
            // P-09 · plan de entrenamiento
            getActivePlanUseCase = get()
        )
    }

    // P-09 · generar borrador de plan desde la ficha del cliente
    factory { (clientId: String, initialExamDate: String?) ->
        GeneratePlanViewModel(
            clientId = clientId,
            initialExamDate = initialExamDate,
            generatePlanDraftUseCase = get()
        )
    }

    // P-09 · editor de semanas del plan (vista entrenador)
    factory { (clientId: String) ->
        TrainingPlanViewModel(
            clientId = clientId,
            getActivePlanUseCase = get(),
            getCurrentUserUseCase = get(),
            getTrainerTemplatesUseCase = get(),
            updatePlanWeekUseCase = get(),
            setWeekTemplatesUseCase = get(),
            deletePlanDraftUseCase = get(),
            // P-10 · publicar / despublicar el plan
            publishPlanUseCase = get(),
            unpublishPlanUseCase = get()
        )
    }

    // GroupDetailViewModel with parameters
    factory { (groupId: String) ->
        GroupDetailViewModel(
            groupId = groupId,
            getGroupByIdUseCase = get(),
            getGroupMembersUseCase = get(),
            addClientToGroupUseCase = get(),
            removeClientFromGroupUseCase = get(),
            updateGroupUseCase = get(),
            deleteGroupUseCase = get(),
            getTrainerClientsUseCase = get(),
            getCurrentUserUseCase = get(),
            getAllOppositionsUseCase = get(),
            // P-08 · mensaje fijado del grupo
            getPinnedMessageForGroupUseCase = get(),
            pinGroupMessageUseCase = get(),
            unpinMessageUseCase = get(),
            // P-12 · duplicar la semana anterior del grupo
            duplicateGroupWeekUseCase = get(),
            // P-18 · pulso del grupo y retos colectivos
            getGroupPulseUseCase = get(),
            createGroupChallengeUseCase = get(),
            deleteGroupChallengeUseCase = get()
        )
    }

    // P-18 · pulso del grupo para el cliente
    factory { (groupId: String) ->
        GroupPulseViewModel(
            groupId = groupId,
            getGroupPulseUseCase = get()
        )
    }

    // StatsViewModel - single definition that handles both cases (with or without clientId)
    factory<StatsViewModel> { params ->
        val clientId = params.values.getOrNull(0) as? String
        StatsViewModel(
            getCurrentUserUseCase = get(),
            getStatsOverviewUseCase = get(),
            getUserByIdUseCase = get(),
            oppositionRepository = get(),
            getTestGoalsUseCase = get(),
            setTestGoalUseCase = get(),
            deleteTestGoalUseCase = get(),
            clientId = clientId
        )
    }

    // Template management ViewModels
    viewModelOf(::TemplateListViewModel)

    factory { (templateId: String) ->
        AssignTemplateViewModel(
            templateId = templateId,
            getCurrentUserUseCase = get(),
            getTemplateByIdUseCase = get(),
            getTrainerClientsUseCase = get(),
            getMyGroupsUseCase = get(),
            assignTemplateUseCase = get(),
            // P-12 · repetición por semanas
            assignTemplateForWeeksUseCase = get()
        )
    }

    // RecordResultViewModel with parameters
    factory { (physicalTestId: String, testName: String, testUnit: TestUnit, trainingId: String?) ->
        RecordResultViewModel(
            recordTestResultUseCase = get(),
            getCurrentUserUseCase = get(),
            getHistoricalResultsUseCase = get(),
            getTestGoalsUseCase = get(),
            physicalTestId = physicalTestId,
            testName = testName,
            testUnit = testUnit,
            trainingId = trainingId
        )
    }

    // TrainingHistoryViewModel — TRAINER view of a specific client's training history
    factory { (clientId: String) ->
        TrainingHistoryViewModel(
            clientId = clientId,
            trainingRepository = get(),
            groupRepository = get()
        )
    }

    // ResultHistoryViewModel — paginated test result history (clientId nullable = current user)
    factory<ResultHistoryViewModel> { params ->
        val clientId = params.values.getOrNull(0) as? String
        ResultHistoryViewModel(
            clientId = clientId,
            getCurrentUserUseCase = get(),
            testResultRepository = get(),
            oppositionRepository = get(),
            getCommentsForResultUseCase = get(),
            addResultCommentUseCase = get()
        )
    }

    // MonthlyCalendarViewModel — full-screen monthly grid for CLIENT
    factory { (year: Int, month: Int) ->
        MonthlyCalendarViewModel(
            initialYear = year,
            initialMonth = month,
            getCurrentUserUseCase = get(),
            getMyTrainingsBasicUseCase = get()
        )
    }

    // TrainerMonthlyCalendarViewModel — full-screen monthly grid for TRAINER
    factory { (year: Int, month: Int) ->
        TrainerMonthlyCalendarViewModel(
            initialYear = year,
            initialMonth = month,
            getCurrentUserUseCase = get(),
            getTrainerClientsUseCase = get(),
            trainingRepository = get()
        )
    }

    // CreateNoteViewModel — creates a NOTE-type training entry
    factory<CreateNoteViewModel> { params ->
        val selectedDate = params.values.getOrNull(0) as? String
        CreateNoteViewModel(
            selectedDateStr = selectedDate,
            getCurrentUserUseCase = get(),
            createTrainingUseCase = get()
        )
    }

    // NoteDetailViewModel — views / edits an existing NOTE-type training entry
    factory { (trainingId: String) ->
        NoteDetailViewModel(
            trainingId = trainingId,
            getTrainingDetailUseCase = get(),
            updateTrainingUseCase = get(),
            deleteTrainingUseCase = get()
        )
    }
}

val appModules = listOf(
    dataModule,
    domainModule,
    presentationModule,
    simulationModule,
    callsModule
)