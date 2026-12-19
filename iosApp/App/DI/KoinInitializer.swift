//
//  KoinInitializer.swift
//  SECT iOS
//

import Foundation
import shared
import Koin
import Combine

@MainActor
final class KoinInitializer: ObservableObject {
    let koin: Koin
    private var cancellables = Set<AnyCancellable>()
    
    init() {
        print("🚀 Initializing Koin for iOS...")
        
        // Initialize Koin with all modules
        self.koin = KoinKt.doInitKoin(
            platformModule: PlatformModule(),
            networkModule: NetworkModule(),
            dataModule: DataModule(),
            domainModule: DomainModule(),
            presentationModule: PresentationModule()
        )
        
        // Observe Koin status
        observeKoinStatus()
        
        print("✅ Koin initialized successfully for iOS")
    }
    
    private func observeKoinStatus() {
        // Koin doesn't have built-in status observation, but we can monitor
        // the koin instance for any issues
    }
    
    func stop() {
        koin.stop()
        cancellables.forEach { $0.cancel() }
        print("🛑 Koin stopped")
    }
    
    deinit {
        stop()
    }
}

// MARK: - Platform Module (iOS-specific implementations)

struct PlatformModule {
    static func module() -> Module {
        return module {
            // Biometric Authentication
            single { BiometricAuth() as BiometricAuth }
            
            // Secure Token Storage (Keychain)
            single { TokenCache() as TokenCache }
            
            // Push Notifications
            single { PushNotifications.shared as PushNotificationProvider }
            
            // Haptics
            single { Haptics.shared as HapticsProvider }
            
            // Secure Storage (Keychain wrapper)
            single { KeychainStorage() as SecureStorage }
            
            // Device Info
            single { DeviceInfo() as DeviceInfoProvider }
            
            // File System Access
            single { FileSystemAccess() as FileSystemProvider }
            
            // Share Sheet
            single { ShareProvider() as ShareProvider }
        }
    }
}

// MARK: - Network Module

struct NetworkModule {
    static func module() -> Module {
        return module {
            single { HttpClientConfig.prod as HttpClientConfig }
            
            // HttpClient with interceptors
            single { HttpClientFactory.create(config: get(), tokenProvider: get(), dispatcher: get()) as HttpClient }
            
            // Token Provider (bridges to TokenCache)
            single { IosTokenProvider(tokenCache: get()) as TokenProvider }
            
            // Real-time Manager
            single { RealtimeManager(
                config: get(),
                tokenProvider: { get() as TokenProvider }.getAccessToken() },
                dispatcher: get()
            ) as RealtimeManager }
            
            // API Services
            single { AuthApi(client: get()) as AuthApi }
            single { UserApi(client: get()) as UserApi }
            single { EpreuveApi(client: get()) as EpreuveApi }
            single { SessionApi(client: get()) as SessionApi }
            single { MessagerieApi(client: get()) as MessagerieApi }
            single { StatsApi(client: get()) as StatsApi }
            single { ResultatsApi(client: get()) as ResultatsApi }
            single { DevoirApi(client: get()) as DevoirApi }
            single { CorrectionApi(client: get()) as CorrectionApi }
            single { ExamPrepApi(client: get()) as ExamPrepApi }
            single { PushApi(client: get()) as PushApi }
        }
    }
}

// MARK: - Data Module

struct DataModule {
    static func module() -> Module {
        return module {
            // Token Cache
            single { get() as TokenCache }
            
            // Repositories
            single { AuthRepositoryImpl(
                authApi: get(),
                tokenCache: get()
            ) as AuthRepository }
            
            single { ExamPrepRepositoryImpl(
                examPrepApi: get(),
                tokenCache: get()
            ) as ExamPrepRepository }
            
            single { MessagerieRepositoryImpl(
                messagerieApi: get(),
                tokenCache: get()
            ) as MessagerieRepository }
            
            single { SECTRepositoryImpl(
                authApi: get(),
                userApi: get(),
                epreuveApi: get(),
                sessionApi: get(),
                messagerieApi: get(),
                statsApi: get(),
                resultatsApi: get(),
                devoirApi: get(),
                correctionApi: get(),
                tokenCache: get()
            ) as SECTRepositoryInterface }
        }
    }
}

// MARK: - Domain Module

