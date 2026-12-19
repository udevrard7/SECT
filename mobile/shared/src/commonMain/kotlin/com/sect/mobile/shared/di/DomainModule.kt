package com.sect.mobile.shared.di

import com.sect.mobile.shared.core.UseCase
import com.sect.mobile.shared.domain.repository.AuthRepository
import com.sect.mobile.shared.domain.repository.ExamPrepRepository
import com.sect.mobile.shared.domain.repository.MessagerieRepository
import com.sect.mobile.shared.domain.repository.SECTRepositoryInterface
import com.sect.mobile.shared.domain.usecase.auth.*
import com.sect.mobile.shared.domain.usecase.correction.*
import com.sect.mobile.shared.domain.usecase.dashboard.*
import com.sect.mobile.shared.domain.usecase.devoir.*
import com.sect.mobile.shared.domain.usecase.epreuve.*
import com.sect.mobile.shared.domain.usecase.examprep.*
import com.sect.mobile.shared.domain.usecase.messagerie.*
import com.sect.mobile.shared.domain.usecase.passation.*
import com.sect.mobile.shared.domain.usecase.profile.*
import com.sect.mobile.shared.domain.usecase.travail.*
import org.koin.dsl.module

/**
 * Koin module for domain layer (UseCases).
 *
 * Chaque UseCase est un singleton stateless (pas d'état, thread-safe).
 * Injecte les Repositories (data layer).
 */
