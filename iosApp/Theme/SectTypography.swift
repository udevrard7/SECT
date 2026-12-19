//
//  SectTypography.swift
//  SECT iOS
//

import SwiftUI

// MARK: - Font Families

enum SectFontFamily {
    static let `default` = Font.system(.body, design: .default)
    static let monospace = Font.system(.body, design: .monospaced)
    static let rounded = Font.system(.body, design: .rounded)
    static let serif = Font.system(.body, design: .serif)
}

// MARK: - Text Styles (Material 3 aligned)

extension Font {
    // Display
    static let sectDisplayLarge = Font.system(size: 57, weight: .bold, design: .default).leading(64).tracking(-0.25)
    static let sectDisplayMedium = Font.system(size: 45, weight: .bold, design: .default).leading(52)
    static let sectDisplaySmall = Font.system(size: 36, weight: .bold, design: .default).leading(44)
    
    // Headline
    static let sectHeadlineLarge = Font.system(size: 32, weight: .bold, design: .default).leading(40)
    static let sectHeadlineMedium = Font.system(size: 28, weight: .semibold, design: .default).leading(36)
    static let sectHeadlineSmall = Font.system(size: 24, weight: .semibold, design: .default).leading(32)
    
    // Title
    static let sectTitleLarge = Font.system(size: 22, weight: .semibold, design: .default).leading(28)
    static let sectTitleMedium = Font.system(size: 18, weight: .medium, design: .default).leading(24).tracking(0.15)
    static let sectTitleSmall = Font.system(size: 16, weight: .medium, design: .default).leading(24).tracking(0.1)
    
    // Body
    static let sectBodyLarge = Font.system(size: 16, weight: .regular, design: .default).leading(24).tracking(0.5)
    static let sectBodyMedium = Font.system(size: 14, weight: .regular, design: .default).leading(20).tracking(0.25)
    static let sectBodySmall = Font.system(size: 12, weight: .regular, design: .default).leading(16).tracking(0.4)
    
    // Label
    static let sectLabelLarge = Font.system(size: 14, weight: .medium, design: .default).leading(20).tracking(0.1)
    static let sectLabelMedium = Font.system(size: 12, weight: .medium, design: .default).leading(16).tracking(0.5)
    static let sectLabelSmall = Font.system(size: 11, weight: .medium, design: .default).leading(16).tracking(0.5)
    
    // Semantic aliases
    static let sectScreenTitle = Font.system(size: 24, weight: .bold, design: .default).leading(32)
    static let sectSectionTitle = Font.system(size: 22, weight: .semibold, design: .default).leading(28)
    static let sectCardTitle = Font.system(size: 18, weight: .medium, design: .default).leading(24)
    static let sectCardSubtitle = Font.system(size: 14, weight: .regular, design: .default).leading(20)
    static let sectParagraph = Font.system(size: 16, weight: .regular, design: .default).leading(24)
    static let sectCaption = Font.system(size: 12, weight: .regular, design: .default).leading(16)
    static let sectButton = Font.system(size: 14, weight: .medium, design: .default).leading(20).tracking(0.1)
    static let sectTab = Font.system(size: 12, weight: .medium, design: .default).leading(16).tracking(0.5)
    static let sectChip = Font.system(size: 11, weight: .medium, design: .default).leading(16).tracking(0.5)
    static let sectInputLabel = Font.system(size: 12, weight: .medium, design: .default).leading(16)
    static let sectInputValue = Font.system(size: 16, weight: .regular, design: .default).leading(24)
    static let sectError = Font.system(size: 12, weight: .regular, design: .default).leading(16)
    static let sectSuccess = Font.system(size: 12, weight: .regular, design: .default).leading(16)
    static let sectCode = Font.system(size: 14, weight: .regular, design: .monospaced).leading(20)
}

// MARK: - Text Style Extensions

extension View {
    func sectFont(_ font: Font) -> some View {
        self.font(font)
    }
    
    func sectDisplayLarge() -> some View { font(.sectDisplayLarge) }
    func sectDisplayMedium() -> some View { font(.sectDisplayMedium) }
    func sectDisplaySmall() -> some View { font(.sectDisplaySmall) }
    func sectHeadlineLarge() -> some View { font(.sectHeadlineLarge) }
    func sectHeadlineMedium() -> some View { font(.sectHeadlineMedium) }
    func sectHeadlineSmall() -> some View { font(.sectHeadlineSmall) }
    func sectTitleLarge() -> some View { font(.sectTitleLarge) }
    func sectTitleMedium() -> some View { font(.sectTitleMedium) }
    func sectTitleSmall() -> some View { font(.sectTitleSmall) }
    func sectBodyLarge() -> some View { font(.sectBodyLarge) }
    func sectBodyMedium() -> some View { font(.sectBodyMedium) }
    func sectBodySmall() -> some View { font(.sectBodySmall) }
    func sectLabelLarge() -> some View { font(.sectLabelLarge) }
    func sectLabelMedium() -> some View { font(.sectLabelMedium) }
    func sectLabelSmall() -> some View { font(.sectLabelSmall) }
    func sectButton() -> some View { font(.sectButton) }
    func sectTab() -> some View { font(.sectTab) }
    func sectCaption() -> some View { font(.sectCaption) }
    func sectCode() -> some View { font(.sectCode) }
}