struct DomainModule {
    static func module() -> Module {
        return module {
            // Auth UseCases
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
            
            // Dashboard UseCases
            single<GetStatsEtudiantUseCase> { GetStatsEtudiantUseCase(get<SECTRepositoryInterface>()) }
            single<GetStatsEnseignantUseCase> { GetStatsEnseignantUseCase(get<SECTRepositoryInterface>()) }
            
            // Epreuves UseCases
            single<ListEpreuvesUseCase> { ListEpreuvesUseCase(get<SECTRepositoryInterface>()) }
            single<GetEpreuveUseCase> { GetEpreuveUseCase(get<SECTRepositoryInterface>()) }
            single<CreateEpreuveUseCase> { CreateEpreuveUseCase(get<SECTRepositoryInterface>()) }
            single<UpdateEpreuveUseCase> { UpdateEpreuveUseCase(get<SECTRepositoryInterface>()) }
            single<DeleteEpreuveUseCase> { DeleteEpreuveUseCase(get<SECTRepositoryInterface>()) }
            
            // Devoirs UseCases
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
            
            // ExamPrep UseCases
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
            
            // Messagerie UseCases
            single<ListConversationsUseCase> { ListConversationsUseCase(get<MessagerieRepository>()) }
            single<GetConversationUseCase> { GetConversationUseCase(get<MessagerieRepository>()) }
            single<ListMessagesUseCase> { ListMessagesUseCase(get<MessagerieRepository>()) }
            single<SendMessageUseCase> { SendMessageUseCase(get<MessagerieRepository>()) }
            single<EditMessageUseCase> { EditMessageUseCase(get<MessagerieRepository>()) }
            single<DeleteMessageUseCase> { DeleteMessageUseCase(get<MessagerieRepository>()) }
            single<SignalMessageUseCase> { SignalMessageUseCase(get<MessagerieRepository>()) }
            single<ToggleReactionUseCase> { ToggleReactionUseCase(get<MessagerieRepository>()) }
            single<MarkAsReadUseCase> { MarkAsReadUseCase(get<MessagerieRepository>()) }
            single<SetMutedUseCase> { SetMutedUseCase(get<MessagerieRepository>()) }
            single<CreateDirectConversationUseCase> { CreateDirectConversationUseCase(get<MessagerieRepository>()) }
            single<GetOrCreateIAPrivateConversationUseCase> { GetOrCreateIAPrivateConversationUseCase(get<MessagerieRepository>()) }
            single<LeaveConversationUseCase> { LeaveConversationUseCase(get<MessagerieRepository>()) }
            single<ClearConversationUseCase> { ClearConversationUseCase(get<MessagerieRepository>()) }
            single<HideMessagesUseCase> { HideMessagesUseCase(get<MessagerieRepository>()) }
            
            // Passation UseCases
            single<StartSessionUseCase> { StartSessionUseCase(get<SECTRepositoryInterface>()) }
            single<SubmitSessionUseCase> { SubmitSessionUseCase(get<SECTRepositoryInterface>()) }
            single<SaveReponseUseCase> { SaveReponseUseCase(get<SECTRepositoryInterface>()) }
            single<SendCaptureUseCase> { SendCaptureUseCase(get<SECTRepositoryInterface>()) }
            single<SendIdentityPhotoUseCase> { SendIdentityPhotoUseCase(get<SECTRepositoryInterface>()) }
            single<GetCurrentSessionUseCase> { GetCurrentSessionUseCase(get<SECTRepositoryInterface>()) }
            single<GetSurveillanceEventsUseCase> { GetSurveillanceEventsUseCase(get<SECTRepositoryInterface>()) }
            
            // Corrections UseCases
            single<GetSessionsACorrigerUseCase> { GetSessionsACorrigerUseCase(get<SECTRepositoryInterface>()) }
            single<SaveGradeUseCase> { SaveGradeUseCase(get<SECTRepositoryInterface>()) }
            single<FinalizeCorrectionUseCase> { FinalizeCorrectionUseCase(get<SECTRepositoryInterface>()) }
            single<RetournerCorrectionUseCase> { RetournerCorrectionUseCase(get<SECTRepositoryInterface>()) }
            
            // Profile UseCases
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
    }
}

// MARK: - Presentation Module

struct PresentationModule {
    static func module() -> Module {
        return module {
            // Auth
            viewModel { AuthViewModel(
                loginUseCase = get(),
                refreshTokenUseCase = get(),
                logoutUseCase = get(),
                getCurrentUserUseCase = get(),
                biometricAuthUseCase = get(),
                requestPasswordResetUseCase = get(),
                confirmPasswordResetUseCase = get(),
                changePasswordUseCase = get(),
                restoreSessionUseCase = get()
            ) }
            
            // Dashboard
            viewModel { DashboardViewModel(
                getCurrentUserUseCase = get(),
                getStatsEtudiantUseCase = get(),
                getStatsEnseignantUseCase = get()
            ) }
            
            // Travail
            viewModel { TravailViewModel(
                listEpreuvesUseCase = get(),
                listDevoirsUseCase = get(),
                createEpreuveUseCase = get(),
                createDevoirUseCase = get()
            ) }
            
            // ExamPrep Consolidated
            viewModel { ExamPrepConsolidatedViewModel(
                getAujourdhuiDashboardUseCase = get(),
                startReviewSessionUseCase = get(),
                submitReviewAnswerUseCase = get(),
                getCoursDashboardUseCase = get(),
                generateFlashcardsUseCase = get(),
                getFlashcardsUseCase = get(),
                getProgressionDashboardUseCase = get(),
                exportProgressionPdfUseCase = get(),
                startPracticeSessionUseCase = get(),
                submitPracticeAnswerUseCase = get(),
                askQuestionUseCase = get(),
                createStudySessionUseCase = get(),
                getStudySessionsUseCase = get(),
                generateAudioUseCase = get(),
                getAudioListUseCase = get(),
                createHelpThreadUseCase = get(),
                getHelpThreadsUseCase = get(),
                getOutilsDashboardUseCase = get()
            ) }
            
            // Messagerie
            viewModel { MessagerieViewModel(
                listConversationsUseCase = get(),
                getConversationUseCase = get(),
                listMessagesUseCase = get(),
                sendMessageUseCase = get(),
                editMessageUseCase = get(),
                deleteMessageUseCase = get(),
                signalMessageUseCase = get(),
                toggleReactionUseCase = get(),
                markAsReadUseCase = get(),
                setMutedUseCase = get(),
                createDirectConversationUseCase = get(),
                getOrCreateIAPrivateConversationUseCase = get(),
                leaveConversationUseCase = get(),
                clearConversationUseCase = get(),
                hideMessagesUseCase = get(),
                realtimeManager = get()
            ) }
            
            // Passation
            viewModel { PassationViewModel(
                startSessionUseCase = get(),
                submitSessionUseCase = get(),
                saveReponseUseCase = get(),
                sendCaptureUseCase = get(),
                sendIdentityPhotoUseCase = get(),
                getSurveillanceEventsUseCase = get(),
                realtimeManager = get()
            ) }
            
            // Corrections
            viewModel { CorrectionsViewModel(
                getSessionsACorrigerUseCase = get(),
                saveGradeUseCase = get(),
                finalizeCorrectionUseCase = get(),
                retournerCorrectionUseCase = get()
            ) }
            
            viewModel { CorrectionDetailViewModel(
                saveGradeUseCase = get(),
                finalizeCorrectionUseCase = get(),
                retournerCorrectionUseCase = get(),
                aiGradeSoumissionUseCase = get()
            ) }
            
            // Profile
            viewModel { ProfileViewModel(
                // Profil
                getCurrentUserUseCase = get(),
                updateProfileUseCase = get(),
                changePasswordUseCase = get(),
                uploadAvatarUseCase = get(),
                // Notifications
                getNotificationPreferencesUseCase = get(),
                updateNotificationPreferencesUseCase = get(),
                // Sécurité
                getSecuritySettingsUseCase = get(),
                updateSecuritySettingsUseCase = get(),
                getActiveSessionsUseCase = get(),
                revokeSessionUseCase = get(),
                revokeAllSessionsUseCase = get(),
                getLoginHistoryUseCase = get(),
                // Abonnements
                getSubscriptionUseCase = get(),
                getSubscriptionStatusUseCase = get(),
                getPlansUseCase = get(),
                createSubscriptionUseCase = get(),
                cancelSubscriptionUseCase = get(),
                downgradeSubscriptionUseCase = get(),
                renewSubscriptionUseCase = get(),
                initiatePaymentUseCase = get(),
                getInvoicesUseCase = get(),
                downloadInvoiceUseCase = get(),
                getSubscriptionStatusUseCase = get(),
                // Apparence
                getAppearanceSettingsUseCase = get(),
                updateAppearanceSettingsUseCase = get()
            ) }
        }
    }
}