//
//  ProfileView.swift
//  SECT iOS
//

import SwiftUI
import shared

struct ProfileView: View {
    @StateObject var viewModel: ProfileViewModelWrapper
    @EnvironmentObject var router: AppRouter
    @EnvironmentObject var alertManager: AlertManager
    
    @State private var showLogoutConfirm = false
    
    var body: some View {
        NavigationStack {
            let uiState = viewModel.uiState
            
            ScrollView {
                LazyVStack(spacing: 20, pinnedViews: .sectionHeaders) {
                    if case .success(let state) = uiState {
                        let user = state.user
                        let subscription = state.subscription
                        let status = state.subscriptionStatus
                        
                        // Header
                        ProfileHeaderCard(
                            user: user,
                            subscription: subscription,
                            subscriptionStatus: status,
                            onEditClick: { router.navigate(to: .settingsAccount) },
                            palette: Color.sectColors()
                        )
                        
                        // Quick Stats
                        QuickStats(
                            user: user,
                            subscription: subscription,
                            subscriptionStatus: status,
                            palette: Color.sectColors()
                        )
                        
                        // Settings Sections
                        SettingsSection(
                            title: "Compte",
                            icon: "person.fill",
                            items: [
                                SettingsItem("Informations personnelles", "Nom, email, matricule", "person.fill") { router.navigate(to: .settingsAccount) },
                                SettingsItem("Changer le mot de passe", "Sécuriser votre compte", "lock.fill") { router.navigate(to: .settingsAccount) }, // Same screen, different section
                                SettingsItem("Photo de profil", "Avatar et photo d'identité", "person.crop.circle.fill") { /* Nav */ },
                            ],
                            palette: Color.sectColors()
                        )
                        
                        SettingsSection(
                            title: "Abonnement",
                            icon: "creditcard.fill",
                            badge: status?.daysRemaining.map { $0 < 30 ? "\($0)" : nil } ?? nil,
                            badgeColor: .orange,
                            items: [
                                SettingsItem(
                                    "Plan actuel: \(subscription?.plan?.name ?? "Aucun")",
                                    "\(status?.daysRemaining ?? 0) jours restants",
                                    "creditcard.fill"
                                ) { router.navigate(to: .settingsSubscription) },
                                SettingsItem("Factures & paiements", "Historique et téléchargement PDF", "doc.text.fill") { router.navigate(to: .settingsInvoices) },
                                SettingsItem("Méthodes de paiement", "Wave, carte bancaire", "creditcard.fill") { /* Nav */ },
                            ],
                            palette: Color.sectColors()
                        )
                        
                        SettingsSection(
                            title: "Notifications",
                            icon: "bell.fill",
                            items: [
                                SettingsItem("Canaux", "In-app, Push, Email, Telegram", "bell.fill") { router.navigate(to: .settingsNotifications) },
                                SettingsItem("Catégories", "Examens, messages, paiements, etc.", "gear") { /* Nav */ },
                                SettingsItem("Heures silencieuses", "Ne pas déranger 22h-7h", "moon.fill") { /* Nav */ },
                            ],
                            palette: Color.sectColors()
                        )
                        
                        SettingsSection(
                            title: "Sécurité",
                            icon: "shield.fill",
                            items: [
                                SettingsItem(
                                    "Biométrique",
                                    "\(state.securitySettings?.biometricEnabled == true ? "Activé" : "Désactivé") (FaceID/Empreinte)",
                                    "faceid"
                                ) { router.navigate(to: .settingsSecurity) },
                                SettingsItem("Sessions actives", "\(state.activeSessions.count) appareil(s) connecté(s)", "iphone.gen3.radiowaves.left.and.right") { router.navigate(to: .settingsSecurity) },
                                SettingsItem("Authentification 2FA", "\(state.securitySettings?.twoFactorEnabled == true ? "Activée" : "Désactivée")", "lock.shield.fill") { /* Nav */ },
                                SettingsItem("Historique de connexion", "Voir les connexions récentes", "clock.arrow.circlepath") { router.navigate(to: .settingsSecurity) },
                            ],
                            palette: Color.sectColors()
                        )
                        
                        SettingsSection(
                            title: "Apparence",
                            icon: "paintpalette.fill",
                            items: [
                                SettingsItem("Thème", "\(state.appearanceSettings?.theme?.label ?? "Système")", "circle.lefthalf.filled") { router.navigate(to: .settingsAppearance) },
                                SettingsItem("Couleur principale", "\(state.appearanceSettings?.primaryColor?.label ?? "Terre Cuite")", "paintpalette.fill") { /* Nav */ },
                                SettingsItem("Taille du texte", "\(Int((state.appearanceSettings?.fontScale ?? 1.0) * 100))%", "textformat.size") { /* Nav */ },
                                SettingsItem("Accessibilité", "Mouvement réduit, contraste élevé", "accessibility") { router.navigate(to: .settingsAppearance) },
                            ],
                            palette: Color.sectColors()
                        )
                        
                        // Logout
                        Button(action: { showLogoutConfirm = true }) {
                            HStack(spacing: 12) {
                                Image(systemName: "rectangle.portrait.and.arrow.right")
                                    .font(.title2)
                                    .foregroundColor(.red)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Se déconnecter")
                                        .font(.body.bold())
                                        .foregroundColor(.red)
                                    Text("Fermer la session sur cet appareil")
                                        .font(.caption)
                                        .foregroundColor(.secondary)
                                }
                                Spacer()
                                Image(systemName: "chevron.right")
                                    .foregroundColor(.secondary)
                            }
                            .padding()
                            .background(Color.sectSurface)
                            .clipShape(RoundedRectangle(cornerRadius: 12))
                        }
                        .padding(.horizontal, 16)
                    }
                }
                .padding(.horizontal, 16)
                .padding(.bottom, 32)
            }
            .navigationTitle("Profil")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Button(action: { /* Back */ }) {
                        Image(systemName: "chevron.left")
                    }
                }
            }
        }
        .alert("Se déconnecter ?", isPresented: $showLogoutConfirm) {
            Button("Annuler", role: .cancel) { }
            Button("Se déconnecter", role: .destructive) {
                viewModel.logout()
            }
        } message: {
            Text("Êtes-vous sûr de vouloir vous déconnecter ?")
        }
    }
}

