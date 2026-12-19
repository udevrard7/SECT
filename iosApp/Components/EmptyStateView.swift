//
//  EmptyStateView.swift
//  SECT iOS
//

import SwiftUI

// MARK: - EmptyStateView

struct EmptyStateView: View {
    let icon: String
    let title: String
    let subtitle: String
    var actionText: String? = nil
    var action: (() -> Void)? = nil
    var iconColor: Color = .sectOnSurfaceVariant
    var backgroundColor: Color = .sectBackground
    
    var body: some View {
        VStack(spacing: 16) {
            Image(systemName: icon)
                .font(.system(size: 48, weight: .light))
                .foregroundColor(iconColor.opacity(0.5))
            
            Text(title)
                .font(.title2.bold())
                .foregroundColor(Color.sectOnSurface)
                .multilineTextAlignment(.center)
            
            Text(subtitle)
                .font(.body)
                .foregroundColor(Color.sectOnSurfaceVariant)
                .multilineTextAlignment(.center)
                .padding(.horizontal, 32)
            
            if let actionText = actionText, let action = action {
                SectButton(
                    title: actionText,
                    onClick: action,
                    variant: .outlined,
                    size: .medium
                )
                .padding(.top, 8)
            }
        }
        .frame(maxWidth: .infinity, maxHeight: .infinity)
        .padding(24)
        .background(backgroundColor)
    }
}

// MARK: - EmptyState Presets

extension EmptyStateView {
    static func noResults(searchText: String? = nil, action: (() -> Void)? = nil) -> EmptyStateView {
        EmptyStateView(
            icon: searchText != nil ? "magnifyingglass" : "tray",
            title: searchText != nil ? "Aucun résultat" : "Aucun élément",
            subtitle: searchText != nil 
                ? "Essayez d'autres termes de recherche" 
                : "Les éléments apparaîtront ici",
            actionText: searchText != nil ? "Effacer la recherche" : nil,
            action: action
        )
    }
    
    static func noConnection(action: @escaping () -> Void) -> EmptyStateView {
        EmptyStateView(
            icon: "wifi.slash",
            title: "Hors ligne",
            subtitle: "Vérifiez votre connexion internet",
            actionText: "Réessayer",
            action: action
        )
    }
    
    static func noData(
        icon: String = "tray",
        title: String,
        subtitle: String,
        actionText: String? = nil,
        action: (() -> Void)? = nil
    ) -> EmptyStateView {
        EmptyStateView(
            icon: icon,
            title: title,
            subtitle: subtitle,
            actionText: actionText,
            action: action
        )
    }
    
    static func firstLaunch(
        title: String,
        subtitle: String,
        actionText: String,
        action: @escaping () -> Void
    ) -> EmptyStateView {
        EmptyStateView(
            icon: "sparkles",
            title: title,
            subtitle: subtitle,
            actionText: actionText,
            action: action
        )
    }
    
    static func error(message: String, retry: @escaping () -> Void) -> EmptyStateView {
        EmptyStateView(
            icon: "exclamationmark.triangle",
            title: "Erreur",
            subtitle: message,
            actionText: "Réessayer",
            action: retry,
            iconColor: .sectError
        )
    }
}