//
//  AppRouter.swift
//  SECT iOS
//

import SwiftUI
import Combine
import shared

// MARK: - Route Enum

enum AppRoute: Hashable {
    // Auth
    case splash
    case login
    case passwordResetRequest
    case passwordResetConfirm(token: String)
    case biometricSetup
    case webRedirect(userName: String, role: String)
    
    // Main tabs
    case dashboard(role: UserRole)
    case travail
    case examPrep
    case resultats
    case messagerie
    case corrections
    
    // Secondary
    case epreuveDetail(epreuveId: String)
    case passation(epreuveId: String)
    case results(epreuveId: String)
    case conversation(conversationId: String)
    case correctionDetail(sessionId: String)
    case devoirDetail(devoirId: String)
    case resultatDetail(epreuveId: String)
    case profile
    
    // Settings
    case settingsSecurity
    case settingsNotifications
    case settingsSubscription
    case settingsInvoices
    case settingsAppearance
    case settingsAccount
    
    // Creation
    case epreuveCreate
    case devoirCreate
    
    // ExamPrep nested
    case examPrepDocuments
    case examPrepReader(documentId: String)
    case examPrepReview
    case examPrepPractice
    case examPrepProgress
    case examPrepQA
    case examPrepFlashcards
    case examPrepAudio(documentId: String)
    case examPrepPlanning
    case examPrepHelp
    
    // User Role for navigation
    enum UserRole: String, CaseIterable {
        case etudiant = "ETUDIANT"
        case enseignant = "ENSEIGNANT"
        case responsable = "RESPONSABLE"
        case admin = "ADMIN"
    }
}

// MARK: - App Router

@MainActor
final class AppRouter: ObservableObject {
    @Published var path = NavigationPath()
    @Published var selectedTab: AppRoute = .splash
    @Published var showTabBar = true
    
    private var authState: AuthUiState = .unauthenticated()
    
    // Deep link handling
    func handleDeepLink(_ url: URL) {
        guard let route = DeepLinkHandler.parse(url) else { return }
        navigate(to: route)
    }
    
    // Navigation methods
    func navigate(to route: AppRoute) {
        switch route {
        case .splash, .login, .passwordResetRequest, .passwordResetConfirm, .biometricSetup, .webRedirect:
            // Auth routes - reset stack
            path = NavigationPath()
            selectedTab = route
            showTabBar = false
            
        case .dashboard, .travail, .examPrep, .resultats, .messagerie, .corrections:
            // Main tabs
            path = NavigationPath()
            selectedTab = route
            showTabBar = true
            
        case .epreuveDetail, .passation, .results, .conversation, .correctionDetail, .devoirDetail, .resultatDetail, .profile:
            // Push to stack
            path.append(route)
            showTabBar = false
            
        case .settingsSecurity, .settingsNotifications, .settingsSubscription, .settingsInvoices, .settingsAppearance, .settingsAccount:
            // Settings - push
            path.append(route)
            showTabBar = false
            
        case .epreuveCreate, .devoirCreate:
            // Creation modals - push
            path.append(route)
            showTabBar = false
            
        case .examPrepDocuments, .examPrepReader, .examPrepReview, .examPrepPractice, .examPrepProgress, .examPrepQA, .examPrepFlashcards, .examPrepAudio, .examPrepPlanning, .examPrepHelp:
            // ExamPrep nested
            path.append(route)
            showTabBar = false
        }
    }
    
    func pop() {
        if !path.isEmpty {
            path.removeLast()
        }
    }
    
    func popToRoot() {
        path = NavigationPath()
    }
    
    func popToTab(_ tab: AppRoute) {
        path = NavigationPath()
        selectedTab = tab
        showTabBar = true
    }
    
