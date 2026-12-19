//
//  EpreuveDetailView.swift
//  SECT iOS
//

import SwiftUI
import shared

struct EpreuveDetailView: View {
    let epreuveId: String
    @StateObject var viewModel: TravailViewModelWrapper
    @EnvironmentObject var router: AppRouter
    @EnvironmentObject var alertManager: AlertManager
    
    @State private var showDeleteConfirm = false
    @State private var showStartPassation = false
    
    var body: some View {
        let epreuvesState = viewModel.epreuvesState
        let epreuve = epreuvesState.result?.items?.first { $0.id == epreuveId }
        
        ScrollView {
            LazyVStack(spacing: 20, pinnedViews: .sectionHeaders) {
                if epreuve == nil {
                    ProgressView()
                        .frame(maxWidth: .infinity, maxHeight: .infinity)
                } else {
                    let epreuve = epreuve!
                    let status = StatutEpreuve.fromBackend(epreuve.statut)
                    
                    // Status Banner
                    SectCard(variant: .filled, colors: .init(
                        containerColor: status.color.opacity(0.15),
                        contentColor: status.color
                    )) {
                        HStack(spacing: 12) {
                            Image(systemName: status.icon)
                                .font(.title)
                                .foregroundColor(status.color)
                            
                            VStack(alignment: .leading, spacing: 2) {
                                Text(status.label)
                                    .font(.title3.bold())
                                    .foregroundColor(status.color)
                                Text("Session: \(epreuve.sessionExamen)")
                                    .font(.caption)
                                    .foregroundColor(status.color.opacity(0.8))
                            }
                            
                            Spacer()
                            
                            if epreuve.statut == "PLANIFIEE" || epreuve.statut == "EN_COURS" {
                                Button("Commencer") {
                                    router.navigate(to: .passation(epreuveId: epreuve.id))
                                }
                                .buttonStyle(.borderedProminent)
                                .tint(.sectPrimary)
                            }
                        }
                        .padding(16)
                    }
                    
                    // Info
                    Section(header: Text("Informations").font(.headline.bold())) {
                        SectCard() {
                            VStack(spacing: 12) {
                                InfoRow(icon: "calendar", label: "Période", value: "\(formatDate(epreuve.dateDebut)) → \(formatDate(epreuve.dateFin))")
                                InfoRow(icon: "clock", label: "Durée", value: "\(epreuve.duree) minutes")
                                InfoRow(icon: "graduationcap", label: "Niveau", value: epreuve.niveau ?? "Non défini")
                                InfoRow(icon: "number", label: "Note totale", value: "\(Int(epreuve.noteTotal ?? 20))/20")
                                if epreuve.delaiGrace > 0 {
                                    InfoRow(icon: "hourglass", label: "Délai de grâce", value: "\(epreuve.delaiGrace) min")
                                }
                            }
                        }
                    
                    // Options
                    Section(header: Text("Options").font(.headline.bold())) {
                        SectCard() {
                            VStack(spacing: 8) {
                                ToggleRow(
                                    label: "Mélanger questions",
                                    isOn: Binding(
                                        get: { epreuve.melangeQuestions },
                                        set: { _ in /* update */ }
                                    )
                                )
                                ToggleRow(
                                    label: "Mélanger propositions (QCM/QCU)",
                                    isOn: Binding(
                                        get: { epreuve.melangePropositions },
                                        set: { _ in /* update */ }
                                    )
                                )
                                ToggleRow(
                                    label: "Bloquer retour arrière",
                                    isOn: Binding(
                                        get: { epreuve.blocageRetour },
                                        set: { _ in /* update */ }
                                    )
                                )
                            }
                        }
                    
                    // Description
                    if let desc = epreuve.description, !desc.isEmpty {
                        Section(header: Text("Description").font(.headline.bold())) {
                            Text(desc)
                                .font(.body)
                                .foregroundColor(.sectOnSurfaceVariant)
                                .padding(16)
                                .frame(maxWidth: .infinity, alignment: .leading)
                                .background(Color.sectSurfaceVariant)
                                .clipShape(RoundedRectangle(cornerRadius: 12))
                        }
                    }
                    
                    // Documents
                    Section(header: Text("Documents liés").font(.headline.bold())) {
                        Text("Aucun document lié pour le moment")
                            .foregroundColor(.sectOnSurfaceVariant)
                            .frame(maxWidth: .infinity, alignment: .center)
                            .padding(24)
                    }
                    
                    // Questions Preview
                    Section(header: Text("Questions (\(epreuve.questionCount ?? 0))").font(.headline.bold())) {
                        Text("Les questions sont visibles en mode édition ou lors de la passation")
                            .foregroundColor(.sectOnSurfaceVariant)
                            .frame(maxWidth: .infinity, alignment: .center)
                            .padding(24)
                    }
                    
                    // Actions
                    Section {
                        if epreuve.statut == "PLANIFIEE" || epreuve.statut == "EN_COURS" {
                            Button("Lancer l'épreuve") {
                                router.navigate(to: .passation(epreuveId: epreuve.id))
                            }
                            .buttonStyle(.borderedProminent)
                            .tint(.sectPrimary)
                            .frame(maxWidth: .infinity)
                        }
                        
                        Button(role: .destructive) {
                            // Delete
                        } label: {
                            Label("Supprimer", systemImage: "trash")
                                .frame(maxWidth: .infinity)
                        }
                        .buttonStyle(.bordered)
                        .tint(.red)
                    }
                }
            }
        }
        .navigationTitle(epreuve?.titre ?? "Épreuve")
        .navigationBarTitleDisplayMode(.inline)
        .toolbar {
            ToolbarItem(placement: .navigationBarTrailing) {
                Menu {
                    Button("Modifier") { /* Edit */ }
                    Button("Dupliquer") { /* Duplicate */ }
                    Button(role: .destructive) { } label: {
                        Label("Supprimer", systemImage: "trash")
                    }
                } label: {
                    Image(systemName: "ellipsis.circle")
                }
            }
        }
    }
}

// MARK: - Helper Components

struct InfoRow: View {
    let icon: String
    let label: String
    let value: String
    
    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: icon)
                .foregroundColor(.sectPrimary)
                .frame(width: 24)
            VStack(alignment: .leading, spacing: 2) {
                Text(label)
                    .font(.caption)
                    .foregroundColor(.sectOnSurfaceVariant)
                Text(value)
                    .font(.subheadline.weight(.medium))
                    .foregroundColor(.sectOnSurface)
            }
            Spacer()
        }
    }
}

struct ToggleRow: View {
    let label: String
    @Binding var isOn: Bool
    
    var body: some View {
        HStack {
            Text(label)
                .foregroundColor(.sectOnSurface)
            Spacer()
            Toggle("", isOn: $label)
                .tint(.sectPrimary)
        }
    }
}