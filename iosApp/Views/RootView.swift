//
//  RootView.swift
//  SECT iOS
//

import SwiftUI
import shared

struct RootView: View {
    @EnvironmentObject var router: AppRouter
    @EnvironmentObject var koinInitializer: KoinInitializer
    @EnvironmentObject var alertManager: AlertManager
    @StateObject var authViewModel: AuthViewModelWrapper = AuthViewModelWrapper()
    
    var body: some View {
        Group {
            switch authViewModel.uiState {
            case .authenticating:
                SplashScreen(
                    authState: .authenticating,
                    onNavigateToLogin: { router.navigate(to: .login) },
                    onNavigateToDashboard: { router.popToRoot() },
                    onNavigateToWebRedirect: { router.navigate(to: .webRedirect(userName: "", role: "")) }
                )
                
            case .unauthenticated:
                LoginView(viewModel: authViewModel)
                
            case .authenticated:
                MainTabView()
                    .environmentObject(router)
                
            case .redirectToWeb:
                WebRedirectView(
                    userName: authViewModel.uiState.user?.displayName ?? "",
                    role: authViewModel.uiState.user?.role.backendValue ?? "",
                    onBackToLogin: {
                        authViewModel.logout()
                        router.popToRoot()
                    }
                )
                
            case .requiresPasswordChange(let user, let session):
                PasswordChangeView(
                    user: authViewModel.uiState.user!,
                    session: authViewModel.authSession!,
                    onComplete: { router.popToRoot() }
                )
                
            case .requiresBiometricSetup:
                BiometricSetupView(onComplete: { router.popToRoot() })
                
            case .error(let message):
                LoginView(viewModel: AuthViewModelWrapper())
            }
        }
        .alertManager(alertManager)
        .onAppear {
            // Initialize Koin if needed
            _ = koinInitializer.koin
        }
    }
}

// MARK: - Main Tab View

struct MainTabView: View {
    @EnvironmentObject var router: AppRouter
    @StateObject var authViewModel: AuthViewModelWrapper = AuthViewModelWrapper()
    
    @State private var selectedTabIndex = 0
    
    var body: some View {
        let role = router.currentUserRole ?? .etudiant
        let tabs = router.tabItems(for: role)
        
        ZStack(alignment: .bottom) {
            TabView(selection: $selectedTabIndex) {
                ForEach(Array(tabs.enumerated()), id: \.element) { index, tab in
                    tabView(for: tab)
                        .tag(tab)
                }
            }
            
            if router.showTabBar {
                CustomTabBar(
                    tabs: tabs,
                    selectedIndex: $selectedTabIndex,
                    onTabChange: { newIndex in
                        let newTab = tabs[newIndex]
                        router.selectedTab = tabs[newIndex]
                    }
                )
                .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
        .animation(.spring(response: 0.3, dampingFraction: 0.7), value: router.showTabBar)
        .onChange(of: selectedTabIndex) { newIndex in
            let newTab = tabs[newIndex]
            router.navigate(to: newTab)
        }
        .onAppear {
            // Set initial tab based on current route
            if let currentRoute = router.selectedTab,
               let index = tabs.firstIndex(of: currentRoute) {
                selectedTabIndex = index
            }
        }
    }
    
    @ViewBuilder
    private func tabView(for route: AppRoute) -> some View {
        switch route {
        case .dashboard(let role):
            if role == .enseignant {
                TeacherDashboardView(viewModel: DashboardViewModelWrapper())
            } else {
                StudentDashboardView(viewModel: DashboardViewModelWrapper())
            }
        case .travail:
            TravailView()
        case .examPrep:
            ExamPrepHomeView()
        case .resultats:
            ResultatsView()
        case .messagerie:
            MessagerieView()
        case .corrections:
            CorrectionsView()
        default:
            Text("Unknown tab")
        }
    }
}

// MARK: - Custom Tab Bar

struct CustomTabBar: View {
    let tabs: [AppRoute]
    @Binding var selectedIndex: Int
    let onTabChange: (Int) -> Void
    
    @Environment(\.colorScheme) var colorScheme
    
    var body: some View {
        VStack(spacing: 0) {
            // Kente divider
            KenteDivider(pattern: .stripes)
            
            HStack(spacing: 0) {
                ForEach(Array(tabs.enumerated()), id: \.element) { index, tab in
                    let isSelected = selectedIndex == index
                    
                    Button(action: {
                        withAnimation(.spring(response: 0.3, dampingFraction: 0.7)) {
                            selectedIndex = index
                            onTabChange(index)
                        }
                    }) {
                        VStack(spacing: 4) {
                            ZStack {
                                Image(systemName: iconForTab(route))
                                    .font(.system(size: 24, weight: .medium))
                                    .foregroundColor(isSelected ? .sectPrimary : .sectOnSurfaceVariant)
                                    .scaleEffect(isSelected ? 1.15 : 1.0)
                                    .animation(.spring(response: 0.3, dampingFraction: 0.7), value: isSelected)
                                
                                // Badge
                                if badgeCount(for: route) > 0 {
                                    Text("\(min(badgeCount, 99))")
                                        .font(.caption2.bold())
                                        .foregroundColor(.white)
                                        .padding(.horizontal, 6)
                                        .padding(.vertical, 1)
                                        .background(Color.sectError)
                                        .clipShape(Capsule())
                                        .offset(x: 12, y: -12)
                                }
                            }
                            .frame(height: 28)
                        
                        Text(labelForTab(route))
                            .font(.caption2.weight(isSelected ? .semibold : .regular))
                            .foregroundColor(isSelected ? .sectPrimary : .sectOnSurfaceVariant)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 8)
                    .contentShape(Rectangle())
                }
            }
            .padding(.horizontal, 8)
            .padding(.top, 8)
            .padding(.bottom, 16)
            .background(
                Color.sectSurface
                    .shadow(color: .black.opacity(0.1), radius: 8, x: 0, y: -4)
            )
        }
    }
    
    private func labelForTab(_ route: AppRoute) -> String {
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
    
    private func iconForTab(_ route: AppRoute) -> String {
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
    
    private func badgeCount(for route: AppRoute) -> Int {
        // TODO: Connect to ViewModels
        return 0
    }
}