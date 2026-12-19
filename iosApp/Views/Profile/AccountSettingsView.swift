//
//  AccountSettingsView.swift
//  SECT iOS
//

import SwiftUI
import shared

struct AccountSettingsView: View {
    @StateObject var viewModel: ProfileViewModelWrapper
    @Environment(\.dismiss) var dismiss
    @Environment(\.colorScheme) var colorScheme
    
    @State private var showDeleteConfirm = false
    @State private var showExportData = false
    
    var body: some View {
        let uiState = viewModel.uiState
        
        NavigationStack {
            if case .success(let state) = uiState {
                let user = state.user
                
                Form {
                    // Profile Header
                    Section {
                        ProfileHeaderCard(
                            user: user,
                            onEditClick: { /* Navigate to edit */ },
                            palette: Color.sectColors()
                        )
                        .listRowBackground(Color.clear)
                        .listRowInsets(EdgeInsets(top: 8, leading: 16, bottom: 8, trailing: 16))
                    }
                    
                    // Email
                    Section(header: Text("Email")) {
                        HStack {
                            Image(systemName: "envelope.fill")
                                .foregroundColor(.blue)
                                .frame(width: 28)
                            VStack(alignment: .leading, spacing: 2) {
                                Text("Adresse email")
                                    .font(.caption)
                                    .foregroundColor(.secondary)
                                Text(user.email)
                                    .font(.body)
                            }
                            Spacer()
                            if true { // verified
                                Label("Vérifié", systemImage: "checkmark.circle.fill")
                                    .font(.caption)
                                    .foregroundColor(.green)
                            }
                        }
                        .contentShape(Rectangle())
                        .onTapGesture { /* Navigate to edit */ }
                    }
                    
                    // Password
                    Section(header: Text("Sécurité")) {
                        NavigationLink {
                            // ChangePasswordView()
                        } label: {
                            SettingsRow(
                                title: "Changer le mot de passe",
                                subtitle: "Mettre à jour votre mot de passe",
                                icon: "lock.fill"
                            ) { }
                        }
                    }
                    
                    // Data & Privacy
                    Section(header: Text("Données & Confidentialité")) {
                        NavigationLink {
                            // ExportDataView()
                        } label: {
                            SettingsRow(
                                title: "Exporter mes données",
                                subtitle: "Télécharger une copie de vos données (RGPD)",
                                icon: "square.and.arrow.up.fill"
                            ) { }
                        }
                        
                        Button(role: .destructive) {
                            // Show delete confirmation
                        } label: {
                            HStack {
                                Image(systemName: "trash.fill")
                                    .foregroundColor(.red)
                                VStack(alignment: .leading, spacing: 2) {
                                    Text("Supprimer mon compte")
                                        .font(.body)
                                    Text("Suppression définitive et irréversible")
                                        .font(.caption)
                                        .foregroundColor(.secondary)
                                }
                            }
                        }
                    }
                }
                .navigationTitle("Compte")
                .navigationBarTitleDisplayMode(.inline)
                .toolbar {
                    ToolbarItem(placement: .navigationBarLeading) {
                        Button("Fermer") { dismiss() }
                    }
                }
            }
        }
    }
}