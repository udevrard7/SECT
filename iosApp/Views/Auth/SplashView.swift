//
//  SplashView.swift
//  SECT iOS
//

import SwiftUI
import shared

struct SplashView: View {
    let authState: AuthUiState
    let onNavigateToLogin: () -> Unit
    let onNavigateToDashboard: () -> Unit
    let onNavigateToWebRedirect: () -> Unit
    
    @State private var logoScale: CGFloat = 0.5
    @State private var logoOpacity: Double = 0
    @State private var textOpacity: Double = 0
    
    var body: some View {
        ZStack {
            Color.sectBackground.ignoresSafeArea()
            
            VStack(spacing: 24) {
                // Animated logo
                Image("sect-logo")
                    .resizable()
                    .frame(width: 140, height: 140)
                    .foregroundColor(.sectPrimary)
                    .scaleEffect(logoScale)
                    .opacity(logoOpacity)
                    .animation(.spring(response: 0.6, dampingFraction: 0.6).delay(0.2), value: logoScale)
                
                Text("SECT")
                    .font(.system(size: 36, weight: .bold))
                    .foregroundColor(.sectPrimary)
                    .opacity(textOpacity)
                    .animation(.easeIn(duration: 0.5).delay(0.5), value: textOpacity)
                
                Text("Système d'Évaluation Casse-Tête")
                    .font(.body)
                    .foregroundColor(.sectOnSurfaceVariant)
                    .opacity(textOpacity)
                    .animation(.easeIn(duration: 0.5).delay(0.6), value: textOpacity)
                
                KenteDivider(pattern: .diamonds)
                    .frame(width: 200, height: 3)
                    .opacity(textOpacity)
                    .animation(.easeIn(duration: 0.5).delay(0.7), value: textOpacity)
                
                // Loading indicator
                ProgressView()
                    .progressViewStyle(CircularProgressViewStyle(tint: .sectPrimary))
                    .scaleEffect(1.2)
                    .padding(.top, 40)
                    .opacity(textOpacity)
                    .animation(.easeIn(duration: 0.5).delay(1.0), value: textOpacity)
            }
            .onAppear {
                logoScale = 1.0
                logoOpacity = 1.0
                textOpacity = 1.0
                
                // Navigate based on auth state after animation
                DispatchQueue.main.asyncAfter(deadline: .now() + 2.0) {
                    navigateBasedOnAuthState()
                }
            }
        }
        .navigationBarHidden(true)
    }
    
    private func navigateBasedOnAuthState() {
        switch authState {
        case .authenticated:
            onNavigateToDashboard()
        case .redirectToWeb:
            onNavigateToWebRedirect()
        case .unauthenticated, .authenticating, .requiresBiometric, .requiresPasswordChange, .error:
            onNavigateToLogin()
        }
    }
}