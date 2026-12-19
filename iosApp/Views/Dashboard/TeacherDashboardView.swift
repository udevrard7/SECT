//
//  TeacherDashboardView.swift
//  SECT iOS
//

import SwiftUI
import shared

struct TeacherDashboardView: View {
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
                                Text("Enseignant")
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
                        if let stats = viewModel.enseignantStats {
                            LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 12) {
                                SectStatCard(value: "\(stats.nbDocuments)", label: "Documents", iconSystemName: "doc.fill", color: .sectPrimary)
                                SectStatCard(value: "\(stats.nbQuestionsTotal)", label: "Questions", iconSystemName: "questionmark.circle.fill", color: .sectTertiary)
                                SectStatCard(value: "\(stats.nbEpreuves)", label: "Épreuves", iconSystemName: "list.bullet.clipboard.fill", color: .sectSecondary)
                                SectStatCard(value: "\(stats.nbCorrectionsEnAttente)", label: "À corriger", iconSystemName: "exclamationmark.triangle.fill", color: .sectWarning)
                            }
                            .padding(.horizontal, 16)
                        }
                    }
                    
                    // Corrections en attente
                    Section {
                        if let stats = viewModel.enseignantStats, stats.nbCorrectionsEnAttente > 0 {
                            SectCard(variant: .filled, colors: .sectCardColors(containerColor: Color.sectWarning.opacity(0.1), contentColor: Color.sectOnSurface)) {
                                HStack(spacing: 12) {
                                    Image(systemName: "exclamationmark.triangle.fill")
                                        .font(.title2)
                                        .foregroundColor(.sectWarning)
                                    
                                    VStack(alignment: .leading, spacing: 2) {
                                        Text("\(stats.nbCorrectionsEnAttente) copie(s) à corriger")
                                            .font(.headline.bold())
                                            .foregroundColor(.sectWarning)
                                        Text("Vos étudiants attendent leur note")
                                            .font(.subheadline)
                                            .foregroundColor(.sectOnSurfaceVariant)
                                    }
                                    
                                    Spacer()
                                    
                                    SectButton(text: "Corriger", variant: .filled, colors: .init(containerColor: .sectWarning, contentColor: .white, disabledContainerColor: .sectWarning.opacity(0.7), disabledContentColor: .white.opacity(0.5))) {
                                        router.navigate(to: .corrections)
                                    }
                                }
                                .padding(.horizontal, 16)
                            }
                        }
                    }
                    
                    // Épreuves récentes
                    Section(header: SectionHeader(title: "Épreuves récentes", action: "Voir tout", actionHandler: { router.navigate(to: .travail) })) {
                        if let epreuves = viewModel.enseignantStats?.recentEpreuves, !epreuves.isEmpty {
                            ForEach(epreuves.prefix(5)) { epreuve in
                                RecentEpreuveCard(epreuve: epreuve, palette: Color.sectColors())
                            }
                        } else {
                            EmptyStateView.noData(
                                icon: "doc.text.fill",
                                title: "Aucune épreuve créée",
                                subtitle: "Commencez par créer votre première évaluation",
                                actionText: "Créer une épreuve",
                                action: { router.navigate(to: .epreuveCreate) }
                            )
                        }
                    }
                    
                    // Épreuves à venir
                    Section(header: SectionHeader(title: "Épreuves à venir")) {
                        if let epreuves = viewModel.enseignantStats?.epreuvesAVenir, !epreuves.isEmpty {
                            ForEach(epreuves.prefix(5)) { epreuve in
                                EpreuveAVenirEnseignantCard(epreuve: epreuve, palette: Color.sectColors())
                            }
                        } else {
                            EmptyStateView.noData(
                                icon: "calendar.badge.plus",
                                title: "Aucune épreuve planifiée",
                                subtitle: "Programmez vos prochaines évaluations",
                                actionText: "Créer une épreuve",
                                action: { router.navigate(to: .epreuveCreate) }
                            )
                        }
                    }
                    
                    // Performance par épreuve
                    Section(header: SectionHeader(title: "Performance par épreuve")) {
                        if let perf = viewModel.enseignantStats?.performanceParEpreuve, !perf.isEmpty {
                            ForEach(perf.prefix(5)) { p in
                                PerformanceEpreuveCard(p: p, palette: Color.sectColors())
                            }
                        } else {
                            EmptyStateView.noData(
                                icon: "chart.bar.fill",
                                title: "Pas encore de données",
                                subtitle: "Les statistiques apparaîtront après les premières corrections"
                            )
                        }
                    }
                    
                    // Évolution des moyennes
                    Section(header: SectionHeader(title: "Évolution des moyennes")) {
                        if let evol = viewModel.enseignantStats?.evolutionMoyennes, !evol.isEmpty {
                            EvolutionChart(data: evol, palette: Color.sectColors())
                        }
                    }
                    
                    // Actions rapides
                    Section(header: SectionHeader(title: "Actions rapides")) {
                        LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 12) {
                            QuickActionCard(icon: "plus.circle.fill", label: "Créer épreuve", color: .sectPrimary) {
                                router.navigate(to: .epreuveCreate)
                            }
                            QuickActionCard(icon: "doc.badge.plus", label: "Créer devoir", color: .sectSecondary) {
                                router.navigate(to: .devoirCreate)
                            }
                            QuickActionCard(icon: "checkmark.seal.fill", label: "Corrections", color: .sectSuccess, badge: "\(viewModel.enseignantStats?.nbCorrectionsEnAttente ?? 0)") {
                                router.navigate(to: .corrections)
                            }
                            QuickActionCard(icon: "message.fill", label: "Messages", color: .sectInfo) {
                                router.navigate(to: .messagerie)
                            }
                        }
                        .padding(.horizontal, 16)
                    }
                    
                    Spacer(minLength: 32)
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

