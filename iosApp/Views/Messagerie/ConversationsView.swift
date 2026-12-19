//
//  ConversationsView.swift
//  SECT iOS
//

import SwiftUI
import shared

struct MessagerieView: View {
    @StateObject var viewModel: MessagerieViewModelWrapper
    @EnvironmentObject var router: AppRouter
    @EnvironmentObject var alertManager: AlertManager
    
    @State private var searchText = ""
    @State private var selectedFilter: ConversationType? = nil
    
    var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                // Search bar
                SectTextField(
                    title: nil,
                    text: $searchText,
                    placeholder: "Rechercher conversations...",
                    leadingIcon: Image(systemName: "magnifyingglass")
                )
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
                
                // Filter chips
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        FilterChip(
                            label: "Toutes",
                            isSelected: selectedFilter == nil,
                            onTap: { selectedFilter = nil }
                        )
                        ForEach(ConversationType.allCases.filter { $0 != .ia && $0 != .support }, id: \.self) { type in
                            FilterChip(
                                label: type.label,
                                isSelected: selectedFilter == type,
                                onTap: { selectedFilter = type }
                            )
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 8)
                }
                .background(Color.sectSurface)
                
                // Conversations list
                List {
                    ForEach(viewModel.conversations) { conversation in
                        ConversationRow(
                            conversation: conversation,
                            onTap: { router.navigate(to: .conversation(conversationId: conversation.id)) }
                        )
                        .listRowSeparator(.hidden)
                        .listRowInsets(EdgeInsets(top: 6, leading: 16, bottom: 6, trailing: 16))
                    }
                }
                .listStyle(.plain)
                .refreshable {
                    viewModel.refreshConversations()
                }
            }
            .navigationTitle("Messagerie")
            .toolbar {
                ToolbarItem(placement: .navigationBarLeading) {
                    // SSE status indicator
                    Circle()
                        .fill(viewModel.sseConnected ? Color.sectSuccess : Color.sectError)
                        .frame(width: 8, height: 8)
                }
                ToolbarItem(placement: .navigationBarTrailing) {
                    Menu {
                        Button("Nouvelle discussion") { /* Navigate to create */ }
                        Button("Assistant IA") { viewModel.openIAPrivate() }
                    } label: {
                        Image(systemName: "plus")
                            .font(.title2)
                            .foregroundColor(.sectPrimary)
                    }
                }
            }
            .navigationTitle("Messagerie")
        }
    }
}

struct ConversationRow: View {
    let conversation: Conversation
    let onTap: () -> Void
    
    var body: some View {
        let palette = Color.sectColors()
        let statusColor = conversation.type.color
        let lastMsg = conversation.lastMessage
        
        Button(action: onTap) {
            HStack(spacing: 12) {
                // Avatar
                ZStack {
                    Circle()
                        .fill(statusColor.opacity(0.15))
                        .frame(width: 48, height: 48)
                    
                    if let imageUrl = conversation.displayImage {
                        // AsyncImage
                    } else {
                        Image(systemName: conversation.type.icon)
                            .font(.system(size: 22, weight: .medium))
                            .foregroundColor(statusColor)
                    }
                }
                .frame(width: 48, height: 48)
                
                VStack(alignment: .leading, spacing: 4) {
                    HStack {
                        Text(conversation.displayName)
                            .font(.body.weight(.medium))
                            .foregroundColor(.sectOnSurface)
                            .lineLimit(1)
                        
                        if let lastMsg = lastMsg {
                            Text(lastMsg.displayTime)
                                .font(.caption)
                                .foregroundColor(.sectOnSurfaceVariant)
                        }
                    }
                    
                    if let lastMsg = lastMsg {
                        HStack {
                            if lastMsg.isOwn {
                                Image(systemName: "checkmark.circle.fill")
                                    .font(.caption)
                                    .foregroundColor(.sectPrimary)
                            }
                            
                            Text(lastMsg.preview)
                                .font(.subheadline)
                                .foregroundColor(.sectOnSurfaceVariant)
                                .lineLimit(1)
                        }
                    }
                    
                    // Badges
                    HStack(spacing: 4) {
                        if conversation.unreadCount > 0 {
                            Text("\(conversation.unreadCount)")
                                .font(.caption2.bold())
                                .foregroundColor(.white)
                                .padding(.horizontal, 6)
                                .padding(.vertical, 2)
                                .background(Color.sectError)
                                .clipShape(Capsule())
                        }
                        
                        if conversation.muted {
                            Image(systemName: "bell.slash.fill")
                                .font(.caption)
                                .foregroundColor(.sectOnSurfaceVariant.opacity(0.5))
                        }
                    }
                }
            }
            .padding(.vertical, 8)
            .contentShape(Rectangle())
        }
    }
    
    private var statusColor: Color {
        switch conversation.type {
        case .classe: return .sectPrimary
        case .promo: return .sectTertiary
        case .dm: return .sectSecondary
        case .ia: return .sectInfo
        case .groupe: return .sectWarning
        case .support: return .sectError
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