// MARK: - Subviews

struct ProfileHeaderCard: View {
    let user: User
    let subscription: Subscription?
    let subscriptionStatus: SubscriptionStatusDetail?
    let onEditClick: () -> Unit
    let palette: Color
    
    var body: some View {
        HStack(spacing: 16) {
            SectAvatarBadge(name: user.name, size: .xLarge, status: .online)
            
            VStack(alignment: .leading, spacing: 4) {
                Text(user.name)
                    .font(.title2.bold())
                Text(user.email)
                    .font(.subheadline)
                    .foregroundColor(.secondary)
                Text(user.role.label)
                    .font(.caption)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 2)
                    .background(Color.sectPrimary.opacity(0.2))
                    .foregroundColor(.sectPrimary)
                    .clipShape(Capsule())
            }
            
            Spacer()
            
            // Subscription badge
            if let sub = subscription {
                SubscriptionBadge(
                    status: sub.status,
                    daysRemaining: subscriptionStatus?.daysRemaining
                )
            }
            
            Button(action: onEditClick) {
                Image(systemName: "pencil.circle.fill")
                    .font(.title2)
                    .foregroundColor(.sectPrimary)
            }
        }
        .padding(16)
        .background(Color.sectSurface)
        .clipShape(RoundedRectangle(cornerRadius: 16))
        .shadow(color: .black.opacity(0.05), radius: 8, x: 0, y: 4)
    }
}

struct QuickStats: View {
    let user: User
    let subscription: Subscription?
    let subscriptionStatus: SubscriptionStatusDetail?
    let palette: Color
    
    var body: some View {
        HStack(spacing: 12) {
            StatCard(value: "\(subscriptionStatus?.daysRemaining ?? 0)", label: "Jours restants", icon: "calendar", color: .blue)
            StatCard(value: subscription?.plan?.name.prefix(3).uppercased() ?? "—", label: "Plan", icon: "creditcard.fill", color: .green)
            StatCard(value: user.role.shortLabel, label: "Rôle", icon: "person.fill", color: .orange)
        }
    }
}

