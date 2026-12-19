//
//  Haptics.swift
//  SECT iOS
//

import Foundation
import UIKit
import shared

final class Haptics: HapticsProvider {
    static let shared = Haptics()
    
    private let impactLight = UIImpactFeedbackGenerator(style: .light)
    private let impactMedium = UIImpactFeedbackGenerator(style: .medium)
    private let impactHeavy = UIImpactFeedbackGenerator(style: .heavy)
    private let impactSoft = UIImpactFeedbackGenerator(style: .soft)
    private let impactRigid = UIImpactFeedbackGenerator(style: .rigid)
    private let notificationGenerator = UINotificationFeedbackGenerator()
    private let selectionGenerator = UISelectionFeedbackGenerator()
    
    private init() {
        // Prepare generators
        impactLight.prepare()
        impactMedium.prepare()
        impactHeavy.prepare()
        impactSoft.prepare()
        impactRigid.prepare()
        notificationGenerator.prepare()
        selectionGenerator.prepare()
    }
    
    func impact(style: HapticImpactStyle) {
        switch style {
        case .light:
            impactLight.impactOccurred()
        case .medium:
            impactMedium.impactOccurred()
        case .heavy:
            impactHeavy.impactOccurred()
        case .soft:
            impactSoft.impactOccurred()
        case .rigid:
            impactRigid.impactOccurred()
        }
    }
    
    func notification(type: HapticNotificationType) {
        switch type {
        case .success:
            notificationGenerator.notificationOccurred(.success)
        case .warning:
            notificationGenerator.notificationOccurred(.warning)
        case .error:
            notificationGenerator.notificationOccurred(.error)
        }
    }
    
    func selection() {
        selectionGenerator.selectionChanged()
    }
    
    func prepare() {
        impactLight.prepare()
        impactMedium.prepare()
        impactHeavy.prepare()
        impactSoft.prepare()
        impactRigid.prepare()
        notificationGenerator.prepare()
        selectionGenerator.prepare()
    }
}

// MARK: - Haptic Manager for SwiftUI

struct HapticManager {
    static func impact(_ style: HapticImpactStyle) {
        Haptics.shared.impact(style: style)
    }
    
    static func notify(_ type: HapticNotificationType) {
        Haptics.shared.notification(type: type)
    }
    
    static func select() {
        Haptics.shared.selection()
    }
}

// View modifier for haptic feedback on tap
struct HapticTapModifier: ViewModifier {
    let style: HapticImpactStyle
    
    func body(content: Content) -> some View {
        content
            .onTapGesture {
                Haptics.shared.impact(style: style)
            }
    }
}

extension View {
    func hapticTap(style: HapticImpactStyle = .light) -> some View {
        modifier(HapticTapModifier(style: style))
    }
    
    func hapticLongPress(style: HapticImpactStyle = .medium) -> some View {
        onLongPressGesture {
            Haptics.shared.impact(style: style)
        }
    }
}