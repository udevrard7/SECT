//
//  EpreuvesView.swift
//  SECT iOS
//

import SwiftUI
import shared

struct EpreuvesView: View {
    @StateObject var viewModel: TravailViewModelWrapper
    @EnvironmentObject var router: AppRouter
    @EnvironmentObject var alertManager: AlertManager
    
    @State private var searchText = ""
    @State private var selectedStatut: String? = nil
    @State private var selectedFiliere: String? = nil
    @State private var showFilters = false
    
    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                // Search & Filters Bar
                VStack(spacing: 12) {
                    // Search
                    SectTextField(
                        title: nil,
                        text: $searchText,
                        placeholder: "Rechercher épreuves...",
                        leadingIcon: Image(systemName: "magnifyingglass"),
                        keyboardType: .default,
                        onSubmit: { Task { await viewModel.updateEpreuvesSearch(searchText) } }
                    )
                    .padding(.horizontal, 16)
                    
                    // Filters
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            FilterChip(
                                label: selectedStatut == nil ? "Tous statuts" : StatutEpreuve.fromBackend(selectedStatut!).label,
                                isSelected: selectedStatut != nil,
                                onTap: { showFilters = true }
                            )
                            
                            FilterChip(
                                label: selectedFiliere == nil ? "Toutes filières" : selectedFiliere!,
                                isSelected: selectedFiliere != nil,
                                onTap: { /* Show filiere picker */ }
                            )
                            
                            Button("Trier") {
                                // Show sort options
                            }
                            .buttonStyle(.bordered)
                            .controlSize(.small)
                            
                            if selectedStatut != nil || selectedFiliere != nil {
                                Button("Effacer") {
                                    selectedStatut = nil
                                    selectedFiliere = nil
                                    viewModel.clearEpreuvesFilters()
                                }
                                .buttonStyle(.bordered)
                                .controlSize(.small)
                                .foregroundColor(.sectError)
                            }
                        }
                        .padding(.horizontal, 16)
                    }
                }
                .padding(.vertical, 12)
                .background(Color.sectSurface)
                
                // List
                ScrollView {
                    LazyVStack(spacing: 12) {
                        if viewModel.epreuvesState.isLoading && viewModel.epreuvesState.result == nil {
                            ProgressView()
                                .frame(maxWidth: .infinity)
                                .padding(.top, 40)
                        } else if let error = viewModel.epreuvesState.error {
                            ErrorView(message: error, retry: { viewModel.refreshEpreuves() })
                        } else if let epreuves = viewModel.epreuvesState.result?.items, epreuves.isEmpty {
                            EmptyStateView.noData(
                                icon: searchText.isEmpty ? "doc.text.fill" : "magnifyingglass",
                                title: searchText.isEmpty ? "Aucune épreuve" : "Aucun résultat",
                                subtitle: searchText.isEmpty ? "Créez votre première évaluation" : "Essayez d'autres termes",
                                actionText: "Créer une épreuve",
                                action: { router.navigate(to: .epreuveCreate) }
                            )
                            .padding(.top, 40)
                        } else {
                            ForEach(viewModel.epreuvesState.result?.items ?? []) { epreuve in
                                EpreuveCard(
                                    epreuve: epreuve,
                                    onTap: { router.navigate(to: .epreuveDetail(epreuveId: epreuve.id)) },
                                    isEnseignant: true
                                )
                            }
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.bottom, 100)
                }
                .refreshable {
                    viewModel.refreshEpreuves()
                }
            }
            .navigationTitle("Épreuves")
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button(action: { router.navigate(to: .epreuveCreate) }) {
                        Image(systemName: "plus")
                            .font(.title2)
                            .foregroundColor(.sectPrimary)
                    }
                }
            }
        }
    }
}

// MARK: - Filter Chip

struct FilterChip: View {
    let label: String
    let isSelected: Bool
    let onTap: () -> Void
    
    var body: some View {
        Button(action: { }) {
            HStack(spacing: 4) {
                Text(label)
                    .font(.subheadline)
                    .foregroundColor(isSelected ? .sectOnPrimary : .sectOnSurfaceVariant)
                
                if isSelected {
                    Image(systemName: "xmark.circle.fill")
                        .font(.caption)
                        .foregroundColor(.sectOnPrimary)
                }
            }
            .padding(.horizontal, 12)
            .padding(.vertical, 8)
            .background(
                Capsule()
                    .fill(isSelected ? Color.sectPrimaryContainer : Color.sectSurfaceVariant)
            )
        }
        .buttonStyle(PlainButtonStyle())
    }
}