struct SettingsSection: View {
    let title: String
    let icon: String
    var badge: String? = nil
    var badgeColor: Color = .red
    let items: [SettingsItem]
    let palette: Color
    
    var body: some View {
        VStack(spacing: 8) {
            HStack {
                Image(systemName: icon)
                    .font(.title3)
                    .foregroundColor(palette.sectPrimary)
                Text(title)
                    .font(.headline.bold())
                Spacer()
                if let badge = badge {
                    Text(badge)
                        .font(.caption2.bold())
                        .padding(.horizontal, 6)
                        .padding(.vertical, 2)
                        .background(badgeColor)
                        .foregroundColor(.white)
                        .clipShape(Capsule())
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            
            VStack(spacing: 0) {
                ForEach(items) { item in
                    SettingsRow(item: item, palette: palette)
                    if item != items.last {
                        Divider().padding(.leading, 56)
                    }
                }
            }
            .background(Color.sectSurface)
            .clipShape(RoundedRectangle(cornerRadius: 16))
        }
    }
}

struct SettingsItem: Identifiable {
    let id = UUID()
    let title: String
    let subtitle: String
    let icon: String
    let action: () -> Unit
}

struct SettingsRow: View {
    let item: SettingsItem
    let palette: Color
    
    var body: some View {
        Button(action: item.action) {
            HStack(spacing: 12) {
                Image(systemName: item.icon)
                    .font(.title3)
                    .foregroundColor(palette.sectPrimary)
                    .frame(width: 28)
                
                VStack(alignment: .leading, spacing: 2) {
                    Text(item.title)
                        .font(.body.weight(.medium))
                        .foregroundColor(.primary)
                        .lineLimit(1)
                    Text(item.subtitle)
                        .font(.caption)
                        .foregroundColor(.secondary)
                        .lineLimit(1)
                }
                Spacer()
                Image(systemName: "chevron.right")
                    .font(.caption)
                    .foregroundColor(.tertiary)
            }
            .padding(.vertical, 12)
            .padding(.horizontal, 16)
        }
        .buttonStyle(PlainButtonStyle())
    }
}

struct SubscriptionBadge: View {
    let status: SubscriptionStatus
    let daysRemaining: Int?
    
    var body: some View {
        let (color, text) = badgeInfo(for: status)
        
        HStack(spacing: 4) {
            Circle()
                .fill(color)
                .frame(width: 8, height: 8)
            Text(text)
                .font(.caption.weight(.medium))
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 4)
        .background(color.opacity(0.15))
        .foregroundColor(color)
        .clipShape(Capsule())
    }
    
    private func badgeInfo(for status: SubscriptionStatus) -> (Color, String) {
        switch status {
        case .active: return (.green, "Actif")
        case .trial: return (.blue, "Essai \(daysRemaining ?? 0)j")
        case .expired: return (.red, "Expiré")
        case .cancelled: return (.gray, "Résilié")
        case .suspended: return (.orange, "Suspendu")
        case .pendingValidation: return (.orange, "En attente")
        default: return (.gray, "Inconnu")
        }
    }
}

struct StatCard: View {
    let title: String
    let value: String
    let icon: String
    let color: Color
    
    var body: some View {
        VStack(spacing: 4) {
            Image(systemName: icon)
                .font(.title2)
                .foregroundColor(color)
            Text(value)
                .font(.headline.bold())
            Text(title)
                .font(.caption)
                .foregroundColor(.secondary)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 12)
        .background(Color.sectSurfaceVariant)
        .clipShape(RoundedRectangle(cornerRadius: 12))
    }
}

struct QuickStatCard: View {
    let value: String
    let label: String
    let icon: String
    let color: Color
    
    var body: some View {
        VStack(spacing: 4) {
            Image(systemName: icon)
                .font(.title2)
                .foregroundColor(color)
            Text(value)
                .font(.title2.bold())
            Text(label)
                .font(.caption)
                .foregroundColor(.secondary)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 12)
        .background(Color.sectSurfaceVariant)
        .clipShape(RoundedRectangle(cornerRadius: 12))
    }
}