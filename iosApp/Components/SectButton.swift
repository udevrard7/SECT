//
//  SectButton.swift
//  SECT iOS
//

import SwiftUI

// MARK: - Button Variant

enum SectButtonVariant {
    case filled
    case filledTonal
    case outlined
    case text
    case elevated
}

enum SectButtonSize {
    case small
    case medium
    case large
}

// MARK: - Button Colors

struct SectButtonColors {
    let containerColor: Color
    let contentColor: Color
    let disabledContainerColor: Color
    let disabledContentColor: Color
    
    static let filled = SectButtonColors(
        containerColor: .sectPrimary,
        contentColor: .sectOnPrimary,
        disabledContainerColor: .sectSurfaceContainerHigh,
        disabledContentColor: .sectOnSurfaceVariant.opacity(0.38)
    )
    
    static let filledTonal = SectButtonColors(
        containerColor: .sectSecondaryContainer,
        contentColor: .sectOnSecondaryContainer,
        disabledContainerColor: .sectSurfaceContainerHigh,
        disabledContentColor: .sectOnSurfaceVariant.opacity(0.38)
    )
    
    static let outlined = SectButtonColors(
        containerColor: .clear,
        contentColor: .sectPrimary,
        disabledContainerColor: .clear,
        disabledContentColor: .sectOnSurfaceVariant.opacity(0.38)
    )
    
    static let text = SectButtonColors(
        containerColor: .clear,
        contentColor: .sectPrimary,
        disabledContainerColor: .clear,
        disabledContentColor: .sectOnSurfaceVariant.opacity(0.38)
    )
    
    static let elevated = SectButtonColors(
        containerColor: .sectSurface,
        contentColor: .sectPrimary,
        disabledContainerColor: .sectSurfaceContainerHigh,
        disabledContentColor: .sectOnSurfaceVariant.opacity(0.38)
    )
}

// MARK: - SectButton

struct SectButton: View {
    let title: String
    let action: () -> Void
    var variant: SectButtonVariant = .filled
    var size: SectButtonSize = .medium
    var leadingIcon: Image? = nil
    var trailingIcon: Image? = nil
    var isLoading: Bool = false
    var isEnabled: Bool = true
    var isFullWidth: Bool = false
    var colors: SectButtonColors? = nil
    var hapticStyle: HapticImpactStyle = .light
    
    @Environment(\.colorScheme) var colorScheme
    
    private var resolvedColors: SectButtonColors {
        colors ?? colorsForVariant(variant)
    }
    
    private func colorsForVariant(_ variant: SectButtonVariant) -> SectButtonColors {
        switch variant {
        case .filled: return .filled
        case .filledTonal: return .filledTonal
        case .outlined: return .outlined
        case .text: return .text
        case .elevated: return .elevated
        }
    }
    
    private var buttonHeight: CGFloat {
        switch size {
        case .small: return 36
        case .medium: return 48
        case .large: return 56
        }
    }
    
    private var horizontalPadding: CGFloat {
        switch size {
        case .small: return 12
        case .medium: return 16
        case .large: return 24
        }
    }
    
    private var iconSize: CGFloat {
        switch size {
        case .small: return 16
        case .medium: return 20
        case .large: return 24
        }
    }
    
    private var font: Font {
        switch size {
        case .small: return .sectLabelSmall
        case .medium: return .sectButton
        case .large: return .sectLabelLarge
        }
    }
    
    var body: some View {
        Button(action: {
            if isEnabled && !isLoading {
                Haptics.shared.impact(style: hapticStyle)
                action()
            }
        }) {
            HStack(spacing: 8) {
                if isLoading {
                    ProgressView()
                        .progressViewStyle(CircularProgressViewStyle(tint: resolvedColors.contentColor))
                        .scaleEffect(0.8)
                        .frame(width: iconSize, height: iconSize)
                } else {
                    leadingIcon?
                        .font(.system(size: iconSize, weight: .medium))
                        .foregroundColor(resolvedColors.contentColor)
                    
                    Text(title)
                        .font(font)
                        .foregroundColor(resolvedColors.contentColor)
                        .lineLimit(1)
                    
                    trailingIcon?
                        .font(.system(size: iconSize, weight: .medium))
                        .foregroundColor(resolvedColors.contentColor)
                }
            }
            .frame(maxWidth: isFullWidth ? .infinity : nil)
            .frame(height: buttonHeight)
            .padding(.horizontal, horizontalPadding)
        }
        .buttonStyle(SectButtonStyle(
            colors: resolvedColors,
            variant: variant,
            shape: RoundedRectangle(cornerRadius: 8),
            isEnabled: isEnabled && !isLoading
        ))
        .disabled(!isEnabled || isLoading)
        .opacity(isEnabled ? 1.0 : 0.6)
    }
    
