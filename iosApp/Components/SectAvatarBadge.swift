//
//  SectAvatarBadge.swift
//  SECT iOS
//

import SwiftUI

// MARK: - Avatar Size

enum AvatarSize {
    case xSmall, small, medium, large, xLarge
    
    var dimension: CGFloat {
        switch self {
        case .xSmall: return 24
        case .small: return 32
        case .medium: return 40
        case .large: return 56
        case .xLarge: return 80
        }
    }
    
    var statusSize: CGFloat {
        switch self {
        case .xSmall: return 8
        case .small: return 10
        case .medium: return 12
        case .large: return 16
        case .xLarge: return 20
        }
    }
}

// MARK: - User Status

enum UserStatus {
    case online, busy, away, offline
    
    var color: Color {
        switch self {
        case .online: return .sectSuccess
        case .busy: return .sectError
        case .away: return .sectWarning
        case .offline: return .sectOnSurfaceVariant.opacity(0.4)
        }
    }
}

// MARK: - SectAvatarBadge

struct SectAvatarBadge: View {
    let name: String
    var imageUrl: String? = nil
    var size: AvatarSize = .medium
    var status: UserStatus? = nil
    var onTap: (() -> Void)? = nil
    
    private var initials: String {
        let components = name.split(separator: " ")
        let initials = components.compactMap { $0.first }.prefix(2)
        return String(initials).uppercased()
    }
    
    var body: some View {
        let dimension = size.dimension
        let statusSize = size.statusSize
        
        ZStack {
            // Avatar background
            Circle()
                .fill(Color.sectPrimaryContainer)
                .frame(width: dimension, height: dimension)
            
            // Image or initials
            if let imageUrl = imageUrl, !imageUrl.isEmpty {
                // TODO: AsyncImage for remote image
                Text(initials)
                    .font(initialsFont(for: size))
                    .fontWeight(.bold)
                    .foregroundColor(Color.sectOnPrimaryContainer)
            } else {
                Text(initials)
                    .font(initialsFont(for: size))
                    .fontWeight(.bold)
                    .foregroundColor(Color.sectOnPrimaryContainer)
            }
            
            // Status indicator
            if let status = status {
                Circle()
                    .fill(status.color)
                    .frame(width: statusSize, height: statusSize)
                    .overlay(
                        Circle()
                            .stroke(Color.sectBackground, lineWidth: 2)
                    )
                    .offset(x: dimension / 2 - statusSize / 2, y: dimension / 2 - statusSize / 2)
            }
        }
        .frame(width: dimension, height: dimension)
        .onTapGesture {
            onTap?()
        }
    }
    
    private func initialsFont(for size: AvatarSize) -> Font {
        switch size {
        case .xSmall: return .caption
        case .small: return .footnote
        case .medium: return .title3
        case .large: return .title
        case .xLarge: return .largeTitle
        }
    }
}

// MARK: - SectAvatarBadge with AsyncImage (for production)

struct SectAvatarBadgeAsync: View {
    let name: String
    let imageUrl: String?
    var size: AvatarSize = .medium
    var status: UserStatus? = nil
    var onTap: (() -> Void)? = nil
    
    private var initials: String {
        let components = name.split(separator: " ")
        let initials = components.compactMap { $0.first }.prefix(2)
        return String(initials).uppercase()
    }
    
    var body: some View {
        let dimension = size.dimension
        let statusSize = size.statusSize
        
        Button(action: { onTap?() }) {
            ZStack {
                Circle()
                    .fill(Color.sectPrimaryContainer)
                    .frame(width: dimension, height: dimension)
                
                if let imageUrl = imageUrl, !imageUrl.isEmpty {
                    AsyncImage(url: URL(string: imageUrl)) { phase in
                        switch phase {
                        case .empty:
                            ProgressView()
                                .frame(width: dimension, height: dimension)
                        case .success(let image):
                            image
                                .resizable()
                                .aspectRatio(contentMode: .fill)
                                .frame(width: dimension, height: dimension)
                                .clipShape(Circle())
                        case .failure:
                            Text(initials)
                                .font(initialsFont(for: size))
                                .fontWeight(.bold)
                                .foregroundColor(Color.sectOnPrimaryContainer)
                        @unknown default:
                            Text(initials)
                                .font(initialsFont(for: size))
                                .fontWeight(.bold)
                                .foregroundColor(Color.sectOnPrimaryContainer)
                        }
                    }
                    .frame(width: dimension, height: dimension)
                    .clipShape(Circle())
                } else {
                    Text(initials)
                        .font(initialsFont(for: size))
                        .fontWeight(.bold)
                        .foregroundColor(Color.sectOnPrimaryContainer)
                }
                
                if let status = status {
                    Circle()
                        .fill(status.color)
                        .frame(width: statusSize, height: statusSize)
                        .overlay(
                            Circle()
                                .stroke(Color.sectBackground, lineWidth: 2)
                        )
                        .offset(x: dimension / 2 - statusSize / 2, y: dimension / 2 - statusSize / 2)
                }
            }
        }
        .frame(width: dimension, height: dimension)
    }
    
    private func initialsFont(for size: AvatarSize) -> Font {
        switch size {
        case .xSmall: return .caption
        case .small: return .footnote
        case .medium: return .title3
        case .large: return .title
        case .xLarge: return .largeTitle
        }
    }
}