//
//  SecurityView.swift
//  SECT iOS
//

import SwiftUI
import shared

struct SecurityView: View {
    @StateObject var viewModel: ProfileViewModelWrapper
    @Environment(\.dismiss) var dismiss
    @Environment(\.colorScheme) var colorScheme
    
    @State private var showRevokeAllConfirm = false
    @State private var showRevokeSessionConfirm = false
    @State private var sessionToRevoke: ActiveSession? = nil
    
    var body: some View {
        let uiState = viewModel.uiState
        
        NavigationStack {
            if case .success(let state) = viewModel.uiState {
                let security = state.securitySettings
                let sessions = state.activeSessions
                
                List {
                    // Biometric
                    Section(header: SectionHeader(title: "Authentification biométrique", subtitle: "Face ID / Empreinte digitale")) {
                        ToggleRow(
                            label: "Activer la biométrie",
                            subtitle: "Utiliser Face ID / Empreinte pour la connexion",
                            checked: security?.biometricEnabled == true,
                            onCheckedChange: { enabled in
                                viewModel.updateSecuritySettings(.init(biometricEnabled: enabled))
                            }
                        )
                    }
                    
                    // 2FA
                    Section(header: SectionHeader(title: "Authentification à 2 facteurs (2FA)")) {
                        ToggleRow(
                            label: "Activer la 2FA",
                            subtitle: "Code par email à chaque connexion",
                            checked: security?.twoFactorEnabled == true,
                            onCheckedChange: { enabled in
                                viewModel.updateSecuritySettings(.init(twoFactorEnabled: enabled))
                            }
                        )
                        ToggleRow(
                            label: "Demander mot de passe pour actions sensibles",
                            subtitle: "Suppression compte, changement email...",
                            checked: security?.requirePasswordForSensitive == true,
                            onCheckedChange: { enabled in
                                viewModel.updateSecuritySettings(.init(requirePasswordForSensitive: enabled))
                            }
                        )
                    }
                    
                    // Sessions
                    Section(header: Text("Sessions actives (\(sessions.count)")") {
                        if sessions.isEmpty {
                            Text("Aucune session active")
                                .foregroundColor(.secondary)
                        } else {
                            ForEach(sessions) { session in
                                SessionRow(
                                    session: session,
                                    isCurrent: session.isCurrent,
                                    onRevoke: {
                                        sessionToRevoke = session
                                        showRevokeSessionConfirm = true
                                    }
                                )
                            }
                        }
                        
                        if sessions.contains(where: { !$0.isCurrent }) {
                            Button(role: .destructive) {
                                showRevokeAllConfirm = true
                            } label: {
                                HStack {
                                    Image(systemName: "trash.circle.fill")
                                        .foregroundColor(.red)
                                    VStack(alignment: .leading) {
                                        Text("Révoquer toutes les autres sessions")
                                            .font(.subheadline.bold())
                                        Text("Vous déconnectera de tous les autres appareils")
                                            .font(.caption)
                                            .foregroundColor(.secondary)
                                    }
                                }
                            }
                            .listRowBackground(Color.red.opacity(0.05))
                        }
                    }
                    
                    // Login History
                    Section(header: Text("Historique de connexion")) {
                        NavigationLink("Voir l'historique complet") {
                            Text("Historique détaillé")
                        }
                    }
                    
                    // Alerts
                    Section(header: SectionHeader(title: "Alertes de sécurité", subtitle: "Notifications pour connexions suspectes")) {
                        ToggleRow(
                            label: "Alertes de nouvelle connexion",
                            subtitle: "Notifier par email/push les nouvelles connexions",
                            checked: true,
                            onCheckedChange: { _ in }
                        )
                    }
                    
                    // Auto-lock
                    Section(header: SectionHeader(title: "Verrouillage automatique", subtitle: "Délai avant verrouillage")) {
                        HStack {
                            Text("Délai avant verrouillage")
                            Spacer()
                            Text("\(security?.sessionTimeoutMinutes ?? 60) min")
                                .foregroundColor(.blue)
                        }
                    }
                }
            }
            .navigationTitle("Sécurité")
            .navigationBarTitleDisplayMode(.inline)
        }
        .alert("Révoquer toutes les sessions", isPresented: $showRevokeAllConfirm) {
            Button("Annuler", role: .cancel) { }
            Button("Révoquer tout", role: .destructive) {
                viewModel.revokeAllSessions()
            }
        } message: {
            Text("Vous serez déconnecté de tous les appareils sauf celui-ci. Êtes-vous sûr ?")
        }
        .alert("Révoquer cette session", isPresented: $showRevokeSessionConfirm, presenting: sessionToRevoke) { session in
            Button("Annuler", role: .cancel) { }
            Button("Révoquer", role: .destructive) {
                viewModel.revokeSession(session.id)
            }
        } message: { session in
            Text("Êtes-vous sûr de vouloir révoquer la session sur \(session.deviceName) ?")
        }
    }
}

// MARK: - Subviews

struct SessionRow: View {
    let session: ActiveSession
    let isCurrent: Bool
    let onRevoke: () -> Unit
    
    var body: some View {
        HStack(spacing: 12) {
            ZStack {
                Circle()
                    .fill(Color.blue.opacity(0.15))
                    .frame(width: 44, height: 44)
                Image(systemName: session.deviceType.icon)
                    .font(.title2)
                    .foregroundColor(.blue)
            }
            
            VStack(alignment: .leading, spacing: 4) {
                HStack {
                    Text(session.deviceName)
                        .font(.subheadline.weight(.medium))
                    if isCurrent {
                        Text("Appareil actuel")
                            .font(.caption)
                            .padding(.horizontal, 6)
                            .padding(.vertical, 1)
                            .background(Color.green.opacity(0.15))
                            .foregroundColor(.green)
                            .clipShape(Capsule())
                    }
                }
                
                HStack(spacing: 8) {
                    Text(session.os)
                    Text("·")
                    Text(session.browser ?? "App mobile")
                    if let location = session.location {
                        Image(systemName: "location.fill")
                        Text(location)
                    }
                }
                .font(.caption)
                .foregroundColor(.secondary)
                
                Text("Actif \(session.lastActiveAt.formatted(.relative(presentation: .named)))")
                    .font(.caption2)
                    .foregroundColor(.tertiary)
            }
            
            Spacer()
            
            if !isCurrent {
                Button(action: onRevoke) {
                    Image(systemName: "trash")
                        .foregroundColor(.red)
                }
                .buttonStyle(.borderless)
            }
        }
        .swipeActions(edge: .trailing, allowsFullSwipe: true) {
            if !isCurrent {
                Button(role: .destructive) { } label: {
                    Label("Révoquer", systemImage: "trash")
                }
            }
        }
    }
}

struct SectionHeader: View {
    let title: String
    var subtitle: String? = nil
    
    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title)
                .font(.headline.bold())
            if let subtitle = subtitle {
                Text(subtitle)
                    .font(.subheadline)
                    .foregroundColor(.secondary)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .textCase(nil)
    }
}

struct ToggleRow: View {
    let label: String
    let subtitle: String
    @Binding var checked: Bool
    
    init(label: String, subtitle: String, checked: Binding<Bool>) {
        self.label = label
        self.subtitle = subtitle
        self._checked = checked
    }
    
    var body: some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(label)
                    .font(.body)
                Text(subtitle)
                    .font(.caption)
                    .foregroundColor(.secondary)
            }
            Spacer()
            Toggle("", isOn: $checked)
                .tint(.blue)
        }
    }
}