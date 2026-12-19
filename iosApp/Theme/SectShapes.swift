//
//  SectShapes.swift
//  SECT iOS
//

import SwiftUI

// MARK: - Corner Radius

struct SectCornerRadius {
    static let none: CGFloat = 0
    static let xxxs: CGFloat = 2
    static let xxs: CGFloat = 4
    static let xs: CGFloat = 8
    static let sm: CGFloat = 12
    static let md: CGFloat = 16
    static let lg: CGFloat = 24
    static let xl: CGFloat = 32
    static let pill: CGFloat = 9999 // Use large value for pill
    static let circle: CGFloat = 9999
}

// MARK: - RoundedRectangle Extensions

extension RoundedRectangle {
    static let sectNone = RoundedRectangle(cornerRadius: SectCornerRadius.none)
    static let sectXxs = RoundedRectangle(cornerRadius: SectCornerRadius.xxs)
    static let sectXs = RoundedRectangle(cornerRadius: SectCornerRadius.xs)
    static let sectSm = RoundedRectangle(cornerRadius: SectCornerRadius.sm)
    static let sectMd = RoundedRectangle(cornerRadius: SectCornerRadius.md)
    static let sectLg = RoundedRectangle(cornerRadius: SectCornerRadius.lg)
    static let sectXl = RoundedRectangle(cornerRadius: SectCornerRadius.xl)
    static let sectPill = Capsule()
    static let sectCircle = Circle()
    
    // Semantic
    static let sectCard = RoundedRectangle(cornerRadius: SectCornerRadius.md)
    static let sectCardCompact = RoundedRectangle(cornerRadius: SectCornerRadius.sm)
    static let sectCardHero = RoundedRectangle(cornerRadius: SectCornerRadius.lg)
    static let sectButton = RoundedRectangle(cornerRadius: SectCornerRadius.xs)
    static let sectButtonPill = Capsule()
    static let sectInput = RoundedRectangle(cornerRadius: SectCornerRadius.xs)
    static let sectModal = RoundedRectangle(cornerRadius: SectCornerRadius.lg)
    static let sectChip = Capsule()
    static let sectAvatar = Circle()
    static let sectFab = Circle()
    static let sectTooltip = RoundedRectangle(cornerRadius: SectCornerRadius.sm)
    static let sectMenu = RoundedRectangle(cornerRadius: SectCornerRadius.sm)
}

// MARK: - Custom Shapes

struct TopRoundedRectangle: Shape {
    let radius: CGFloat
    
    func path(in rect: CGRect) -> Path {
        var path = Path()
        path.move(to: CGPoint(x: 0, y: rect.height))
        path.addLine(to: CGPoint(x: 0, y: radius))
        path.addQuadCurve(to: CGPoint(x: radius, y: 0), control: CGPoint(x: 0, y: 0))
        path.addLine(to: CGPoint(x: rect.width - radius, y: 0))
        path.addQuadCurve(to: CGPoint(x: rect.width, y: radius), control: CGPoint(x: rect.width, y: 0))
        path.addLine(to: CGPoint(x: rect.width, y: rect.height))
        path.closeSubpath()
        return path
    }
}

struct BottomRoundedRectangle: Shape {
    let radius: CGFloat
    
    func path(in rect: CGRect) -> Path {
        var path = Path()
        path.move(to: CGPoint(x: 0, y: 0))
        path.addLine(to: CGPoint(x: rect.width, y: 0))
        path.addLine(to: CGPoint(x: rect.width, y: rect.height - radius))
        path.addQuadCurve(to: CGPoint(x: rect.width - radius, y: rect.height), control: CGPoint(x: rect.width, y: rect.height))
        path.addLine(to: CGPoint(x: radius, y: rect.height))
        path.addQuadCurve(to: CGPoint(x: 0, y: rect.height - radius), control: CGPoint(x: 0, y: rect.height))
        path.closeSubpath()
        return path
    }
}

struct PebbleShape: Shape {
    func path(in rect: CGRect) -> Path {
        var path = Path()
        let r1 = rect.width * 0.08
        let r2 = rect.width * 0.14
        let r3 = rect.width * 0.10
        let r4 = rect.width * 0.16
        
        path.move(to: CGPoint(x: 0, y: rect.height * 0.5))
        path.addCurve(
            to: CGPoint(x: rect.width * 0.5, y: 0),
            control1: CGPoint(x: 0, y: rect.height * 0.25),
            control2: CGPoint(x: rect.width * 0.25, y: 0)
        )
        path.addCurve(
            to: CGPoint(x: rect.width, y: rect.height * 0.5),
            control1: CGPoint(x: rect.width * 0.75, y: 0),
            control2: CGPoint(x: rect.width, y: rect.height * 0.25)
        )
        path.addCurve(
            to: CGPoint(x: rect.width * 0.5, y: rect.height),
            control1: CGPoint(x: rect.width, y: rect.height * 0.75),
            control2: CGPoint(x: rect.width * 0.75, y: rect.height)
        )
        path.addCurve(
            to: CGPoint(x: 0, y: rect.height * 0.5),
            control1: CGPoint(x: rect.width * 0.25, y: rect.height),
            control2: CGPoint(x: 0, y: rect.height * 0.75)
        )
        path.closeSubpath()
        return path
    }
}

// MARK: - View Extensions

extension View {
    func sectCornerRadius(_ radius: CGFloat) -> some View {
        self.clipShape(RoundedRectangle(cornerRadius: radius))
    }
    
    func sectCardShape() -> some View {
        self.clipShape(RoundedRectangle.sectCard)
    }
    
    func sectCardCompactShape() -> some View {
        self.clipShape(RoundedRectangle.sectCardCompact)
    }
    
    func sectButtonShape() -> some View {
        self.clipShape(RoundedRectangle.sectButton)
    }
    
    func sectPillShape() -> some View {
        self.clipShape(Capsule())
    }
    
    func sectCircleShape() -> some View {
        self.clipShape(Circle())
    }
    
    func sectInputShape() -> some View {
        self.clipShape(RoundedRectangle.sectInput)
    }
    
    func sectModalShape() -> some View {
        self.clipShape(RoundedRectangle.sectModal)
    }
}