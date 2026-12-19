//
//  SectToggleStyle.swift
//  SECT iOS
//

import SwiftUI

// MARK: - SectToggleStyle

struct SectToggleStyle: ToggleStyle {
    var activeColor: Color = .sectPrimary
    var inactiveColor: Color = .sectOutline
    
    func makeBody(configuration: Configuration) -> some View {
        Button(action: {
            configuration.isOn.toggle()
            Haptics.shared.impact(style: .light)
        }) {
            RoundedRectangle(cornerRadius: 16)
                .fill(configuration.isOn ? activeColor : inactiveColor.opacity(0.3))
                .frame(width: 52, height: 30)
                .overlay(
                    Circle()
                        .fill(Color.white)
                        .shadow(radius: 2, x: 0, y: 1)
                        .frame(width: 26, height: 26)
                        .offset(x: configuration.isOn ? 11 : -11)
                        .animation(.spring(response: 0.3, dampingFraction: 0.7), value: configuration.isOn)
                )
            ]
            .frame(width: 52, height: 30)
        }
        .buttonStyle(PlainButtonStyle())
    }
}

// MARK: - SectToggleStyle with Label

struct LabeledToggleStyle: ToggleStyle {
    var activeColor: Color = .sectPrimary
    var inactiveColor: Color = .sectOutline
    
    func makeBody(configuration: Configuration) -> some View {
        HStack {
            configuration.label
            Spacer()
            Button(action: {
                configuration.isOn.toggle()
                Haptics.shared.impact(style: .light)
            }) {
                RoundedRectangle(cornerRadius: 16)
                    .fill(configuration.isOn ? activeColor : inactiveColor.opacity(0.3))
                    .frame(width: 52, height: 30)
                    .overlay(
                        Circle()
                            .fill(Color.white)
                            .shadow(radius: 2, x: 0, y: 1)
                            .frame(width: 26, height: 26)
                            .offset(x: configuration.isOn ? 11 : -11)
                            .animation(.spring(response: 0.3, dampingFraction: 0.7), value: configuration.isOn)
                    )
                ]
                .frame(width: 52, height: 30)
            }
            .buttonStyle(PlainButtonStyle())
        }
    }
}

// MARK: - SectSwitchRow

struct SectSwitchRow: View {
    let label: String
    let subtitle: String
    @Binding var isOn: Bool
    var activeColor: Color = .sectPrimary
    var inactiveColor: Color = .sectOutline
    var leadingIcon: Image? = nil
    
    var body: some View {
        HStack(spacing: 12) {
            if let leadingIcon = leadingIcon {
                leadingIcon
                    .foregroundColor(Color.sectPrimary)
                    .frame(width: 24, height: 24)
            }
            
            VStack(alignment: .leading, spacing: 2) {
                Text(label)
                    .font(.body)
                    .foregroundColor(Color.sectOnSurface)
                
                Text(subtitle)
                    .font(.caption)
                    .foregroundColor(Color.sectOnSurfaceVariant)
            }
            
            Spacer()
            
            Toggle("", isOn: $isOn)
                .toggleStyle(SectToggleStyle(
                    activeColor: activeColor,
                    inactiveColor: inactiveColor
                ))
        }
        .padding(.vertical, 4)
    }
}

// MARK: - SectSegmentedControl

struct SectSegmentedControl<Selection: Hashable>: View {
    let segments: [Selection]
    @Binding var selection: Selection
    var labels: [Selection: String]
    var icons: [Selection: Image]?
    
    @Namespace private var animation
    
    var body: some View {
        HStack(spacing: 0) {
            ForEach(segments, id: \.self) { segment in
                Button(action: {
                    withAnimation(.spring(response: 0.3, dampingFraction: 0.7)) {
                        selection = segment
                    }
                    Haptics.shared.impact(style: .light)
                }) {
                    VStack(spacing: 4) {
                        if let icons = icons, let icon = icons[segment] {
                            icon
                                .font(.system(size: 20, weight: .medium))
                                .foregroundColor(selection == segment ? .sectOnPrimary : .sectOnSurfaceVariant)
                        }
                    
                    Text(labels[segment] ?? "")
                        .font(.subheadline.weight(.medium))
                        .foregroundColor(selection == segment ? .sectOnPrimary : .sectOnSurfaceVariant)
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
                .frame(maxWidth: .infinity)
                .background(
                    ZStack {
                        if selection == segment {
                            RoundedRectangle(cornerRadius: 12)
                                .fill(Color.sectPrimary)
                                .matchedGeometryEffect(id: "selection", in: animation)
                        }
                    }
                )
                .animation(.spring(response: 0.3, dampingFraction: 0.7), value: selection)
            }
        }
    }
}