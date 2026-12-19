package com.sect.mobile.shared.di

import com.sect.mobile.shared.domain.repository.examprep.ExamPrepRepository
import com.sect.mobile.shared.domain.usecase.auth.*
import com.sect.mobile.shared.domain.usecase.devoir.*
import com.sect.mobile.shared.domain.usecase.epreuve.*
import com.sect.mobile.shared.domain.usecase.examprep.*
import com.sect.mobile.shared.presentation.auth.AuthViewModel
import com.sect.mobile.shared.presentation.base.BaseViewModel
import com.sect.mobile.shared.presentation.dashboard.DashboardViewModel
import com.sect.mobile.shared.presentation.examprep.ExamPrepConsolidatedViewModel
import com.sect.mobile.shared.presentation.messagerie.MessagerieViewModel
import com.sect.mobile.shared.presentation.correction.CorrectionDetailViewModel
import com.sect.mobile.shared.presentation.passation.PassationViewModel
import com.sect.mobile.shared.presentation.profile.ProfileViewModel
import com.sect.mobile.shared.presentation.travail.TravailViewModel
import org.koin.dsl.module

/**
 * Koin module for presentation layer (ViewModels).
 *
 * Tous les ViewModels sont en `commonMain` (Kotlin pur, StateFlow)
 * et consommés par Android (koinViewModel) et iOS (Koin inject + ObservableObject wrapper).
 */
val presentationModule = module {
    // ── Auth ──
    viewModel { AuthViewModel(
        loginUseCase = get(),
        refreshTokenUseCase = get(),
        logoutUseCase = get(),
        getCurrentUserUseCase = get(),
        biometricAuthUseCase = get(),
        requestPasswordResetUseCase = get(),
        confirmPasswordResetUseCase = get(),
        changePasswordUseCase = get(),
        restoreSessionUseCase = get(),
    ) }

    // ── Dashboard ──
    viewModel { DashboardViewModel(
        getCurrentUserUseCase = get(),
        getStatsEtudiantUseCase = get(),
        getStatsEnseignantUseCase = get(),
    ) }

    // ── Travail (Épreuves + Devoirs) ──
    viewModel { TravailViewModel(
        listEpreuvesUseCase = get(),
        listDevoirsUseCase = get(),
        createEpreuveUseCase = get(),
        createDevoirUseCase = get(),
    ) }

    // ── ExamPrep Consolidated ──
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
        getOutilsDashboardUseCase = get(),
    ) }

    // ── Messagerie ──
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
        realtimeManager = get(),
    ) }

    // ── Passation (Examen) ──
    viewModel { PassationViewModel(
        startSessionUseCase = get(),
        submitSessionUseCase = get(),
        saveReponseUseCase = get(),
        sendCaptureUseCase = get(),
        sendIdentityPhotoUseCase = get(),
        getSurveillanceEventsUseCase = get(),
        realtimeManager = get(),
    ) }

    // ── Corrections (Enseignant) ──
    viewModel { com.sect.mobile.shared.presentation.correction.CorrectionsViewModel(
        getSessionsACorrigerUseCase = get(),
        saveGradeUseCase = get(),
        finalizeCorrectionUseCase = get(),
        retournerCorrectionUseCase = get(),
    ) }

    viewModel { CorrectionDetailViewModel(
        saveGradeUseCase = get(),
        finalizeCorrectionUseCase = get(),
        retournerCorrectionUseCase = get(),
        aiGradeSoumissionUseCase = get(),
    ) }

    // ── Profil / Settings ──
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
        updateAppearanceSettingsUseCase = get(),
    ) }
}