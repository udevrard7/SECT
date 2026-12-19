//
//  SectSpacing.swift
//  SECT iOS
//

import SwiftUI

// MARK: - Spacing System (4dp base)

struct SectSpacing {
    // Base units (4dp = 1 unit)
    static let none: CGFloat = 0
    static let xxxs: CGFloat = 2   // 0.5x
    static let xxs: CGFloat = 4    // 1x
    static let xs: CGFloat = 8     // 2x
    static let sm: CGFloat = 12    // 3x
    static let md: CGFloat = 16    // 4x - standard
    static let lg: CGFloat = 24    // 6x
    static let xl: CGFloat = 32    // 8x
    static let xxl: CGFloat = 48   // 12x
    static let xxxl: CGFloat = 64  // 16x
    
    // Semantic spacing
    static let screenPadding: CGFloat = 16
    static let screenPaddingLarge: CGFloat = 24
    static let cardPadding: CGFloat = 16
    static let cardPaddingSmall: CGFloat = 12
    static let dialogPadding: CGFloat = 24
    
    static let gapXxxs: CGFloat = 2
    static let gapXxs: CGFloat = 4
    static let gapXs: CGFloat = 8
    static let gapSm: CGFloat = 12
    static let gapMd: CGFloat = 16
    static let gapLg: CGFloat = 24
    static let gapXl: CGFloat = 32
    
    static let stackXxs: CGFloat = 4
    static let stackXs: CGFloat = 8
    static let stackSm: CGFloat = 12
    static let stackMd: CGFloat = 16
    static let stackLg: CGFloat = 24
    static let stackXl: CGFloat = 32
    
    static let insetXxs: CGFloat = 4
    static let insetXs: CGFloat = 8
    static let insetSm: CGFloat = 12
    static let insetMd: CGFloat = 16
    
    // Component dimensions
    static let touchTargetMin: CGFloat = 48
    static let touchTargetComfortable: CGFloat = 56
    
    static let iconXxs: CGFloat = 12
    static let iconXs: CGFloat = 16
    static let iconSm: CGFloat = 20
    static let iconMd: CGFloat = 24
    static let iconLg: CGFloat = 32
    static let iconXl: CGFloat = 48
    static let iconXxl: CGFloat = 64
    
    static let avatarXs: CGFloat = 24
    static let avatarSm: CGFloat = 32
    static let avatarMd: CGFloat = 40
    static let avatarLg: CGFloat = 56
    static let avatarXl: CGFloat = 80
    static let avatarXxl: CGFloat = 120
    
    static let buttonHeightSm: CGFloat = 36
    static let buttonHeightMd: CGFloat = 48
    static let buttonHeightLg: CGFloat = 56
    
    static let inputHeightSm: CGFloat = 40
    static let inputHeightMd: CGFloat = 48
    static let inputHeightLg: CGFloat = 56
    
    static let bottomNavHeight: CGFloat = 72
    static let bottomNavHeightCompact: CGFloat = 64
    static let topAppBarHeight: CGFloat = 64
    static let topAppBarHeightCollapsed: CGFloat = 56
    
    static let fabSize: CGFloat = 56
    static let fabSizeMini: CGFloat = 40
    
    static let dividerThickness: CGFloat = 1
    static let dividerThicknessBold: CGFloat = 2
    static let kenteDividerThickness: CGFloat = 3
    
    // Breakpoints
    static let breakpointMobile: CGFloat = 599
    static let breakpointTablet: CGFloat = 839
    static let breakpointDesktop: CGFloat = 1199
    static let breakpointLargeDesktop: CGFloat = 1200
    
    // Responsive helpers
    @MainActor
    static var isTabletOrLarger: Bool {
        UIScreen.main.bounds.width >= breakpointTablet
    }
    
    @MainActor
    static var isDesktopOrLarger: Bool {
        UIScreen.main.bounds.width >= breakpointDesktop
    }
    
    @MainActor
    static var responsiveScreenPadding: CGFloat {
        if isDesktopOrLarger { return xxl }
        else if isTabletOrLarger { return lg }
        else { return md }
    }
    
    @MainActor
    static var responsiveGap: CGFloat {
        if isDesktopOrLarger { return xl }
        else if isTabletOrLarger { return lg }
        else { return md }
    }
}

// MARK: - EdgeInsets Extensions

extension EdgeInsets {
    static let screenPadding = EdgeInsets(
        top: SectSpacing.screenPadding,
        leading: SectSpacing.screenPadding,
        bottom: SectSpacing.screenPadding,
        trailing: SectSpacing.screenPadding
    )
    
    static let cardPadding = EdgeInsets(
        top: SectSpacing.cardPadding,
        leading: SectSpacing.cardPadding,
        bottom: SectSpacing.cardPadding,
        trailing: SectSpacing.cardPadding
    )
    
    static let cardPaddingSmall = EdgeInsets(
        top: SectSpacing.cardPaddingSmall,
        leading: SectSpacing.cardPaddingSmall,
        bottom: SectSpacing.cardPaddingSmall,
        trailing: SectSpacing.cardPaddingSmall
    )
    
    static func horizontal(_ value: CGFloat) -> EdgeInsets {
        EdgeInsets(top: 0, leading: value, bottom: 0, trailing: value)
    }
    
    static func vertical(_ value: CGFloat) -> EdgeInsets {
        EdgeInsets(top: value, leading: 0, bottom: value, trailing: 0)
    }
}

// MARK: - Padding Extensions

extension View {
    func sectPadding(_ edges: Edge.Set = .all, _ length: CGFloat = SectSpacing.screenPadding) -> some View {
        self.padding(edges, length)
    }
    
    func sectScreenPadding() -> some View {
        self.padding(SectSpacing.screenPadding)
    }
    
    func sectCardPadding() -> some View {
        self.padding(SectSpacing.cardPadding)
    }
    
    func sectHorizontalPadding(_ value: CGFloat = SectSpacing.screenPadding) -> some View {
        self.padding(.horizontal, value)
    }
    
    func sectVerticalPadding(_ value: CGFloat = SectSpacing.screenPadding) -> some View {
        self.padding(.vertical, value)
    }
}