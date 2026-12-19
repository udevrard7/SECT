//
//  PushNotifications.swift
//  SECT iOS
//

import Foundation
import UserNotifications
import FirebaseMessaging
import shared
import Combine

final class PushNotifications: PushNotificationProvider {
    static let shared = PushNotifications()
    
    private let notificationCenter = UNUserNotificationCenter.current()
    private var deviceToken: String?
    private let tokenSubject = PassthroughSubject<String, Never>()
    
    var deviceTokenPublisher: AnyPublisher<String, Never> {
        tokenSubject.eraseToAnyPublisher()
    }
    
    private init() {}
    
    func setup(application: UIApplication) {
        // Configure Firebase Messaging
        FirebaseApp.configure()
        Messaging.messaging().delegate = self
        
        // Request notification permissions
        requestPermissions()
        
        // Register for remote notifications
        application.registerForRemoteNotifications()
        
        // Set notification categories
        setupNotificationCategories()
    }
    
    private func requestPermissions() {
        let center = UNUserNotificationCenter.current()
        center.delegate = self
        
        center.requestAuthorization(options: [.alert, .badge, .sound, .criticalAlert]) { granted, error in
            if granted {
                print("✅ Notification permissions granted")
            } else if let error = error {
                print("❌ Notification permission error: \(error)")
            }
        }
    }
    
    private func setupNotificationCategories() {
        let examStartAction = UNNotificationAction(
            identifier: "EXAM_START",
            title: "Commencer l'examen",
            options: .foreground
        )
        
        let examEndAction = UNNotificationAction(
            identifier: "EXAM_END",
            title: "Voir les résultats",
            options: .foreground
        )
        
        let messageAction = UNNotificationAction(
            identifier: "MESSAGE_REPLY",
            title: "Répondre",
            options: [.foreground]
        )
        
        let markReadAction = UNNotificationAction(
            identifier: "MARK_READ",
            title: "Marquer comme lu",
            options: []
        )
        
        let examCategory = UNNotificationCategory(
            identifier: "EXAM_CATEGORY",
            actions: [examStartAction, examEndAction],
            intentIdentifiers: [],
            options: [.customDismissAction]
        )
        
        let messageCategory = UNNotificationCategory(
            identifier: "MESSAGE_CATEGORY",
            actions: [messageAction, markReadAction],
            intentIdentifiers: [],
            options: [.customDismissAction]
        )
        
        let paymentCategory = UNNotificationCategory(
            identifier: "PAYMENT_CATEGORY",
            actions: [],
            intentIdentifiers: [],
            options: [.customDismissAction]
        )
        
        UNUserNotificationCenter.current().setNotificationCategories([
            examCategory, messageCategory, paymentCategory
        ])
    }
    
    func registerDeviceToken(_ token: Data) {
        let tokenString = token.map { String(format: "%02.2hhx", $0) }.joined()
        self.deviceToken = tokenString
        
        // Send to Firebase
        Messaging.messaging().apnsToken = token
        
        // Notify listeners
        tokenSubject.send(tokenString)
        
        print("📱 Device token registered: \(tokenString)")
    }
    
    func sendLocalNotification(
        title: String,
        body: String,
        category: String = "DEFAULT",
        userInfo: [AnyHashable: Any] = [:],
        trigger: UNNotificationTrigger? = nil
    ) {
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        content.categoryIdentifier = category
        content.userInfo = userInfo
        content.sound = .default
        
        let request = UNNotificationRequest(
            identifier: UUID().uuidString,
            content: content,
            trigger: trigger
        )
        
        UNUserNotificationCenter.current().add(request) { error in
            if let error = error {
                print("❌ Failed to send local notification: \(error)")
            }
        }
    }
    
    func sendExamStartNotification(epreuveId: String, epreuveTitre: String) {
        sendLocalNotification(
            title: "Examen commencé",
            body: "L'épreuve \"\(epreuveTitre)\" est maintenant disponible",
            category: "EXAM_CATEGORY",
            userInfo: ["epreuveId": epreuveId, "type": "exam_start"]
        )
    }
    
    func sendExamEndNotification(epreuveId: String, epreuveTitre: String) {
        sendLocalNotification(
            title: "Examen terminé",
            body: "L'épreuve \"\(epreuveTitre)\" est terminée. Résultats disponibles.",
            category: "EXAM_CATEGORY",
            userInfo: ["epreuveId": epreuveId, "type": "exam_end"]
        )
    }
    
