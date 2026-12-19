//
//  AlertManager.swift
//  SECT iOS
//

import SwiftUI
import Combine

// MARK: - Alert Item

struct AlertItem: Identifiable, Equatable {
    let id = UUID()
    let title: String
    let message: String
    let primaryButton: AlertButton?
    let secondaryButton: AlertButton?
    let style: AlertStyle
    
    enum AlertStyle {
        case alert
        case actionSheet
        case toast
    }
    
    struct AlertButton {
        let title: String
        let role: ButtonRole?
        let action: () -> Void
        
        static func primary(_ title: String, action: @escaping () -> Void) -> AlertButton {
            AlertButton(title: title, role: nil, action: action)
        }
        
        static func destructive(_ title: String, action: @escaping () -> Void) -> AlertButton {
            AlertButton(title: title, role: .destructive, action: action)
        }
        
        static func cancel(_ title: String = "Annuler") -> AlertButton {
            AlertButton(title: title, role: .cancel, action: {})
        }
    }
    
    static func alert(
        title: String,
        message: String,
        primaryButton: AlertButton,
        secondaryButton: AlertButton? = nil
    ) -> AlertItem {
        AlertItem(
            title: title,
            message: message,
            primaryButton: primaryButton,
            secondaryButton: secondaryButton,
            style: .alert
        )
    }
    
    static func actionSheet(
        title: String,
        message: String,
        buttons: [AlertButton]
    ) -> AlertItem {
        // For action sheet, we'll use the first two buttons as primary/secondary
        let primary = buttons.first ?? AlertButton.cancel()
        let secondary = buttons.count > 1 ? buttons[1] : nil
        
        return AlertItem(
            title: title,
            message: message,
            primaryButton: primary,
            secondaryButton: secondary,
            style: .actionSheet
        )
    }
    
    static func toast(message: String, duration: TimeInterval = 2.0) -> AlertItem {
        AlertItem(
            title: "",
            message: message,
            primaryButton: nil,
            secondaryButton: nil,
            style: .toast
        )
    }
    
    static func success(_ message: String) -> AlertItem {
        toast(message: "✅ \(message)")
    }
    
    static func error(_ message: String) -> AlertItem {
        toast(message: "❌ \(message)")
    }
    
    static func warning(_ message: String) -> AlertItem {
        toast(message: "⚠️ \(message)")
    }
    
    static func info(_ message: String) -> AlertItem {
        toast(message: "ℹ️ \(message)")
    }
}

// MARK: - Alert Manager

@MainActor
final class AlertManager: ObservableObject {
    @Published var currentAlert: AlertItem?
    @Published var toastQueue: [AlertItem] = []
    private var toastTimer: Timer?
    
    func show(_ alert: AlertItem) {
        switch alert.style {
        case .alert, .actionSheet:
            currentAlert = alert
        case .toast:
            enqueueToast(alert)
        }
    }
    
    func showAlert(title: String, message: String, primaryButton: AlertItem.AlertButton, secondaryButton: AlertItem.AlertButton? = nil) {
        show(.alert(title: title, message: message, primaryButton: primaryButton, secondaryButton: secondaryButton))
    }
    
    func showActionSheet(title: String, message: String, buttons: [AlertItem.AlertButton]) {
        show(.actionSheet(title: title, message: message, buttons: buttons))
    }
    
    func showToast(_ message: String, type: ToastType = .info) {
        let icon: String
        let color: Color
        
        switch type {
        case .success:
            icon = "✅"; color = .sectSuccess
        case .error:
            icon = "❌"; color = .sectError
        case .warning:
            icon = "⚠️"; color = .sectWarning
        case .info:
            icon = "ℹ️"; color = .sectInfo
        }
        
        let toast = AlertItem(
            title: "",
            message: "\(icon) \(message)",
            primaryButton: nil,
            secondaryButton: nil,
            style: .toast
        )
        
        enqueueToast(toast)
    }
    
    private func enqueueToast(_ alert: AlertItem) {
        toastQueue.append(alert)
        processToastQueue()
    }
    
    private func processToastQueue() {
        guard !toastQueue.isEmpty else { return }
        
        // Show first toast
        let toast = toastQueue.removeFirst()
        
        // Show as overlay
        currentAlert = AlertItem(
            title: toast.title,
            message: toast.message,
            primaryButton: nil,
            secondaryButton: nil,
            style: .toast
        )
        
        // Auto-dismiss after duration
        toastTimer?.invalidate()
        toastTimer = Timer.scheduledTimer(withTimeInterval: 3.0, repeats: false) { [weak self] _ in
            Task { @MainActor in
                self?.dismissCurrentToast()
            }
        }
    }
    
