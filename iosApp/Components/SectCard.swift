//
//  SectCard.swift
//  SECT iOS
//

import SwiftUI

// MARK: - Card Variant

enum SectCardVariant {
    case elevated
    case filled
    case outlined
    case glass
}

// MARK: - Card Colors

struct SectCardColors {
    let containerColor: Color
    let contentColor: Color
    
    static let elevated = SectCardColors(
        containerColor: .sectSurface,
        contentColor: .sectOnSurface
    )
    
    static let filled = SectCardColors(
        containerColor: .sectSurfaceVariant,
        contentColor: .sectOnSurfaceVariant
    )
    
    static let outlined = SectCardColors(
        containerColor: .sectSurface,
        contentColor: .sectOnSurface
    )
    
    static let glass = SectCardColors(
        containerColor: .sectSurface.opacity(0.8),
        contentColor: .sectOnSurface
    )
}

// MARK: - SectCard

struct SectCard<Content: View>: View {
    let content: Content
    var variant: SectCardVariant = .elevated
    var onTap: (() -> Void)? = nil
    var colors: SectCardColors? = nil
    var shadow: Color = .black.opacity(0.1)
    var cornerRadius: CGFloat = 16
    var borderColor: Color = .clear
    var borderWidth: CGFloat = 0
    
    @Environment(\.colorScheme) var colorScheme
    
    private var resolvedColors: SectCardColors {
        colors ?? colorsForVariant(variant)
    }
    
    private func colorsForVariant(_ variant: SectCardVariant) -> SectCardColors {
        switch variant {
        case .elevated: return .elevated
        case .filled: return .filled
        case .outlined: return .outlined
        case .glass: return .glass
        }
    }
    
    private var resolvedShadow: Color {
        if variant == .outlined { return Color.clear }
        return shadow
    }
    
    private var resolvedBorder: (Color, CGFloat) {
        if variant == .outlined {
            return (Color.sectOutline, 1.5)
        }
        return (borderColor, borderWidth)
    }
    
    init(
        variant: SectCardVariant = .elevated,
        onTap: (() -> Void)? = nil,
        colors: SectCardColors? = nil,
        shadow: Color = .black.opacity(0.1),
        cornerRadius: CGFloat = 16,
        borderColor: Color = .clear,
        borderWidth: CGFloat = 0,
        @ViewBuilder content: () -> Content
    ) {
        self.variant = variant
        self.onTap = onTap
        self.colors = colors
        self.shadow = shadow
        self.cornerRadius = cornerRadius
        self.borderColor = borderColor
        self.borderWidth = borderWidth
        self.content = content()
    }
    
    var body: some View {
        Group {
            if let onTap = onTap {
                Button(action: onTap) {
                    cardContent
                }
                .buttonStyle(CardButtonStyle(
                    colors: resolvedColors,
                    shadow: resolvedShadow,
                    cornerRadius: cornerRadius,
                    border: resolvedBorder
                ))
            } else {
                cardContent
            }
        }
    }
    
    private var cardContent: some View {
        content
            .padding()
            .background(resolvedColors.containerColor)
            .foregroundColor(resolvedColors.contentColor)
            .clipShape(RoundedRectangle(cornerRadius: cornerRadius))
            .overlay(
                RoundedRectangle(cornerRadius: cornerRadius)
                    .stroke(resolvedBorder.0, lineWidth: resolvedBorder.1)
            )
            .shadow(
                color: variant == .outlined ? Color.clear : Color.black.opacity(0.1),
                radius: 8,
                x: 0, y: 4
            )
    }
    
    private var resolvedBorder: (Color, CGFloat) {
        if variant == .outlined {
            return (Color.sectOutline, 1.5)
        }
        return (Color.clear, 0)
    }
}

// MARK: - Card Button Style

struct CardButtonStyle: ButtonStyle {
    let colors: SectCardColors
    let shadow: Color
    let cornerRadius: CGFloat
    let border: (Color, CGFloat)
    
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .background(colors.containerColor)
            .clipShape(RoundedRectangle(cornerRadius: 16))
            .overlay(
                RoundedRectangle(cornerRadius: 16)
                    .stroke(border.0, lineWidth: border.1)
            )
            .shadow(
                color: border.0 == .clear ? Color.black.opacity(0.1) : Color.clear,
                radius: border.0 == .clear ? 8 : 0,
                x: 0, y: border.0 == .clear ? 4 : 0
            )
            .scaleEffect(configuration.isPressed ? 0.98 : 1.0)
            .animation(.easeInOut(duration: 0.1), value: configuration.isPressed)
    }
}

// MARK: - SectStructuredCard

