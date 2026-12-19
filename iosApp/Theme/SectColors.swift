//
//  SectColors.swift
//  SECT iOS
//

import SwiftUI

// MARK: - Color Extensions

extension Color {
    init(hex: UInt, alpha: Double = 1.0) {
        self.init(
            .sRGB,
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255,
            opacity: alpha
        )
    }
}

// MARK: - Light Theme (Savane au lever du jour)

extension Color {
    // Primary - Terre Cuite
    static let sectPrimary = Color(hex: 0xC85C3A)
    static let sectPrimaryVariant = Color(hex: 0xA64428)
    static let sectOnPrimary = Color.white
    static let sectPrimaryContainer = Color(hex: 0xFFE5DD)
    static let sectOnPrimaryContainer = Color(hex: 0x4A1E12)
    
    // Secondary - Or Sable
    static let sectSecondary = Color(hex: 0xD4A017)
    static let sectSecondaryVariant = Color(hex: 0xB8860B)
    static let sectOnSecondary = Color(hex: 0x1D1800)
    static let sectSecondaryContainer = Color(hex: 0xFFFFF3D4)
    static let sectOnSecondaryContainer = Color(hex: 0x3D2E00)
    
    // Tertiary - Vert Forêt
    static let sectTertiary = Color(hex: 0x2D6A4F)
    static let sectTertiaryVariant = Color(hex: 0x1B4D3E)
    static let sectOnTertiary = Color.white
    static let sectTertiaryContainer = Color(hex: 0xD4EDDA)
    static let sectOnTertiaryContainer = Color(hex: 0x0F2B1F)
    
    // Error - Rouge Terre
    static let sectError = Color(hex: 0xB84B3A)
    static let sectOnError = Color.white
    static let sectErrorContainer = Color(hex: 0xFDECEA)
    static let sectOnErrorContainer = Color(hex: 0x4A1712)
    
    // Semantic
    static let sectSuccess = Color(hex: 0x2D6A4F)
    static let sectWarning = Color(hex: 0xD4A017)
    static let sectInfo = Color(hex: 0x3A7BC8)
    static let sectOnInfo = Color.white
    
    // Surface & Background
    static let sectSurface = Color(hex: 0xFFFFFBF8)
    static let sectOnSurface = Color(hex: 0x1D1B1A)
    static let sectSurfaceVariant = Color(hex: 0xF0E8E3)
    static let sectOnSurfaceVariant = Color(hex: 0x4A4441)
    static let sectSurfaceContainer = Color(hex: 0xF5EDE8)
    static let sectSurfaceContainerHigh = Color(hex: 0xE8DFD9)
    static let sectSurfaceContainerHighest = Color(hex: 0xDCD4CD)
    
    static let sectBackground = Color(hex: 0xFFFFFDF9)
    static let sectOnBackground = Color(hex: 0x1D1B1A)
    
    // Outline
    static let sectOutline = Color(hex: 0xD4CAC3)
    static let sectOutlineVariant = Color(hex: 0xE0D6CF)
    
    // Kente Accents
    static let sectKentePrimary = Color(hex: 0xC85C3A)
    static let sectKenteSecondary = Color(hex: 0xD4A017)
    static let sectKenteTertiary = Color(hex: 0x2D6A4F)
    static let sectKenteQuaternary = Color(hex: 0x1D3A5C)
}

// MARK: - Dark Theme (Savane sous les étoiles)

extension Color {
    // Primary
    static let sectPrimaryDark = Color(hex: 0xFFB4A0)
    static let sectPrimaryVariantDark = Color(hex: 0xFF9B82)
    static let sectOnPrimaryDark = Color(hex: 0x3D150A)
    static let sectPrimaryContainerDark = Color(hex: 0x8B3A25)
    static let sectOnPrimaryContainerDark = Color(hex: 0xFFE5DD)
    
    // Secondary
    static let sectSecondaryDark = Color(hex: 0xFFFFD54F)
    static let sectSecondaryVariantDark = Color(hex: 0xFFFFC832)
    static let sectOnSecondaryDark = Color(hex: 0x1D1800)
    static let sectSecondaryContainerDark = Color(hex: 0x8B7010)
    static let sectOnSecondaryContainerDark = Color(hex: 0xFFFFF3D4)
    
    // Tertiary
    static let sectTertiaryDark = Color(hex: 0x81C784)
    static let sectTertiaryVariantDark = Color(hex: 0x66BB6A)
    static let sectOnTertiaryDark = Color(hex: 0x0B2515)
    static let sectTertiaryContainerDark = Color(hex: 0x1B4D3E)
    static let sectOnTertiaryContainerDark = Color(hex: 0xD4EDDA)
    
    // Error
    static let sectErrorDark = Color(hex: 0xFFFF8A7A)
    static let sectOnErrorDark = Color(hex: 0x3D1008)
    static let sectErrorContainerDark = Color(hex: 0x8B3A25)
    static let sectOnErrorContainerDark = Color(hex: 0xFDECEA)
    
