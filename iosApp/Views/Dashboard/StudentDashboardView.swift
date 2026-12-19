//
//  StudentDashboardView.swift
//  SECT iOS
//

import SwiftUI
import shared

struct StudentDashboardView: View {
    @StateObject var viewModel: DashboardViewModelWrapper
    @EnvironmentObject var router: AppRouter
    @EnvironmentObject var alertManager: AlertManager
    
    @State private var isRefreshing = false
    
    var body: some View {
        NavigationStack {
            RefreshableScrollView(isRefreshing: isRefreshing, onRefresh: {
                isRefreshing = true
                viewModel.refresh()
                DispatchQueue.main.asyncAfter(deadline: .now() + 1) {
                    isRefreshing = false
                }
            }) {
                LazyVStack(spacing: 20, pinnedViews: .sectionHeaders) {
                    // Header
                    Section {
                        HStack {
                            VStack(alignment: .leading, spacing: 4) {
                                Text("Bonjour, \(viewModel.user?.displayName ?? "...")")
                                    .font(.title2.bold())
                                    .foregroundColor(.sectOnSurface)
                                Text("Étudiant · \(viewModel.user?.niveau?.backendValue ?? "Niveau non défini")")
                                    .font(.subheadline)
                                    .foregroundColor(.sectOnSurfaceVariant)
                            }
                            Spacer()
                            SectAvatarBadge(name: viewModel.user?.name ?? "", size: .large)
                        }
                        .padding(.horizontal, 16)
                    }
                    
                    // KPIs
                    Section {
                        if let stats = viewModel.etudiantStats {
                            LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 12) {
                                SectStatCard(value: "\(stats.nbEpreuvesAVenir)", label: "À venir", iconSystemName: "calendar", color: .sectPrimary)
                                SectStatCard(value: "\(stats.nbEpreuvesTerminees)", label: "Terminées", iconSystemName: "checkmark.circle.fill", color: .sectSuccess)
                                SectStatCard(value: String(format: "%.1f", stats.moyenne), label: "Moyenne", iconSystemName: "chart.line.uptrend.xyaxis", color: .sectSecondary)
                                SectStatCard(value: String(format: "%.1f", stats.meilleureNote), label: "Meilleure", iconSystemName: "star.fill", color: .sectWarning)
                            }
                            .padding(.horizontal, 16)
                        }
                    }
                    
                    // Session en cours
                    Section {
                        if let session = viewModel.etudiantStats?.sessionEnCours {
                            SectCard(variant: .filled, colors: .sectCardColors(containerColor: Color.sectPrimaryContainer, contentColor: Color.sectOnPrimaryContainer)) {
                                HStack(spacing: 12) {
                                    Image(systemName: "timer")
                                        .font(.title2)
                                        .foregroundColor(.sectOnPrimaryContainer)
                                    
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text("Examen en cours")
                                            .font(.headline.bold())
                                            .foregroundColor(.sectOnPrimaryContainer)
                                        Text(session.epreuveTitre)
                                            .font(.subheadline)
                                            .foregroundColor(.sectOnPrimaryContainer)
                                    }
                                    
                                    Spacer()
                                    
                                    SectButton(title: "Reprendre", variant: .outlined) {
                                        router.navigate(to: .passation(epreuveId: session.id))
                                    }
                                }
                                .padding(.horizontal, 16)
                            }
                        }
                    }
                    
                    // Épreuves à venir
                    Section(header: SectionHeader(title: "Épreuves à venir")) {
                        if let epreuves = viewModel.etudiantStats?.epreuvesAVenir, !epreuves.isEmpty {
                            ForEach(epreuves.prefix(5)) { epreuve in
                                EpreuveAVenirCard(epreuve: epreuve) {
                                    router.navigate(to: .passation(epreuveId: epreuve.id))
                                }
                            }
                        } else {
                            EmptyStateView.noData(
                                icon: "calendar.badge.exclamationmark",
                                title: "Aucune épreuve à venir",
                                subtitle: "Vos prochaines évaluations apparaîtront ici",
                                actionText: "Voir toutes",
                                action: { router.navigate(to: .travail) }
                            )
                        }
                    }
                    
                    // Résultats récents
                    Section(header: SectionHeader(title: "Résultats récents", action: "Voir tout", actionHandler: { router.navigate(to: .resultats) })) {
                        if let resultats = viewModel.etudiantStats?.resultatsRecents, !resultats.isEmpty {
                            ForEach(resultats.prefix(5)) { resultat in
                                ResultatRecentCard(resultat: resultat) {
                                    router.navigate(to: .resultats)
                                }
                            }
                        } else {
                            EmptyStateView.noData(
                                icon: "chart.bar.doc.horizontal",
                                title: "Aucun résultat disponible",
                                subtitle: "Vos notes apparaîtront après correction"
                            )
                        }
                    }
                    
                    // Performance par type
                    Section(header: SectionHeader(title: "Performance par type")) {
                        if let perf = viewModel.etudiantStats?.performanceParType, !perf.isEmpty {
                            ForEach(perf.prefix(5)) { p in
                                PerformanceTypeCard(perf: p)
                            }
                        } else {
                            EmptyStateView.noData(
                                icon: "chart.pie",
                                title: "Pas encore assez de données",
                                subtitle: "Passez des épreuves pour voir vos performances"
                            )
                        }
                    }
                    
                    // Refresh button
                    SectButton(title: "Rafraîchir", variant: .outlined, fullWidth: true) {
                        isRefreshing = true
                        viewModel.refresh()
                        DispatchQueue.main.asyncAfter(deadline: .now() + 1) {
                            isRefreshing = false
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.bottom, 32)
                }
            }
            .background(Color.sectBackground)
            .navigationTitle("Accueil")
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Menu {
                        Button("Messagerie") { router.navigate(to: .messagerie) }
                        Button("Profil") { router.navigate(to: .profile) }
                        Divider()
                        Button(role: .destructive) { viewModel.logout() } label: { Label("Déconnexion", systemImage: "rectangle.portrait.and.arrow.right") }
                    } label: {
                        Image(systemName: "ellipsis.circle")
                            .font(.title2)
                            .foregroundColor(.sectOnSurface)
                    }
                }
            }
        }
    }
}

