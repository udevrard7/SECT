//
//  LoginView.swift
//  SECT iOS
//

import SwiftUI
import shared

struct LoginView: View {
    @StateObject var viewModel: AuthViewModelWrapper
    @EnvironmentObject var router: AppRouter
    @EnvironmentObject var alertManager: AlertManager
    
    @State private var identifier = ""
    @State private var password = ""
    @State private var rememberMe = false
    @State private var isPasswordVisible = false
    
    var body: some View {
        NavigationStack {
            ZStack {
                Color.sectBackground.ignoresSafeArea()
                
                // Background pattern
                VStack {
                    KenteDivider(pattern: .stripes)
                    Spacer()
                }
                
                VStack(spacing: 0) {
                    // Logo
                    VStack(spacing: 16) {
                        Image("sect-logo")
                            .resizable()
                            .frame(width: 120, height: 120)
                            .foregroundColor(.sectPrimary)
                        
                        Text("SECT")
                            .font(.system(size: 36, weight: .bold))
                            .foregroundColor(.sectPrimary)
                        
                        Text("Système d'Évaluation Casse-Tête")
                            .font(.subheadline)
                            .foregroundColor(.sectOnSurfaceVariant)
                    }
                    .padding(.top, 60)
                    
                    KenteDivider(pattern: .diamonds)
                        .frame(width: 200, height: 3)
                        .padding(.vertical, 24)
                    
                    // Form
                    VStack(spacing: 20) {
                        SectTextField(
                            title: "Email ou matricule",
                            text: $identifier,
                            placeholder: "vous@exemple.com ou MAT123",
                            leadingIcon: Image(systemName: "person.fill"),
                            keyboardType: .emailAddress,
                            autocapitalization: .none
                        )
                        
                        SectTextField(
                            title: "Mot de passe",
                            text: $password,
                            placeholder: "••••••••",
                            leadingIcon: Image(systemName: "lock.fill"),
                            trailingIcon: Image(systemName: isPasswordVisible ? "eye.slash.fill" : "eye.fill")
                                .onTapGesture { isPasswordVisible.toggle() },
                            isSecure: !isPasswordVisible,
                            isPassword: true
                        )
                        
                        HStack {
                            Toggle("Se souvenir de moi", isOn: $rememberMe)
                                .toggleStyle(SectToggleStyle())
                                .font(.caption)
                                .foregroundColor(.sectOnSurfaceVariant)
                            
                            Spacer()
                            
                            Button("Mot de passe oublié?") {
                                router.navigate(to: .passwordResetRequest)
                            }
                            .font(.caption)
                            .foregroundColor(.sectPrimary)
                        }
                    }
                    .padding(.horizontal, 24)
                    
                    // Error
                    if case .error(let message) = viewModel.uiState {
                        SectCard(variant: .filled, colors: .error) {
                            Text(message)
                                .font(.caption)
                                .foregroundColor(.sectOnErrorContainer)
                                .frame(maxWidth: .infinity, alignment: .leading)
                        }
                        .padding(.horizontal, 24)
                    }
                    
                    // Buttons
                    VStack(spacing: 12) {
                        SectButton(
                            title: "Se connecter",
                            isLoading: viewModel.uiState == .authenticating,
                            isEnabled: !identifier.isEmpty && password.count >= 6,
                            variant: .filled
                        ) {
                            viewModel.login(identifier: identifier, password: password, rememberMe: rememberMe)
                        }
                        
                        Button("Connexion biométrique") {
                            viewModel.loginWithBiometric()
                        }
                        .font(.subheadline)
                        .foregroundColor(.sectPrimary)
                        .padding(.top, 8)
                    }
                    .padding(.horizontal, 24)
                    
                    Spacer()
                    
                    // Register link
                    Button("Pas de compte ? S'inscrire") {
                        router.navigate(to: .register)
                    }
                    .font(.subheadline)
                    .foregroundColor(.sectPrimary)
                    .padding(.bottom, 32)
                }
            }
        }
        .navigationBarHidden(true)
    }
}

// MARK: - Preview

#Preview {
    LoginView(viewModel: AuthViewModelWrapper())
        .environmentObject(AppRouter())
        .environmentObject(AlertManager())
}