//
//  RefreshableScrollView.swift
//  SECT iOS
//

import SwiftUI

// MARK: - RefreshableScrollView

struct RefreshableScrollView<Content: View>: View {
    let content: Content
    let isRefreshing: Bool
    let onRefresh: () -> Void
    var showsIndicators: Bool = true
    
    @State private var dragOffset: CGFloat = 0
    @State private var isPulling = false
    private let threshold: CGFloat = 80
    
    init(
        isRefreshing: Bool,
        onRefresh: @escaping () -> Void,
        showsIndicators: Bool = true,
        @ViewBuilder content: () -> Content
    ) {
        self.isRefreshing = isRefreshing
        self.onRefresh = onRefresh
        self.showsIndicators = showsIndicators
        self.content = content()
    }
    
    var body: some View {
        ScrollView(.vertical, showsIndicators: showsIndicators) {
            VStack(spacing: 0) {
                // Pull to refresh indicator
                GeometryReader { geometry in
                    Color.clear
                        .preference(key: ScrollOffsetPreferenceKey.self, value: geometry.frame(in: .named("scroll")).minY)
                }
                .frame(height: 0)
                
                if isPulling || isRefreshing {
                    VStack(spacing: 8) {
                        if isRefreshing {
                            ProgressView()
                                .progressViewStyle(CircularProgressViewStyle(tint: .sectPrimary))
                                .scaleEffect(1.2)
                            Text("Actualisation...")
                                .font(.caption)
                                .foregroundColor(.sectOnSurfaceVariant)
                        } else if dragOffset > threshold {
                            Image(systemName: "arrow.down")
                                .font(.title2)
                                .foregroundColor(.sectPrimary)
                                .rotationEffect(.degrees(180))
                            Text("Relâchez pour actualiser")
                                .font(.caption)
                                .foregroundColor(.sectPrimary)
                        } else {
                            Image(systemName: "arrow.down")
                                .font(.title2)
                                .foregroundColor(.sectPrimary.opacity(0.5))
                            Text("Tirez pour actualiser")
                                .font(.caption)
                                .foregroundColor(.sectOnSurfaceVariant)
                        }
                    }
                    .frame(height: 60)
                    .frame(maxWidth: .infinity)
                    .background(Color.sectSurface)
                    .transition(.move(edge: .top).combined(with: .opacity))
                }
                
                content
            }
        }
        .coordinateSpace(name: "scroll")
        .onPreferenceChange(ScrollOffsetPreferenceKey.self) { offset in
            dragOffset = offset
            isPulling = offset > 0 && !isRefreshing
            
            if offset > threshold && !isRefreshing && !isPulling {
                // Trigger haptic
                Haptics.shared.impact(style: .light)
            }
            
            if offset <= 0 && isPulling && !isRefreshing {
                // Released while pulling
                onRefresh()
            }
        }
        .animation(.spring(response: 0.3, dampingFraction: 0.7), value: isRefreshing)
    }
}

// MARK: - Preference Key

private struct ScrollOffsetPreferenceKey: PreferenceKey {
    static var defaultValue: CGFloat = 0
    static func reduce(value: inout CGFloat, nextValue: () -> CGFloat) {
        value = nextValue()
    }
}

// MARK: - PullToRefresh Modifier

struct PullToRefreshModifier: ViewModifier {
    let isRefreshing: Bool
    let onRefresh: () -> Void
    
    @State private var dragOffset: CGFloat = 0
    @State private var isPulling = false
    private let threshold: CGFloat = 80
    
    func body(content: Content) -> some View {
        ScrollView(.vertical, showsIndicators: true) {
            VStack(spacing: 0) {
                GeometryReader { geometry in
                    Color.clear
                        .preference(key: ScrollOffsetPreferenceKey.self, value: geometry.frame(in: .named("scroll")).minY)
                }
                .frame(height: 0)
                
                if isPulling || isRefreshing {
                    PullToRefreshIndicator(isRefreshing: isRefreshing, dragOffset: dragOffset)
                }
                
                content
            }
        }
        .coordinateSpace(name: "scroll")
        .onPreferenceChange(ScrollOffsetPreferenceKey.self) { offset in
            dragOffset = offset
            isPulling = offset > 0 && !isRefreshing
            
            if offset > threshold && !isRefreshing && !isPulling {
                Haptics.shared.impact(style: .light)
            }
            
            if offset <= 0 && isPulling && !isRefreshing {
                onRefresh()
            }
        }
        .animation(.spring(response: 0.3, dampingFraction: 0.7), value: isRefreshing)
    }
}

private struct PullToRefreshIndicator: View {
    let isRefreshing: Bool
    let dragOffset: CGFloat
    
    var body: some View {
        VStack(spacing: 8) {
            if isRefreshing {
                ProgressView()
                    .progressViewStyle(CircularProgressViewStyle(tint: .sectPrimary))
                    .scaleEffect(1.2)
                Text("Actualisation...")
                    .font(.caption)
                    .foregroundColor(.sectOnSurfaceVariant)
            } else {
                Image(systemName: "arrow.down")
                    .font(.title2)
                    .foregroundColor(.sectPrimary)
                    .rotationEffect(.degrees(dragOffset > 80 ? 180 : 0))
                    .animation(.spring(response: 0.3, dampingFraction: 0.7), value: dragOffset)
                
                Text(dragOffset > 80 ? "Relâchez pour actualiser" : "Tirez pour actualiser")
                    .font(.caption)
                    .foregroundColor(dragOffset > 80 ? .sectPrimary : .sectOnSurfaceVariant)
            }
        }
        .frame(height: 60)
        .frame(maxWidth: .infinity)
        .background(Color.sectSurface)
    }
}

// MARK: - View Extension

extension View {
    func pullToRefresh(isRefreshing: Bool, onRefresh: @escaping () -> Void) -> some View {
        modifier(PullToRefreshModifier(isRefreshing: isRefreshing, onRefresh: onRefresh))
    }
}