    func sendMessageNotification(conversationId: String, senderName: String, preview: String) {
        sendLocalNotification(
            title: "Nouveau message de \(senderName)",
            body: preview,
            category: "MESSAGE_CATEGORY",
            userInfo: ["conversationId": conversationId, "type": "new_message"]
        )
    }
    
    func sendPaymentReminder(daysRemaining: Int, amount: Double) {
        sendLocalNotification(
            title: "Paiement à venir",
            body: "Votre abonnement expire dans \(daysRemaining) jours. Montant: \(amount) XOF",
            category: "PAYMENT_CATEGORY",
            userInfo: ["type": "payment_reminder", "days": daysRemaining]
        )
    }
    
    func clearAllNotifications() {
        UNUserNotificationCenter.current().removeAllPendingNotificationRequests()
        UNUserNotificationCenter.current().removeAllDeliveredNotifications()
        UIApplication.shared.applicationIconBadgeNumber = 0
    }
    
    func setBadgeCount(_ count: Int) {
        UNUserNotificationCenter.current().setBadgeCount(count) { error in
            if let error = error {
                print("❌ Failed to set badge: \(error)")
            }
        }
    }
}

// MARK: - UNUserNotificationCenterDelegate

extension PushNotifications: UNUserNotificationCenterDelegate {
    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        // Show notification even when app is in foreground
        completionHandler([.banner, .badge, .sound, .list])
    }
    
    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse,
        withCompletionHandler completionHandler: @escaping () -> Void
    ) {
        let userInfo = response.notification.request.content.userInfo
        let actionIdentifier = response.actionIdentifier
        
        // Handle actions
        switch actionIdentifier {
        case "EXAM_START":
            if let epreuveId = userInfo["epreuveId"] as? String {
                NotificationCenter.default.post(
                    name: .navigateToPassation,
                    object: nil,
                    userInfo: ["epreuveId": epreuveId]
                )
            }
        case "EXAM_END":
            if let epreuveId = userInfo["epreuveId"] as? String {
                NotificationCenter.default.post(
                    name: .navigateToResults,
                    object: nil,
                    userInfo: ["epreuveId": epreuveId]
                )
            }
        case "MESSAGE_REPLY":
            if let conversationId = userInfo["conversationId"] as? String {
                NotificationCenter.default.post(
                    name: .navigateToConversation,
                    object: nil,
                    userInfo: ["conversationId": conversationId]
                )
            }
        case "MARK_READ":
            if let conversationId = userInfo["conversationId"] as? String {
                NotificationCenter.default.post(
                    name: .markConversationAsRead,
                    object: nil,
                    userInfo: ["conversationId": conversationId]
                )
            }
        case UNNotificationDefaultActionIdentifier:
            // Handle tap on notification
            handleNotificationTap(userInfo: userInfo)
        case UNNotificationDismissActionIdentifier:
            break
        default:
            break
        }
        
        completionHandler()
    }
    
    private func handleNotificationTap(userInfo: [AnyHashable: Any]) {
        if let type = userInfo["type"] as? String {
            switch type {
            case "exam_start", "exam_end":
                if let epreuveId = userInfo["epreuveId"] as? String {
                    NotificationCenter.default.post(
                        name: type == "exam_start" ? .navigateToPassation : .navigateToResults,
                        object: nil,
                        userInfo: ["epreuveId": epreuveId]
                    )
                }
            case "new_message":
                if let conversationId = userInfo["conversationId"] as? String {
                    NotificationCenter.default.post(
                        name: .navigateToConversation,
                        object: nil,
                        userInfo: ["conversationId": conversationId]
                    )
                }
            case "payment_reminder":
                NotificationCenter.default.post(name: .navigateToSubscription, object: nil)
            default:
                break
            }
        }
    }
}

// MARK: - MessagingDelegate

extension PushNotifications: MessagingDelegate {
    func messaging(_ messaging: Messaging, didReceiveRegistrationToken fcmToken: String?) {
        print("🔥 FCM Token: \(fcmToken ?? "nil")")
        // Send token to backend if needed
    }
}

// MARK: - Notification Names

extension Notification.Name {
    static let navigateToPassation = Notification.Name("navigateToPassation")
    static let navigateToResults = Notification.Name("navigateToResults")
    static let navigateToConversation = Notification.Name("navigateToConversation")
    static let navigateToSubscription = Notification.Name("navigateToSubscription")
    static let markConversationAsRead = Notification.Name("markConversationAsRead")
}