struct SectStructuredCard<Content: View>: View {
    let variant: SectCardVariant
    let header: (() -> View)?
    let media: (() -> View)?
    let content: (() -> View)?
    let actions: (() -> View)?
    let footer: (() -> View)?
    let showDividers: Bool
    let padding: Bool
    
    init(
        variant: SectCardVariant = .elevated,
        showDividers: Bool = true,
        padding: Bool = true,
        @ViewBuilder header: @escaping () -> View = { EmptyView() },
        @ViewBuilder media: @escaping () -> View = { EmptyView() },
        @ViewBuilder content: @escaping () -> View = { EmptyView() },
        @ViewBuilder actions: @escaping () -> View = { EmptyView() },
        @ViewBuilder footer: @escaping () -> View = { EmptyView() }
    ) {
        self.variant = variant
        self.showDividers = showDividers
        self.padding = padding
        self.header = header
        self.media = media
        self.content = content
        self.actions = actions
        self.footer = footer
    }
    
    private var palette: Color {
        Color.sectColors()
    }
    
    var body: some View {
        SectCard(variant: variant) {
            VStack(spacing: 0) {
                if let header = header {
                    header()
                        .padding(padding ? 16 : 0)
                    if showDividers && (media != nil || content != nil || actions != nil || footer != nil) {
                        Divider().padding(.horizontal, padding ? 16 : 0)
                    }
                }
                
                if let media = media {
                    media()
                    if showDividers && (content != nil || actions != nil || footer != nil) {
                        Divider()
                    }
                }
                
                if let content = content {
                    content()
                        .padding(padding ? 16 : 0)
                    if showDividers && (actions != nil || footer != nil) {
                        Divider().padding(.horizontal, padding ? 16 : 0)
                    }
                }
                
                if let actions = actions {
                    HStack {
                        Spacer()
                        actions()
                    }
                    .padding(padding ? 16 : 0)
                    if showDividers && footer != nil {
                        Divider().padding(.horizontal, padding ? 16 : 0)
                    }
                }
                
                if let footer = footer {
                    footer()
                        .padding(padding ? 16 : 0)
                }
            }
        }
    }
}

// MARK: - SectStatCard

struct SectStatCard: View {
    let value: String
    let label: String
    var icon: Image
    var trend: Trend?
    var modifier: ViewModifier = EmptyModifier()
    
    struct Trend {
        let isPositive: Bool
        let label: String
    }
    
    @Environment(\.colorScheme) var colorScheme
    
    var body: some View {
        let palette = Color.sectColors()
        
        VStack(spacing: 4) {
            icon
                .font(.system(size: 24))
                .foregroundColor(palette.sectPrimary)
            
            Text(value)
                .font(.title2.bold())
                .foregroundColor(Color.sectOnSurface)
            
            Text(label)
                .font(.caption)
                .foregroundColor(Color.sectOnSurfaceVariant)
            
            if let trend = trend {
                HStack(spacing: 2) {
                    Image(systemName: trend.isPositive ? "arrow.up" : "arrow.down")
                        .font(.caption2.bold())
                    Text(trend.label)
                        .font(.caption2)
                }
                .foregroundColor(trend.isPositive ? .sectSuccess : .sectError)
            }
        }
        .frame(maxWidth: .infinity)
        .frame(height: 100)
        .padding(12)
        .background(Color.sectSurface)
        .clipShape(RoundedRectangle(cornerRadius: 16))
        .shadow(color: .black.opacity(0.1), radius: 8, x: 0, y: 4)
    }
}

// MARK: - SectGlassCard

struct SectGlassCard<Content: View>: View {
    let content: Content
    var onTap: (() -> Void)? = nil
    var cornerRadius: CGFloat = 16
    
    init(onTap: (() -> Void)? = nil, cornerRadius: CGFloat = 16, @ViewBuilder content: () -> Content) {
        self.onTap = onTap
        self.cornerRadius = cornerRadius
        self.content = content()
    }
    
    let onTap: (() -> Void)?
    let cornerRadius: CGFloat
    let content: Content
    
    var body: some View {
        let palette = Color.sectColors()
        
        if let onTap = onTap {
            Button(action: onTap) {
                glassContent
            }
            .buttonStyle(PlainButtonStyle())
        } else {
            glassContent
        }
    }
    
    private var glassContent: some View {
        ZStack {
            RoundedRectangle(cornerRadius: cornerRadius)
                .fill(Color.sectSurface.opacity(0.7))
                .background(.ultraThinMaterial)
                .clipShape(RoundedRectangle(cornerRadius: cornerRadius))
            
            content
                .padding(16)
        }
    }
}