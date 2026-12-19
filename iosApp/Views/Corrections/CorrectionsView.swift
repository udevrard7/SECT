//
//  CorrectionsView.swift
//  SECT iOS
//

import SwiftUI
import shared

struct CorrectionsView: View {
    @StateObject var viewModel: CorrectionsViewModelWrapper
    @EnvironmentObject var router: AppRouter
    @EnvironmentObject var alertManager: AlertManager
    
    @State private var selectedFilter: CorrectionStatus? = nil
    @State private var searchText = ""
    
    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                // Stats header
                if let stats = viewModel.stats {
                    LazyVGrid(columns: [GridItem(.flexible()), GridItem(.flexible())], spacing: 12) {
                        StatCard(title: "À corriger", value: "\(stats.pending)", icon: "exclamationmark.triangle.fill", color: .red)
                        StatCard(title: "En cours", value: "\(stats.inProgress)", icon: "clock.fill", color: .orange)
                        StatCard(title: "Corrigées", value: "\(stats.completed)", icon: "checkmark.circle.fill", color: .green)
                        StatCard(title: "Retournées", value: "\(stats.returned)", icon: "arrow.uturn.left.circle.fill", color: .blue)
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 12)
                }
                
                // Search & Filters
                VStack(spacing: 8) {
                    SectTextField(
                        title: nil,
                        text: $searchText,
                        placeholder: "Rechercher une copie...",
                        leadingIcon: Image(systemName: "magnifyingglass")
                    )
                    .padding(.horizontal, 16)
                    
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            FilterChip(label: "Toutes", isSelected: selectedFilter == nil) { selectedFilter = nil }
                            ForEach(CorrectionStatus.allCases, id: \.self) { status in
                                FilterChip(
                                    label: status.label,
                                    isSelected: selectedFilter == status,
                                    onTap: { selectedFilter = status }
                                )
                            }
                        }
                        .padding(.horizontal, 16)
                    }
                }
                .padding(.vertical, 8)
                .background(Color.sectSurface)
                
                // List
                List {
                    ForEach(viewModel.sessions) { session in
                        if searchText.isEmpty || session.etudiantNom.localizedCaseInsensitiveContains(searchText) {
                            if selectedFilter == nil || session.statut == selectedFilter?.rawValue {
                                SessionRow(
                                    session: session,
                                    onTap: { viewModel.selectSession(session); router.navigate(to: .correctionDetail(sessionId: session.id)) }
                                )
                                .listRowSeparator(.hidden)
                                .listRowInsets(EdgeInsets(top: 6, leading: 16, bottom: 6, trailing: 16))
                            }
                        }
                    }
                    .listStyle(.plain)
                    .refreshable {
                        viewModel.loadSessions()
                    }
                }
            }
            .navigationTitle("Corrections")
            .toolbar {
                ToolbarItem(placement: .navigationBarTrailing) {
                    Button(action: { viewModel.loadSessions() }) {
                        Image(systemName: "arrow.clockwise")
                    }
                }
            }
            .navigationTitle("Corrections")
        }
    }
}

// MARK: - Supporting Views

struct StatCard: View {
    let title: String
    let value: String
    let icon: String
    let color: Color
    
    var body: some View {
        VStack(spacing: 8) {
            Image(systemName: icon)
                .font(.title2)
                .foregroundColor(color)
            Text(value)
                .font(.title2.bold())
                .foregroundColor(.primary)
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

struct FilterChip: View {
    let label: String
    let isSelected: Bool
    let onTap: () -> Void
    
    var body: some View {
        Button(action: onTap) {
            Text(label)
                .font(.subheadline)
                .foregroundColor(isSelected ? .white : .sectOnSurfaceVariant)
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .background(
                    Capsule()
                        .fill(isSelected ? Color.sectPrimary : Color.sectSurfaceVariant)
                )
        }
        .buttonStyle(PlainButtonStyle())
    }
}