    // Tab bar items for current role
    func tabItems(for role: UserRole) -> [AppRoute] {
        switch role {
        case .etudiant:
            return [.dashboard(role: .etudiant), .travail, .examPrep, .resultats, .messagerie]
        case .enseignant:
            return [.dashboard(role: .enseignant), .travail, .corrections, .messagerie]
        case .responsable:
            return [.dashboard(role: .responsable), .travail, .messagerie]
        case .admin:
            return [.dashboard(role: .admin), .messagerie]
        }
    }
    
    func tabLabel(for route: AppRoute) -> String {
        switch route {
        case .dashboard: return "Accueil"
        case .travail: return "Travail"
        case .examPrep: return "Prépa"
        case .resultats: return "Résultats"
        case .messagerie: return "Messages"
        case .corrections: return "Corrections"
        default: return ""
        }
    }
    
    func tabIcon(for route: AppRoute) -> String {
        switch route {
        case .dashboard: return "house.fill"
        case .travail: return "briefcase.fill"
        case .examPrep: return "book.fill"
        case .resultats: return "chart.bar.fill"
        case .messagerie: return "message.fill"
        case .corrections: return "checkmark.seal.fill"
        default: return "circle"
        }
    }
    
    // Badge counts (to be connected to ViewModels)
    func badgeCount(for route: AppRoute) -> Int {
        // TODO: Connect to actual ViewModels
        return 0
    }
}

// MARK: - Deep Link Handler

struct DeepLinkHandler {
    static func parse(_ url: URL) -> AppRoute? {
        let urlString = url.absoluteString
        
        // sect:// scheme
        if urlString.hasPrefix("sect://") {
            let path = String(urlString.dropFirst("sect://".count))
            return parsePath(path)
        }
        
        // https://sect-app.vercel.app/ or https://sect.ftci.fr/
        if urlString.hasPrefix("https://sect-app.vercel.app/") || urlString.hasPrefix("https://sect.ftci.fr/") {
            let path = urlString
                .replacingOccurrences(of: "https://sect-app.vercel.app/", with: "")
                .replacingOccurrences(of: "https://sect.ftci.fr/", with: "")
            return parsePath(path)
        }
        
        return nil
    }
    
    private static func parsePath(_ path: String) -> AppRoute? {
        let components = path.split(separator: "/").map(String.init)
        guard !components.isEmpty else { return nil }
        
        switch components[0] {
        case "epreuves":
            if components.count > 1 {
                return .epreuveDetail(epreuveId: components[1])
            }
        case "passation":
            if components.count > 1 {
                return .passation(epreuveId: components[1])
            }
        case "results":
            if components.count > 1 {
                return .results(epreuveId: components[1])
            }
        case "messagerie":
            if components.count > 1 {
                return .conversation(conversationId: components[1])
            }
        case "corrections":
            if components.count > 1 {
                return .correctionDetail(sessionId: components[1])
            }
        case "devoirs":
            if components.count > 1 {
                return .devoirDetail(devoirId: components[1])
            }
        case "resultats":
            if components.count > 1 {
                return .resultatDetail(epreuveId: components[1])
            }
        case "examprep":
            if components.count > 1 {
                switch components[1] {
                case "documents": return .examPrepDocuments
                case "reader" where components.count > 2: return .examPrepReader(documentId: components[2])
                case "review": return .examPrepReview
                case "practice": return .examPrepPractice
                case "progress": return .examPrepProgress
                case "qa": return .examPrepQA
                case "flashcards": return .examPrepFlashcards
                case "audio" where components.count > 2: return .examPrepAudio(documentId: components[2])
                case "planning": return .examPrepPlanning
                case "help": return .examPrepHelp
                default: break
                }
            }
        case "profile": return .profile
        case "settings":
            if components.count > 1 {
                switch components[1] {
                case "security": return .settingsSecurity
                case "notifications": return .settingsNotifications
                case "subscription": return .settingsSubscription
                case "invoices": return .settingsInvoices
                case "appearance": return .settingsAppearance
                case "account": return .settingsAccount
                default: break
                }
            }
        default: break
        }
        
        return nil
    }
}