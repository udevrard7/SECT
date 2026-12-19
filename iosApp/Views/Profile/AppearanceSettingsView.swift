//
//  AppearanceSettingsView.swift
//  SECT iOS
//

import SwiftUI
import shared

struct AppearanceSettingsView: View {
    @StateObject var viewModel: ProfileViewModelWrapper
    @Environment(\.dismiss) var dismiss
    @Environment(\.colorScheme) var colorScheme
    
    var body: some View {
        let uiState = viewModel.uiState
        
        NavigationStack {
            if case .success(let state) = uiState {
                let appearance = state.appearanceSettings
                
                Form {
                    // Theme
                    Section(header: Text("Thème")) {
                        Picker("Mode d'apparence", selection: Binding(
                            get: { appearance?.theme ?? .system },
                            set: { viewModel.updateAppearanceSettings(appearance!.copy(theme: $0)) }
                        )) {
                            ForEach(ThemeMode.allCases, id: \.self) { mode in
                                Label(mode.label, systemImage: mode.icon)
                                    .tag(mode)
                            }
                        }
                    }
                    
                    // Primary Color
                    Section(header: Text("Couleur principale")) {
                        ForEach(["TERRE_CUITE", "OR_SABLE", "VERT_FORET", "BLEU_NUIT"], id: \.self) { colorName in
                            let isSelected = appearance?.primaryColor == colorName
                            let color = colorForName(colorName)
                            
                            Button(action: {
                                viewModel.updateAppearanceSettings(appearance!.copy(primaryColor: colorName))
                            }) {
                                HStack(spacing: 12) {
                                    Circle()
                                        .fill(color)
                                        .frame(width: 28, height: 28)
                                    Text(colorLabel(for: colorName))
                                        .foregroundColor(.primary)
                                    Spacer()
                                    if isSelected {
                                        Image(systemName: "checkmark.circle.fill")
                                            .foregroundColor(.blue)
                                    }
                                }
                            }
                        }
                    }
                    
                    // Font Scale
                    Section(header: Text("Taille du texte")) {
                        VStack(alignment: .leading, spacing: 12) {
                            Text("Taille: \(Int((appearance?.fontScale ?? 1.0) * 100))%")
                                .font(.subheadline)
                                .foregroundColor(.secondary)
                            
                            Slider(
                                value: Binding(
                                    get: { appearance?.fontScale ?? 1.0 },
                                    set: { viewModel.updateAppearanceSettings(appearance!.copy(fontScale: $0)) }
                                ),
                                in: 0.85...1.3,
                                step: 0.05
                            ) {
                                Text("Taille du texte")
                            } minimumValueLabel: {
                                Text("85%").font(.caption).foregroundColor(.secondary)
                            } maximumValueLabel: {
                                Text("130%").font(.caption).foregroundColor(.secondary)
                            }
                            
                            Text("85% ────────────────── 130%")
                                .font(.caption2)
                                .foregroundColor(.secondary)
                                .frame(maxWidth: .infinity, alignment: .center)
                        }
                        .padding(.vertical, 8)
                    }
                    
                    // Compact Mode
                    Section {
                        ToggleRow(
                            label: "Mode compact",
                            subtitle: "Réduit les espacements pour plus de contenu",
                            checked: Binding(
                                get: { appearance?.compactMode ?? false },
                                set: { viewModel.updateAppearanceSettings(appearance!.copy(compactMode: $0)) }
                            )
                        )
                    }
                    
                    // Accessibility
                    Section(header: Text("Accessibilité")) {
                        ToggleRow(
                            label: "Réduire les animations",
                            subtitle: "Désactive les transitions et effets visuels",
                            checked: Binding(
                                get: { appearance?.reducedMotion ?? false },
                                set: { viewModel.updateAppearanceSettings(appearance!.copy(reducedMotion: $0)) }
                            )
                        )
                        
                        ToggleRow(
                            label: "Contraste élevé",
                            subtitle: "Augmente le contraste pour meilleure lisibilité",
                            checked: Binding(
                                get: { appearance?.highContrast ?? false },
                                set: { viewModel.updateAppearanceSettings(appearance!.copy(highContrast: $0)) }
                            )
                        )
                    }
                    
                    // Language
                    Section(header: Text("Langue")) {
                        ForEach(["fr", "en"], id: \.self) { code in
                            let label = code == "fr" ? "Français" : "English"
                            let isSelected = appearance?.language == code
                            
                            Button(action: {
                                viewModel.updateAppearanceSettings(appearance!.copy(language: code))
                            }) {
                                HStack {
                                    Text(label)
                                    Spacer()
                                    if isSelected {
                                        Image(systemName: "checkmark")
                                            .foregroundColor(.blue)
                                    }
                                }
                            }
                        }
                    }
                }
                .navigationTitle("Apparence")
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

// MARK: - Helpers

private func colorForName(_ name: String) -> Color {
    switch name {
    case "TERRE_CUITE": return Color(hex: 0xC85C3A)
    case "OR_SABLE": return Color(hex: 0xD4A017)
    case "VERT_FORET": return Color(hex: 0x2D6A4F)
    case "BLEU_NUIT": return Color(hex: 0x1D3A5C)
    default: return .blue
    }
}

private func colorLabel(for name: String) -> String {
    switch name {
    case "TERRE_CUITE": return "Terre Cuite"
    case "OR_SABLE": return "Or Sable"
    case "VERT_FORET": return "Vert Forêt"
    case "BLEU_NUIT": return "Bleu Nuit"
    default: return name
    }
}