    private var iconSize: CGFloat {
        switch size {
        case .small: return 16
        case .medium: return 20
        case .large: return 24
        }
    }
}

// MARK: - Button Style

struct SectButtonStyle: ButtonStyle {
    let colors: SectButtonColors
    let variant: SectButtonVariant
    let shape: RoundedRectangle
    let isEnabled: Bool
    
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .background(
                backgroundColor(configuration.isPressed)
            )
            .clipShape(RoundedRectangle(cornerRadius: 8))
            .overlay(
                RoundedRectangle(cornerRadius: 8)
                    .stroke(borderColor, lineWidth: variant == .outlined ? 1.5 : 0)
            )
            .scaleEffect(configuration.isPressed ? 0.98 : 1.0)
            .animation(.easeInOut(duration: 0.1), value: configuration.isPressed)
            .shadow(
                color: shadowColor,
                radius: shadowRadius,
                x: 0,
                y: shadowY
            )
    }
    
    private func backgroundColor(_ isPressed: Bool) -> Color {
        if variant == .outlined || variant == .text {
            return isPressed ? Color.sectPrimary.opacity(0.1) : Color.clear
        } else if variant == .elevated {
            return isPressed ? Color.sectPrimaryContainer : Color.sectSurface
        } else {
            return isPressed ? Color.sectPrimaryVariant : colors.containerColor
        }
    }
    
    private var borderColor: Color {
        if variant == .outlined {
            return Color.sectPrimary
        }
        return Color.clear
    }
    
    private var shadowColor: Color {
        if variant == .elevated || variant == .filled {
            return Color.black.opacity(0.15)
        }
        return Color.clear
    }
    
    private var shadowRadius: CGFloat {
        if variant == .elevated || variant == .filled { return 4 }
        return 0
    }
    
    private var shadowY: CGFloat {
        if variant == .elevated || variant == .filled { return 2 }
        return 0
    }
}

// MARK: - SectIconButton

struct SectIconButton: View {
    let action: () -> Void
    var icon: Image
    var variant: IconButtonVariant = .standard
    var size: IconButtonSize = .medium
    var isEnabled: Bool = true
    var accessibilityLabel: String
    var hapticStyle: HapticImpactStyle = .light
    
    enum IconButtonVariant {
        case standard
        case filled
        case fab
        case fabMini
        case text
    }
    
    enum IconButtonSize {
        case small
        case medium
        case large
    }
    
    @Environment(\.colorScheme) var colorScheme
    
    private var buttonSize: CGFloat {
        switch (variant, size) {
        case (.fab, _): return 56
        case (.fabMini, _): return 40
        case (_, .small): return 36
        case (_, .medium): return 48
        case (_, .large): return 56
        }
    }
    
    private var iconSize: CGFloat {
        switch size {
        case .small: return 18
        case .medium: return 24
        case .large: return 32
        }
    }
    
    var body: some View {
        Button(action: {
            if isEnabled {
                Haptics.shared.impact(style: hapticStyle)
                action()
            }
        }) {
            icon
                .font(.system(size: iconSize, weight: .medium))
                .foregroundColor(foregroundColor)
                .frame(width: buttonSize, height: buttonSize)
        }
        .buttonStyle(IconButtonStyle(
            variant: variant,
            isEnabled: isEnabled,
            shape: variant == .fab || variant == .fabMini ? Circle() : Circle()
        ))
        .disabled(!isEnabled)
        .accessibilityLabel(accessibilityLabel)
    }
    
    private var foregroundColor: Color {
        switch variant {
        case .standard: return .sectOnSurface
        case .filled: return .sectOnPrimary
        case .fab, .fabMini: return .sectOnPrimary
        case .text: return .sectPrimary
        }
    }
    
    private var backgroundColor: Color {
        switch variant {
        case .standard: return .sectSurfaceContainer
        case .filled: return .sectPrimary
        case .fab, .fabMini: return .sectPrimary
        case .text: return .clear
        }
    }
}

// MARK: - IconButtonStyle

struct IconButtonStyle: ButtonStyle {
    let variant: SectIconButton.IconButtonVariant
    let isEnabled: Bool
    let shape: Shape
    
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .background(
                configuration.isPressed
                ? Color.sectPrimary.opacity(0.1)
                : Color.sectSurfaceContainer
            )
            .clipShape(shape)
            .scaleEffect(configuration.isPressed ? 0.95 : 1.0)
            .animation(.easeInOut(duration: 0.1), value: configuration.isPressed)
            .shadow(
                color: variant == .fab || variant == .fabMini ? Color.black.opacity(0.2) : Color.clear,
                radius: variant == .fab || variant == .fabMini ? 8 : 0,
                x: 0, y: 4
            )
    }
}