    private func dismissCurrentToast() {
        if currentAlert?.style == .toast {
            currentAlert = nil
            // Show next toast if any
            if !toastQueue.isEmpty {
                processToastQueue()
            }
        }
    }
    
    func dismiss() {
        currentAlert = nil
    }
}

// MARK: - Toast Type

enum ToastType {
    case success
    case error
    case warning
    case info
}

// MARK: - Toast View

struct ToastView: View {
    let alert: AlertItem
    let onDismiss: () -> Void
    
    @State private var offset: CGFloat = 100
    @State private var opacity: Double = 0
    
    var body: some View {
        VStack {
            Spacer()
            
            HStack(spacing: 12) {
                Text(alert.message)
                    .font(.subheadline)
                    .foregroundColor(.white)
                    .multilineTextAlignment(.leading)
                
                Spacer()
                
                Button(action: onDismiss) {
                    Image(systemName: "xmark")
                        .font(.caption.bold())
                        .foregroundColor(.white.opacity(0.8))
                }
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 14)
            .background(
                RoundedRectangle(cornerRadius: 12)
                    .fill(Color.sectOnSurface)
                    .shadow(color: .black.opacity(0.2), radius: 8, x: 0, y: 4)
            )
            .padding(.horizontal, 16)
            .offset(y: offset)
            .opacity(opacity)
            .onAppear {
                withAnimation(.spring(response: 0.4, dampingFraction: 0.7)) {
                    offset = 0
                    opacity = 1
                }
                
                // Auto dismiss
                DispatchQueue.main.asyncAfter(deadline: .now() + 3) {
                    withAnimation(.easeInOut(duration: 0.3)) {
                        offset = -100
                        opacity = 0
                    }
                }
            }
            .onTapGesture {
                onDismiss()
            }
        }
    }
}

// MARK: - Alert Container View

struct AlertContainer: ViewModifier {
    @ObservedObject var alertManager: AlertManager
    
    func body(content: Content) -> some View {
        ZStack {
            content
            
            // Toast overlay
            if let alert = alertManager.currentAlert, alert.style == .toast {
                VStack {
                    Spacer()
                    ToastView(alert: alert) {
                        alertManager.dismiss()
                    }
                    .transition(.move(edge: .bottom).combined(with: .opacity))
                    .animation(.spring(response: 0.4, dampingFraction: 0.7), value: alertManager.currentAlert?.id)
                }
                .zIndex(1000)
            
            // Alert/ActionSheet
            if let alert = alertManager.currentAlert, alert.style != .toast {
                Color.black.opacity(0.3)
                    .ignoresSafeArea()
                    .onTapGesture {
                        if alert.style == .actionSheet {
                            alertManager.dismiss()
                        }
                    }
                    .transition(.opacity)
                    .zIndex(1000)
                
                if alert.style == .alert {
                    AlertView(alert: alert, onDismiss: {
                        alertManager.dismiss()
                    })
                    .transition(.scale.combined(with: .opacity))
                    .zIndex(1001)
                }
            }
        }
    }
}

// MARK: - Alert View

struct AlertView: View {
    let alert: AlertItem
    let onDismiss: () -> Void
    
    var body: some View {
        VStack(spacing: 0) {
            if !alert.title.isEmpty {
                Text(alert.title)
                    .font(.headline)
                    .padding(.top, 20)
                    .padding(.horizontal, 20)
            }
            
            Text(alert.message)
                .font(.body)
                .foregroundColor(.secondary)
                .padding(.horizontal, 20)
                .padding(.bottom, 20)
            
            Divider()
            
            HStack(spacing: 0) {
                if let secondary = alert.secondaryButton {
                    Button(action: {
                        secondary.action()
                        onDismiss()
                    }) {
                        Text(secondary.title)
                            .font(.body.weight(.medium))
                            .foregroundColor(secondary.role == .destructive ? .red : .blue)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 14)
                    }
                    .buttonStyle(PlainButtonStyle())
                    
                    Divider()
                        .frame(height: 44)
                }
                
                if let primary = alert.primaryButton {
                    Button(action: {
                        primary.action()
                        onDismiss()
                    }) {
                        Text(primary.title)
                            .font(.body.weight(.semibold))
                            .foregroundColor(primary.role == .destructive ? .red : .blue)
                            .frame(maxWidth: .infinity)
                            .padding(.vertical, 14)
                    }
                    .buttonStyle(PlainButtonStyle())
                }
            }
        }
        .background(Color(.systemBackground))
        .clipShape(RoundedRectangle(cornerRadius: 16))
        .padding(.horizontal, 20)
        .shadow(radius: 20)
    }
}

// MARK: - View Extension

extension View {
    func alertManager(_ manager: AlertManager) -> some View {
        modifier(AlertContainer(alertManager: manager))
    }
}