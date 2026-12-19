//
//  SectStatCard.swift
//  SECT iOS
//

import SwiftUI

// MARK: - SectStatCard

struct SectStatCard: View {
    let value: String
    let label: String
    var icon: Image? = nil
    var iconSystemName: String? = nil
    var trend: Trend? = nil
    var color: Color = .sectPrimary
    var modifier: AnyView? = nil
    
    struct Trend {
        let isPositive: Bool
        let label: String
    }
    
    @Environment(\.colorScheme) var colorScheme
    
    var body: some View {
        let palette = Color.sectColors()
        let iconColor = color ?? palette.sectPrimary
        
        VStack(spacing: 4) {
            // Icon
            if let icon = icon {
                icon
                    .font(.system(size: 24, weight: .medium))
                    .foregroundColor(iconColor)
            } else if let iconSystemName = iconSystemName {
                Image(systemName: iconSystemName)
                    .font(.system(size: 24, weight: .medium))
                    .foregroundColor(iconColor)
            }
            
            // Value
            Text(value)
                .font(.title2.bold())
                .foregroundColor(Color.sectOnSurface)
                .minimumScaleFactor(0.8)
                .lineLimit(1)
            
            // Label
            Text(label)
                .font(.caption)
                .foregroundColor(Color.sectOnSurfaceVariant)
                .multilineTextAlignment(.center)
            
            // Trend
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
        .overlay(
            RoundedRectangle(cornerRadius: 16)
                .stroke(Color.sectOutline, lineWidth: 0.5)
        )
    }
}

// MARK: - Trend Direction

extension SectStatCard.Trend {
    static func positive(_ label: String) -> SectStatCard.Trend {
        .init(isPositive: true, label: label)
    }
    
    static func negative(_ label: String) -> SectStatCard.Trend {
        .init(isPositive: false, label: label)
    }
}