    // Surface & Background
    static let sectSurfaceDark = Color(hex: 0x2E2A28)
    static let sectOnSurfaceDark = Color(hex: 0xF5EDE8)
    static let sectSurfaceVariantDark = Color(hex: 0x4A4441)
    static let sectOnSurfaceVariantDark = Color(hex: 0xD4CAC3)
    static let sectSurfaceContainerDark = Color(hex: 0x383330)
    static let sectSurfaceContainerHighDark = Color(hex: 0x423D3A)
    static let sectSurfaceContainerHighestDark = Color(hex: 0x4D4743)
    
    static let sectBackgroundDark = Color(hex: 0x1D1A18)
    static let sectOnBackgroundDark = Color(hex: 0xF5EDE8)
    
    // Outline
    static let sectOutlineDark = Color(hex: 0x6D645F)
    static let sectOutlineVariantDark = Color(hex: 0x5A524D)
    
    // Kente
    static let sectKentePrimaryDark = Color(hex: 0xFFB4A0)
    static let sectKenteSecondaryDark = Color(hex: 0xFFFFD54F)
    static let sectKenteTertiaryDark = Color(hex: 0x81C784)
    static let sectKenteQuaternaryDark = Color(hex: 0x7AB4FF)
}

// MARK: - Adaptive Colors

extension Color {
    static var sectPrimaryAdaptive: Color {
        Color(UIColor { traitCollection in
            traitCollection.userInterfaceStyle == .dark ? UIColor(Color.sectPrimaryDark) : UIColor(Color.sectPrimary)
        })
    }
    
    static var sectSecondaryAdaptive: Color {
        Color(UIColor { traitCollection in
            traitCollection.userInterfaceStyle == .dark ? UIColor(Color.sectSecondaryDark) : UIColor(Color.sectSecondary)
        })
    }
    
    static var sectTertiaryAdaptive: Color {
        Color(UIColor { traitCollection in
            traitCollection.userInterfaceStyle == .dark ? UIColor(Color.sectTertiaryDark) : UIColor(Color.sectTertiary)
        })
    }
    
    static var sectErrorAdaptive: Color {
        Color(UIColor { traitCollection in
            traitCollection.userInterfaceStyle == .dark ? UIColor(Color.sectErrorDark) : UIColor(Color.sectError)
        })
    }
    
    static var sectSurfaceAdaptive: Color {
        Color(UIColor { traitCollection in
            traitCollection.userInterfaceStyle == .dark ? UIColor(Color.sectSurfaceDark) : UIColor(Color.sectSurface)
        })
    }
    
    static var sectBackgroundAdaptive: Color {
        Color(UIColor { traitCollection in
            traitCollection.userInterfaceStyle == .dark ? UIColor(Color.sectBackgroundDark) : UIColor(Color.sectBackground)
        })
    }
    
    static var sectOnSurfaceAdaptive: Color {
        Color(UIColor { traitCollection in
            traitCollection.userInterfaceStyle == .dark ? UIColor(Color.sectOnSurfaceDark) : UIColor(Color.sectOnSurface)
        })
    }
    
    static var sectOnSurfaceVariantAdaptive: Color {
        Color(UIColor { traitCollection in
            traitCollection.userInterfaceStyle == .dark ? UIColor(Color.sectOnSurfaceVariantDark) : UIColor(Color.sectOnSurfaceVariant)
        })
    }
    
    static var sectSurfaceContainerAdaptive: Color {
        Color(UIColor { traitCollection in
            traitCollection.userInterfaceStyle == .dark ? UIColor(Color.sectSurfaceContainerDark) : UIColor(Color.sectSurfaceContainer)
        })
    }
    
    static var sectOutlineAdaptive: Color {
        Color(UIColor { traitCollection in
            traitCollection.userInterfaceStyle == .dark ? UIColor(Color.sectOutlineDark) : UIColor(Color.sectOutline)
        })
    }
    
    static var sectKentePrimaryAdaptive: Color {
        Color(UIColor { traitCollection in
            traitCollection.userInterfaceStyle == .dark ? UIColor(Color.sectKentePrimaryDark) : UIColor(Color.sectKentePrimary)
        })
    }
}

// MARK: - Semantic Color Aliases

extension Color {
    static let sectPrimary = Color.sectPrimaryAdaptive
    static let sectSecondary = Color.sectSecondaryAdaptive
    static let sectTertiary = Color.sectTertiaryAdaptive
    static let sectError = Color.sectErrorAdaptive
    static let sectSuccess = Color.sectTertiaryAdaptive
    static let sectWarning = Color.sectSecondaryAdaptive
    static let sectInfo = Color(hex: 0x3A7BC8)
    static let sectSurface = Color.sectSurfaceAdaptive
    static let sectBackground = Color.sectBackgroundAdaptive
    static let sectOnSurface = Color.sectOnSurfaceAdaptive
    static let sectOnSurfaceVariant = Color.sectOnSurfaceVariantAdaptive
    static let sectSurfaceContainer = Color.sectSurfaceContainerAdaptive
    static let sectOutline = Color.sectOutlineAdaptive
    static let sectKentePrimary = Color.sectKentePrimaryAdaptive
    static let sectKenteSecondary = Color.sectKenteSecondaryAdaptive
}