// MARK: - Teacher Specific Components

struct RecentEpreuveCard: View {
    let epreuve: RecentEpreuve
    let palette: Color
    
    var body: some View {
        let statusColor = statusColor(for: epreuve.statut)
        
        SectCard(variant: .elevated) {
            VStack(alignment: .leading, spacing: 8) {
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(epreuve.titre)
                            .font(.subheadline.bold())
                            .foregroundColor(.sectOnSurface)
                        Text("\(epreuve.nbParticipants) participants · \(epreuve.date)")
                            .font(.caption)
                            .foregroundColor(.sectOnSurfaceVariant)
                    }
                    Spacer()
                    AssistChip(text: epreuve.statut, color: statusColor)
                }
                
                if let moyenne = epreuve.moyenne {
                    HStack {
                        Text("Moyenne: \(String(format: "%.1f", moyenne))/20")
                            .font(.subheadline.weight(.medium))
                            .foregroundColor(.sectPrimary)
                        Text("Taux réussite: \(Int((moyenne/20)*100))%")
                            .font(.subheadline)
                            .foregroundColor(.sectTertiary)
                    }
                }
            }
            .padding(12)
        }
    }
    
    private func statusColor(for statut: String) -> Color {
        switch statut {
        case "EN_COURS": return .sectPrimary
        case "TERMINEE", "CLOTUREE": return .sectSuccess
        case "BROUILLON": return .sectOnSurfaceVariant
        case "PLANIFIEE": return .sectInfo
        default: return .sectOnSurfaceVariant
        }
    }
}

struct EpreuveAVenirEnseignantCard: View {
    let epreuve: EpreuveAVenir
    let palette: Color
    
    var body: some View {
        SectCard(variant: .elevated) {
            HStack(alignment: .center, spacing: 12) {
                Image(systemName: "calendar")
                    .foregroundColor(palette.sectTertiary)
                    .font(.system(size: 24))
                
                VStack(alignment: .leading, spacing: 2) {
                    Text(epreuve.titre)
                        .font(.body.bold())
                        .foregroundColor(.sectOnSurface)
                    Text("\(epreuve.date) → \(epreuve.dateFin) · \(epreuve.duree) min")
                        .font(.caption)
                        .foregroundColor(.sectOnSurfaceVariant)
                }
                
                Spacer()
                
                AssistChip(text: epreuve.statut, color: .sectPrimary)
            }
            .padding(12)
        }
    }
}

struct PerformanceEpreuveCard: View {
    let p: PerformanceData
    let palette: Color
    
    var body: some View {
        SectCard(variant: .elevated) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text(p.titre)
                        .font(.body.bold())
                        .foregroundColor(.sectOnSurface)
                    Text("Taux réussite: \(Int(p.tauxReussite))%")
                        .font(.caption)
                        .foregroundColor(.sectOnSurfaceVariant)
                }
                Spacer()
                Text("\(String(format: "%.1f", p.moyenne))/20")
                    .font(.title3.bold())
                    .foregroundColor(palette.sectPrimary)
            }
            .padding(12)
        }
    }
}

struct EvolutionChart: View {
    let data: [EvolutionMoyenne]
    let palette: Color
    
    var body: some View {
        SectCard(variant: .elevated) {
            VStack(alignment: .leading, spacing: 12) {
                HStack(alignment: .bottom, spacing: 8) {
                    ForEach(data) { point in
                        VStack(spacing: 4) {
                            RoundedRectangle(cornerRadius: 4)
                                .fill(palette.sectPrimary)
                                .frame(width: 30, height: max(4, CGFloat(point.moyenne / 20 * 100)))
                            Text(point.mois)
                                .font(.caption2)
                                .foregroundColor(.sectOnSurfaceVariant)
                            Text(String(format: "%.1f", point.moyenne))
                                .font(.caption2.bold())
                                .foregroundColor(palette.sectPrimary)
                        }
                        .frame(maxWidth: .infinity)
                    }
                }
                .padding(.horizontal, 8)
            }
            .padding(12)
        }
    }
}