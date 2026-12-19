//
//  TokenCache.swift
//  SECT iOS
//

import Foundation
import Security
import shared
import Combine

final class TokenCache: TokenCacheProtocol {
    private let service = "com.sect.mobile.auth"
    private let accessTokenKey = "access_token"
    private let refreshTokenKey = "refresh_token"
    private let expiresAtKey = "expires_at"
    private let refreshExpiresAtKey = "refresh_expires_at"
    private let biometricEnabledKey = "biometric_enabled"
    
    private let stateSubject = CurrentValueSubject<AuthState, Never>(.unauthenticated)
    var authStatePublisher: AnyPublisher<AuthState, Never> {
        stateSubject.eraseToAnyPublisher()
    }
    
    var authState: AuthState {
        stateSubject.value
    }
    
    init() {
        refreshAuthState()
    }
    
    // MARK: - TokenCacheProtocol
    
    func saveSession(accessToken: String, refreshToken: String, expiresAt: Instant) async {
        let accessData = accessToken.data(using: .utf8)!
        let refreshData = refreshToken.data(using: .utf8)!
        let expiresMs = expiresAt.epochMilliseconds
        let refreshExpiresMs = expiresAt.plusSeconds(7 * 24 * 3600).epochMilliseconds // 7 days default
        
        await KeychainHelper.save(service: service, account: accessTokenKey, data: accessData)
        await KeychainHelper.save(service: service, account: refreshTokenKey, data: refreshData)
        await KeychainHelper.save(service: service, account: expiresAtKey, data: withUnsafeBytes(of: expiresMs.littleEndian) { Data($0) })
        await KeychainHelper.save(service: service, account: refreshExpiresAtKey, data: withUnsafeBytes(of: refreshExpiresMs.littleEndian) { Data($0) })
        
        refreshAuthState()
    }
    
    func getAccessToken() async -> String? {
        guard let data = try? await KeychainHelper.load(service: service, account: accessTokenKey),
              let token = String(data: data, encoding: .utf8) else { return nil }
        
        guard let expiresData = try? await KeychainHelper.load(service: service, account: expiresAtKey),
              expiresData.count == 8 else { return nil }
        
        let expiresMs = expiresData.withUnsafeBytes { $0.load(as: Int64.self) }
        let now = Instant.now().epochMilliseconds
        
        if expiresMs > now {
            return token
        }
        
        // Token expired, try refresh
        return nil
    }
    
    func getRefreshToken() async -> String? {
        guard let data = try? await KeychainHelper.load(service: service, account: refreshTokenKey),
              let token = String(data: data, encoding: .utf8) else { return nil }
        
        guard let expiresData = try? await KeychainHelper.load(service: service, account: refreshExpiresAtKey),
              expiresData.count == 8 else { return nil }
        
        let expiresMs = expiresData.withUnsafeBytes { $0.load(as: Int64.self) }
        
        if expiresMs > Instant.now().epochMilliseconds {
            return token
        }
        
        return nil
    }
    
    func isAuthenticated() async -> Bool {
        return await getAccessToken() != nil
    }
    
    func clear() async {
        await KeychainHelper.delete(service: service, account: accessTokenKey)
        await KeychainHelper.delete(service: service, account: refreshTokenKey)
        await KeychainHelper.delete(service: service, account: expiresAtKey)
        await KeychainHelper.delete(service: service, account: refreshExpiresAtKey)
        
        // Don't clear biometric preference on logout
        // await KeychainHelper.delete(service: service, account: biometricEnabledKey)
        
        refreshAuthState()
    }
    
    func setBiometricEnabled(_ enabled: Bool) async {
        let prefs = UserDefaults.standard
        prefs.set(enabled, forKey: biometricEnabledKey)
        
        // Also store in Keychain for extra security
        if enabled {
            let data = "true".data(using: .utf8)!
            try? await KeychainHelper.save(service: service, account: biometricEnabledKey, data: data)
        } else {
            try? await KeychainHelper.delete(service: service, account: biometricEnabledKey)
        }
    }
    
    func isBiometricEnabled() async -> Bool {
        let prefs = UserDefaults.standard
        return prefs.bool(forKey: biometricEnabledKey)
    }
    
    // MARK: - Keychain Helper
    
    private actor KeychainHelper {
        static func save(service: String, account: String, data: Data) async throws {
            let query: [String: Any] = [
                kSecClass as String: kSecClassGenericPassword,
                kSecAttrService as String: service,
                kSecAttrAccount as String: account,
                kSecValueData as String: data,
                kSecAttrAccessible as String: kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
            ]
            
            // Delete existing
            SecItemDelete(query as CFDictionary)
            
            // Add new
            let status = SecItemAdd(query as CFDictionary, nil)
            guard status == errSecSuccess else {
                throw KeychainError.unhandled(status: status)
            }
        }
        
        static func load(service: String, account: String) async throws -> Data? {
            let query: [String: Any] = [
                kSecClass as String: kSecClassGenericPassword,
                kSecAttrService as String: service,
                kSecAttrAccount as String: account,
                kSecReturnData as String: true,
                kSecMatchLimit as String: kSecMatchLimitOne
            ]
            
            var result: AnyObject?
            let status = SecItemCopyMatching(query as CFDictionary, &result)
            
            guard status == errSecSuccess else {
                if status == errSecItemNotFound { return nil }
                throw KeychainError.unhandled(status: status)
            }
            
            return result as? Data
        }
        
        static func delete(service: String, account: String) async {
            let query: [String: Any] = [
                kSecClass as String: kSecClassGenericPassword,
                kSecAttrService as String: service,
                kSecAttrAccount as String: account
            ]
            SecItemDelete(query as CFDictionary)
        }
    }
    
    private func refreshAuthState() {
        Task {
            let authenticated = await isAuthenticated()
            let newState: AuthState = if authenticated {
                let accessToken = (try? await KeychainHelper.load(service: service, account: accessTokenKey)).flatMap { String(data: $0, encoding: .utf8) } ?? ""
                let refreshToken = (try? await KeychainHelper.load(service: service, account: refreshTokenKey)).flatMap { String(data: $0, encoding: .utf8) } ?? ""
                let expiresData = (try? await KeychainHelper.load(service: service, account: expiresAtKey)) ?? Data()
                let expiresMs = expiresData.count == 8 ? expiresData.withUnsafeBytes { $0.load(as: Int64.self) } : 0
                
                .authenticated(AuthSession(
                    accessToken: accessToken,
                    refreshToken: refreshToken,
                    expiresAt: Instant.Companion().ofEpochMilliseconds(epochMilliseconds: expiresMs),
                    refreshExpiresAt: Instant.Companion().ofEpochMilliseconds(epochMilliseconds: expiresMs + 7 * 24 * 3600 * 1000),
                    tokenType: "Bearer"
                ))
            } else {
                .unauthenticated
            }
            
            await MainActor.run {
                stateSubject.send(newState)
            }
        }
    }
}

// MARK: - Keychain Error

enum KeychainError: Error {
    case unhandled(status: OSStatus)
    case itemNotFound
    case duplicateItem
    case invalidData
}