val domainModule = module {
    // ── Auth UseCases ──
    single<LoginUseCase> { LoginUseCase(get<AuthRepository>()) }
    single<RefreshTokenUseCase> { RefreshTokenUseCase(get<AuthRepository>()) }
    single<LogoutUseCase> { LogoutUseCase(get<AuthRepository>()) }
    single<GetCurrentUserUseCase> { GetCurrentUserUseCase(get<AuthRepository>()) }
    single<RestoreSessionUseCase> { RestoreSessionUseCase(get<AuthRepository>()) }
    single<RequestPasswordResetUseCase> { RequestPasswordResetUseCase(get<AuthRepository>()) }
    single<ConfirmPasswordResetUseCase> { ConfirmPasswordResetUseCase(get<AuthRepository>()) }
    single<ChangePasswordUseCase> { ChangePasswordUseCase(get<AuthRepository>()) }
    single<EnableBiometricUseCase> { EnableBiometricUseCase(get<AuthRepository>()) }
    single<DisableBiometricUseCase> { DisableBiometricUseCase(get<AuthRepository>()) }
    single<IsBiometricEnabledUseCase> { IsBiometricEnabledUseCase(get<AuthRepository>()) }

    // ── Dashboard UseCases ──
    single<GetStatsEtudiantUseCase> { GetStatsEtudiantUseCase(get<SECTRepositoryInterface>()) }
    single<GetStatsEnseignantUseCase> { GetStatsEnseignantUseCase(get<SECTRepositoryInterface>()) }

    // ── Épreuves UseCases ──
    single<ListEpreuvesUseCase> { ListEpreuvesUseCase(get<SECTRepositoryInterface>()) }
    single<GetEpreuveUseCase> { GetEpreuveUseCase(get<SECTRepositoryInterface>()) }
    single<CreateEpreuveUseCase> { CreateEpreuveUseCase(get<SECTRepositoryInterface>()) }
    single<UpdateEpreuveUseCase> { UpdateEpreuveUseCase(get<SECTRepositoryInterface>()) }
    single<DeleteEpreuveUseCase> { DeleteEpreuveUseCase(get<SECTRepositoryInterface>()) }

    // ── Devoirs UseCases ──
    single<ListDevoirsUseCase> { ListDevoirsUseCase(get<SECTRepositoryInterface>()) }
    single<GetDevoirUseCase> { GetDevoirUseCase(get<SECTRepositoryInterface>()) }
    single<CreateDevoirUseCase> { CreateDevoirUseCase(get<SECTRepositoryInterface>()) }
    single<UpdateDevoirUseCase> { UpdateDevoirUseCase(get<SECTRepositoryInterface>()) }
    single<DeleteDevoirUseCase> { DeleteDevoirUseCase(get<SECTRepositoryInterface>()) }
    single<GetPresignedUrlUseCase> { GetPresignedUrlUseCase(get<SECTRepositoryInterface>()) }
    single<SubmitDevoirUseCase> { SubmitDevoirUseCase(get<SECTRepositoryInterface>()) }
    single<ListSoumissionsUseCase> { ListSoumissionsUseCase(get<SECTRepositoryInterface>()) }
    single<NoterSoumissionUseCase> { NoterSoumissionUseCase(get<SECTRepositoryInterface>()) }
    single<AiGradeSoumissionUseCase> { AiGradeSoumissionUseCase(get<SECTRepositoryInterface>()) }

    // ── Travail (Épreuves + Devoirs) ViewModel ──
    single<ListEpreuvesUseCase> { ListEpreuvesUseCase(get<SECTRepositoryInterface>()) }
    single<GetEpreuveUseCase> { GetEpreuveUseCase(get<SECTRepositoryInterface>()) }
    single<CreateEpreuveUseCase> { CreateEpreuveUseCase(get<SECTRepositoryInterface>()) }
    single<UpdateEpreuveUseCase> { UpdateEpreuveUseCase(get<SECTRepositoryInterface>()) }
    single<DeleteEpreuveUseCase> { DeleteEpreuveUseCase(get<SECTRepositoryInterface>()) }
    single<ListDevoirsUseCase> { ListDevoirsUseCase(get<SECTRepositoryInterface>()) }
    single<GetDevoirUseCase> { GetDevoirUseCase(get<SECTRepositoryInterface>()) }
    single<CreateDevoirUseCase> { CreateDevoirUseCase(get<SECTRepositoryInterface>()) }
    single<UpdateDevoirUseCase> { UpdateDevoirUseCase(get<SECTRepositoryInterface>()) }
    single<DeleteDevoirUseCase> { DeleteDevoirUseCase(get<SECTRepositoryInterface>()) }

    // ── ExamPrep Consolidated UseCases ──
    single<GetAujourdhuiDashboardUseCase> { GetAujourdhuiDashboardUseCase(get<ExamPrepRepository>()) }
    single<StartReviewSessionUseCase> { StartReviewSessionUseCase(get<ExamPrepRepository>()) }
    single<SubmitReviewAnswerUseCase> { SubmitReviewAnswerUseCase(get<ExamPrepRepository>()) }
    single<GetCoursDashboardUseCase> { GetCoursDashboardUseCase(get<ExamPrepRepository>()) }
    single<GenerateFlashcardsUseCase> { GenerateFlashcardsUseCase(get<ExamPrepRepository>()) }
    single<GetFlashcardsUseCase> { GetFlashcardsUseCase(get<ExamPrepRepository>()) }
    single<GetProgressionDashboardUseCase> { GetProgressionDashboardUseCase(get<ExamPrepRepository>()) }
    single<ExportProgressionPdfUseCase> { ExportProgressionPdfUseCase(get<ExamPrepRepository>()) }
    single<StartPracticeSessionUseCase> { StartPracticeSessionUseCase(get<ExamPrepRepository>()) }
    single<SubmitPracticeAnswerUseCase> { SubmitPracticeAnswerUseCase(get<ExamPrepRepository>()) }
    single<AskQuestionUseCase> { AskQuestionUseCase(get<ExamPrepRepository>()) }
    single<CreateStudySessionUseCase> { CreateStudySessionUseCase(get<ExamPrepRepository>()) }
    single<GetStudySessionsUseCase> { GetStudySessionsUseCase(get<ExamPrepRepository>()) }
    single<GenerateAudioUseCase> { GenerateAudioUseCase(get<ExamPrepRepository>()) }
    single<GetAudioListUseCase> { GetAudioListUseCase(get<ExamPrepRepository>()) }
    single<CreateHelpThreadUseCase> { CreateHelpThreadUseCase(get<ExamPrepRepository>()) }
    single<GetHelpThreadsUseCase> { GetHelpThreadsUseCase(get<ExamPrepRepository>()) }
    single<GetOutilsDashboardUseCase> { GetOutilsDashboardUseCase(get<ExamPrepRepository>()) }

    // ── Messagerie UseCases ──
    single<ListConversationsUseCase> { ListConversationsUseCase(get<MessagerieRepository>()) }
    single<GetConversationUseCase> { GetConversationUseCase(get<MessagerieRepository>()) }
    single<ListMessagesUseCase> { ListMessagesUseCase(get<MessagerieRepository>()) }
    single<SendMessageUseCase> { SendMessageUseCase(get<MessagerieRepository>()) }
    single<MarkAsReadUseCase> { MarkAsReadUseCase(get<MessagerieRepository>()) }
    single<CreateDirectConversationUseCase> { CreateDirectConversationUseCase(get<MessagerieRepository>()) }
    single<EditMessageUseCase> { EditMessageUseCase(get<MessagerieRepository>()) }
    single<DeleteMessageUseCase> { DeleteMessageUseCase(get<MessagerieRepository>()) }
    single<SignalMessageUseCase> { SignalMessageUseCase(get<MessagerieRepository>()) }
    single<ToggleReactionUseCase> { ToggleReactionUseCase(get<MessagerieRepository>()) }
    single<GetOrCreateIAPrivateConversationUseCase> { GetOrCreateIAPrivateConversationUseCase(get<MessagerieRepository>()) }

    // ── Passation (Examen) UseCases ──
    single<StartSessionUseCase> { StartSessionUseCase(get<SECTRepositoryInterface>()) }
    single<SubmitSessionUseCase> { SubmitSessionUseCase(get<SECTRepositoryInterface>()) }
    single<SaveReponseUseCase> { SaveReponseUseCase(get<SECTRepositoryInterface>()) }
    single<SendCaptureUseCase> { SendCaptureUseCase(get<SECTRepositoryInterface>()) }
    single<SendIdentityPhotoUseCase> { SendIdentityPhotoUseCase(get<SECTRepositoryInterface>()) }
    single<GetCurrentSessionUseCase> { GetCurrentSessionUseCase(get<SECTRepositoryInterface>()) }
    single<GetSurveillanceEventsUseCase> { GetSurveillanceEventsUseCase(get<SECTRepositoryInterface>()) }

    // ── Corrections (Enseignant) UseCases ──
    single<GetSessionsACorrigerUseCase> { GetSessionsACorrigerUseCase(get<SECTRepositoryInterface>()) }
    single<SaveGradeUseCase> { SaveGradeUseCase(get<SECTRepositoryInterface>()) }
    single<FinalizeCorrectionUseCase> { FinalizeCorrectionUseCase(get<SECTRepositoryInterface>()) }
    single<RetournerCorrectionUseCase> { RetournerCorrectionUseCase(get<SECTRepositoryInterface>()) }

    // ── Profile UseCases ──
    single<GetCurrentUserUseCase> { GetCurrentUserUseCase(get<AuthRepository>()) }
    single<UpdateProfileUseCase> { UpdateProfileUseCase(get<SECTRepositoryInterface>()) }
    single<ChangePasswordUseCase> { ChangePasswordUseCase(get<AuthRepository>()) }
    single<UploadAvatarUseCase> { UploadAvatarUseCase(get<SECTRepositoryInterface>()) }
    single<GetNotificationPreferencesUseCase> { GetNotificationPreferencesUseCase(get<SECTRepositoryInterface>()) }
    single<UpdateNotificationPreferencesUseCase> { UpdateNotificationPreferencesUseCase(get<SECTRepositoryInterface>()) }
    single<GetSecuritySettingsUseCase> { GetSecuritySettingsUseCase(get<SECTRepositoryInterface>()) }
    single<UpdateSecuritySettingsUseCase> { UpdateSecuritySettingsUseCase(get<SECTRepositoryInterface>()) }
    single<GetActiveSessionsUseCase> { GetActiveSessionsUseCase(get<SECTRepositoryInterface>()) }
    single<RevokeSessionUseCase> { RevokeSessionUseCase(get<SECTRepositoryInterface>()) }
    single<RevokeAllSessionsUseCase> { RevokeAllSessionsUseCase(get<SECTRepositoryInterface>()) }
    single<GetLoginHistoryUseCase> { GetLoginHistoryUseCase(get<SECTRepositoryInterface>()) }
    single<GetSubscriptionUseCase> { GetSubscriptionUseCase(get<SECTRepositoryInterface>()) }
    single<GetSubscriptionStatusUseCase> { GetSubscriptionStatusUseCase(get<SECTRepositoryInterface>()) }
    single<GetPlansUseCase> { GetPlansUseCase(get<SECTRepositoryInterface>()) }
    single<CreateSubscriptionUseCase> { CreateSubscriptionUseCase(get<SECTRepositoryInterface>()) }
    single<CancelSubscriptionUseCase> { CancelSubscriptionUseCase(get<SECTRepositoryInterface>()) }
    single<DowngradeSubscriptionUseCase> { DowngradeSubscriptionUseCase(get<SECTRepositoryInterface>()) }
    single<RenewSubscriptionUseCase> { RenewSubscriptionUseCase(get<SECTRepositoryInterface>()) }
    single<InitiatePaymentUseCase> { InitiatePaymentUseCase(get<SECTRepositoryInterface>()) }
    single<GetInvoicesUseCase> { GetInvoicesUseCase(get<SECTRepositoryInterface>()) }
    single<DownloadInvoiceUseCase> { DownloadInvoiceUseCase(get<SECTRepositoryInterface>()) }
    single<GetSubscriptionStatusUseCase> { GetSubscriptionStatusUseCase(get<SECTRepositoryInterface>()) }
    single<GetAppearanceSettingsUseCase> { GetAppearanceSettingsUseCase(get<SECTRepositoryInterface>()) }
    single<UpdateAppearanceSettingsUseCase> { UpdateAppearanceSettingsUseCase(get<SECTRepositoryInterface>()) }
}