// MARK: - Helper Components

struct SectionHeader: View {
    let title: String
    var action: String? = nil
    var actionHandler: (() -> Void)? = nil
    
    var body: some View {
        HStack {
            Text(title)
                .font(.headline.bold())
                .foregroundColor(.sectOnSurface)
            Spacer()
            if let action = action, let handler = actionHandler {
                Button(action, action: handler)
                    .font(.subheadline)
                    .foregroundColor(.sectPrimary)
            }
        }
        .padding(.horizontal, 16)
    }
}

struct EpreuveAVenirCard: View {
    let epreuve: EpreuveAVenirEtudiant
    let onTap: () -> Void
    
    var body: some View {
        let palette = Color.sectColors()
        
        SectCard(variant: .elevated, onTap: onTap) {
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    Image(systemName: "calendar")
                        .foregroundColor(palette.sectTertiary)
                        .font(.system(size: 20))
                    
                    VStack(alignment: .leading, spacing: 2) {
                        Text(epreuve.titre)
                            .font(.body.bold())
                            .foregroundColor(.sectOnSurface)
                        Text("\(epreuve.date) · \(epreuve.duree) min")
                            .font(.caption)
                            .foregroundColor(.sectOnSurfaceVariant)
                    }
                    Spacer()
                }
                
                HStack {
                    Text("Prof: \(epreuve.enseignant)")
                        .font(.caption)
                        .foregroundColor(.sectOnSurfaceVariant)
                    Spacer()
                    Text("\(epreuve.nbQuestions) questions · \(Int(epreuve.totalPoints)) pts")
                        .font(.caption.bold())
                        .foregroundColor(.sectPrimary)
                }
            }
            .padding(12)
        }
    }
}

struct ResultatRecentCard: View {
    let resultat: ResultatRecent
    let onTap: () -> Void
    
    var body: some View {
        let palette = Color.sectColors()
        
        let scoreColor: Color = {
            if resultat.score >= 15 { return palette.sectSuccess }
            else if resultat.score >= 10 { return palette.sectWarning }
            else { return palette.sectError }
        }()
        
        SectCard(variant: .elevated, onTap: onTap) {
            HStack(spacing: 12) {
                // Score circle
                ZStack {
                    Circle()
                        .fill(scoreColor.opacity(0.2))
                        .frame(width: 48, height: 48)
                    
                    Text("\(Int(resultat.score))")
                        .font(.system(size: 18, weight: .bold))
                        .foregroundColor(scoreColor)
                }
                
                VStack(alignment: .leading, spacing: 4) {
                    Text(resultat.titre)
                        .font(.body.bold())
                        .foregroundColor(.sectOnSurface)
                        .lineLimit(1)
                    
                    Text("Prof: \(resultat.enseignant)")
                        .font(.caption)
                        .foregroundColor(.sectOnSurfaceVariant)
                    
                    if let detail = resultat.resultat {
                        Text("\(Int(detail.scoreFinal))/\(Int(detail.totalPossible))")
                            .font(.caption.bold())
                            .foregroundColor(.sectPrimary)
                    }
                }
                
                Spacer()
                
                Text(resultat.statut)
                    .font(.caption2)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 2)
                    .background(palette.sectSurfaceVariant)
                    .foregroundColor(.sectOnSurfaceVariant)
                    .clipShape(Capsule())
            }
        }
        .padding(12)
    }
}

struct PerformanceTypeCard: View {
    let perf: PerformanceType
    
    var body: some View {
        let palette = Color.sectColors()
        
        SectCard(variant: .elevated) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(perf.type)
                        .font(.body.bold())
                        .foregroundColor(.sectOnSurface)
                    Text("\(perf.nbReponses) réponses")
                        .font(.caption)
                        .foregroundColor(.sectOnSurfaceVariant)
                }
                Spacer()
                Text("\(String(format: "%.1f", perf.moyenne))/20")
                    .font(.title3.bold())
                    .foregroundColor(.sectPrimary)
            }
            .padding(12)
        }
    }
}