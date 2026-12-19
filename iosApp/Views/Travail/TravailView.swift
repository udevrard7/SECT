//
//  TravailView.swift
//  SECT iOS
//

import SwiftUI
import shared

struct TravailView: View {
    @StateObject var viewModel: TravailViewModelWrapper = TravailViewModelWrapper()
    @EnvironmentObject var router: AppRouter
    @EnvironmentObject var alertManager: AlertManager
    
    @State private var selectedTab = 0 // 0: Épreuves, 1: Devoirs
    
    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                // Custom Tab Bar
                HStack(spacing: 0) {
                    TabButton(title: "Épreuves", icon: "book.fill", isSelected: selectedTab == 0) {
                        withAnimation(.spring(response: 0.3, dampingFraction: 0.7)) {
                            selectedTab = 0
                        }
                    }
                    TabButton(title: "Devoirs", icon: "doc.text.fill", isSelected: selectedTab == 1) {
                        withAnimation(.spring(response: 0.3, dampingFraction: 0.7)) {
                            selectedTab = 1
                        }
                    }
                }
                .background(Color.sectSurface)
                .overlay(Divider(), alignment: .bottom)
                
                // Content
                TabView(selection: $selectedTab) {
                    EpreuvesView(viewModel: viewModel)
                        .tag(0)
                    
                    DevoirsView(viewModel: viewModel)
                        .tag(1)
                }
                .tabViewStyle(.page(indexDisplayMode: .never))
            }
            .navigationTitle("Travail")
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    Text("Travail")
                        .font(.headline.bold())
                        .foregroundColor(.sectOnSurface)
                }
                ToolbarItem(placement: .navigationBarTrailing) {
                    if router.currentUserRole == .enseignant {
                        Menu {
                            Button("Créer une épreuve") { router.navigate(to: .epreuveCreate) }
                            Button("Créer un devoir") { router.navigate(to: .devoirCreate) }
                        } label: {
                            Image(systemName: "plus")
                                .font(.title2)
                                .foregroundColor(.sectPrimary)
                        }
                    }
                }
            }
        }
    }
}

struct TabButton: View {
    let title: String
    let icon: String
    let isSelected: Bool
    let action: () -> Void
    
    var body: some View {
        Button(action: action) {
            VStack(spacing: 4) {
                Image(systemName: icon)
                    .font(.system(size: 22, weight: .medium))
                    .foregroundColor(.sectPrimary)
                
                Text(title)
                    .font(.subheadline.weight(.medium))
                    .foregroundColor(.sectPrimary)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 12)
            .background(
                RoundedRectangle(cornerRadius: 12)
                    .fill(Color.sectPrimary.opacity(0.1))
                    .padding(.horizontal, 8)
                    .opacity(1)
            )
            .padding(.horizontal, 4)
        }
    }
}