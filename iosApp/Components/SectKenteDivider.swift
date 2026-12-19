//
//  SectKenteDivider.swift
//  SECT iOS
//

import SwiftUI

// MARK: - Kente Pattern

enum KentePattern {
    case stripes
    case diamonds
    case chevrons
    case zigzag
    case blocks
}

// MARK: - KenteDivider

struct KenteDivider: View {
    let thickness: CGFloat
    let pattern: KentePattern
    let colors: [Color]
    let vertical: Bool
    
    init(
        thickness: CGFloat = 3,
        pattern: KentePattern = .stripes,
        colors: [Color] = [],
        vertical: Bool = false
    ) {
        self.thickness = thickness
        self.pattern = pattern
        self.colors = colors.isEmpty ? defaultColors : colors
        self.vertical = vertical
    }
    
    private var defaultColors: [Color] {
        [Color.sectKentePrimary, Color.sectKenteSecondary, Color.sectKenteTertiary, Color.sectKenteQuaternary]
    }
    
    var body: some View {
        if vertical {
            verticalDivider
        } else {
            horizontalDivider
        }
    }
    
    private var horizontalDivider: some View {
        GeometryReader { geometry in
            Canvas { context, size in
                drawPattern(in: context, size: size, vertical: false)
            }
            .frame(height: thickness)
        }
        .frame(height: thickness)
    }
    
    private var verticalDivider: some View {
        GeometryReader { geometry in
            Canvas { context, size in
                drawPattern(in: context, size: size, vertical: true)
            }
            .frame(width: thickness)
        }
        .frame(width: thickness)
    }
    
    private func drawPattern(in context: GraphicsContext, size: CGSize, vertical: Bool) {
        switch pattern {
        case .stripes:
            drawStripes(context: context, size: size, vertical: vertical)
        case .diamonds:
            drawDiamonds(context: context, size: size, vertical: vertical)
        case .chevrons:
            drawChevrons(context: context, size: size, vertical: vertical)
        case .zigzag:
            drawZigZag(context: context, size: size, vertical: vertical)
        case .blocks:
            drawBlocks(context: context, size: size, vertical: vertical)
        }
    }
    
    private func drawStripes(context: GraphicsContext, size: CGSize, vertical: Bool) {
        let primarySize = vertical ? size.width : size.height
        let stripeSize = primarySize / CGFloat(colors.count)
        
        for (index, color) in colors.enumerated() {
            let start = CGFloat(index) * stripeSize
            let rect: CGRect
            if vertical {
                rect = CGRect(x: start, y: 0, width: stripeSize, height: size.height)
            } else {
                rect = CGRect(x: 0, y: start, width: size.width, height: stripeSize)
            }
            context.fill(Path(rect), with: .color(color))
        }
    }
    
    private func drawDiamonds(context: GraphicsContext, size: CGSize, vertical: Bool) {
        let diamondSize = min(size.width, size.height) * 2
        let spacing = diamondSize * 1.5
        
        if vertical {
            let cols = 2
            for col in 0..<cols {
                let xOffset = (size.width - diamondSize) / 2 + CGFloat(col) * (size.width / CGFloat(cols))
                var y = -diamondSize
                
                while y < size.height + diamondSize {
                    let colorIndex = (Int(y / spacing) + col) % colors.count
                    let color = colors[colorIndex]
                    
                    let path = diamondPath(
                        center: CGPoint(x: xOffset + diamondSize / 2, y: y + diamondSize / 2),
                        size: diamondSize
                    )
                    context.fill(path, with: .color(color))
                    y += spacing
                }
            }
        } else {
            let rows = 2
            for row in 0..<rows {
                let yOffset = (size.height - diamondSize) / 2 + CGFloat(row) * (size.height / CGFloat(rows))
                var x = -diamondSize
                
                while x < size.width + diamondSize {
                    let colorIndex = (Int(x / spacing) + row) % colors.count
                    let color = colors[colorIndex]
                    
                    let path = diamondPath(
                        center: CGPoint(x: x + diamondSize / 2, y: yOffset + diamondSize / 2),
                        size: diamondSize
                    )
                    context.fill(path, with: .color(color))
                    x += spacing
                }
            }
        }
    }
    
    private func diamondPath(center: CGPoint, size: CGFloat) -> Path {
        var path = Path()
        path.move(to: CGPoint(x: center.x, y: center.y - size / 2))
        path.addLine(to: CGPoint(x: center.x + size / 2, y: center.y))
        path.addLine(to: CGPoint(x: center.x, y: center.y + size / 2))
        path.addLine(to: CGPoint(x: center.x - size / 2, y: center.y))
        path.closeSubpath()
        return path
    }
    
    private func drawChevrons(context: GraphicsContext, size: CGSize, vertical: Bool) {
        let chevronSize = min(size.width, size.height) * 2
        let spacing = chevronSize * 1.2
        
        if vertical {
            var y = -chevronSize
            while y < size.height + chevronSize {
                let colorIndex = Int(y / spacing) % colors.count
                let color = colors[colorIndex]
                
                let path = chevronPath(
                    center: CGPoint(x: size.width / 2, y: y + chevronSize / 2),
                    size: chevronSize,
                    vertical: true
                )
                context.fill(path, with: .color(color))
                y += spacing
            }
        } else {
            var x = -chevronSize
            while x < size.width + chevronSize {
                let colorIndex = Int(x / spacing) % colors.count
                let color = colors[colorIndex]
                
                let path = chevronPath(
                    center: CGPoint(x: x + chevronSize / 2, y: size.height / 2),
                    size: chevronSize,
                    vertical: false
                )
                context.fill(path, with: .color(color))
                x += spacing
            }
        }
    }
    
    private func chevronPath(center: CGPoint, size: CGFloat, vertical: Bool) -> Path {
        var path = Path()
        if vertical {
            path.move(to: CGPoint(x: center.x - size / 2, y: center.y - size / 2))
            path.addLine(to: CGPoint(x: center.x, y: center.y))
            path.addLine(to: CGPoint(x: center.x + size / 2, y: center.y - size / 2))
            path.addLine(to: CGPoint(x: center.x, y: center.y - size / 4))
            path.closeSubpath()
        } else {
            path.move(to: CGPoint(x: center.x - size / 2, y: center.y - size / 2))
            path.addLine(to: CGPoint(x: center.x, y: center.y))
            path.addLine(to: CGPoint(x: center.x - size / 2, y: center.y + size / 2))
            path.addLine(to: CGPoint(x: center.x - size / 4, y: center.y))
            path.closeSubpath()
        }
        return path
    }
    
    private func drawZigZag(context: GraphicsContext, size: CGSize, vertical: Bool) {
        let amplitude = (vertical ? size.width : size.height) / 2
        let wavelength = (vertical ? size.height : size.width) / 3
        let points = 20
        
        for i in 0..<colors.count {
            let color = colors[i].opacity(0.3)
            var path = Path()
            
            if vertical {
                path.move(to: CGPoint(x: size.width / 2 + (CGFloat(i) - CGFloat(colors.count) / 2) * amplitude / CGFloat(colors.count), y: 0))
                for step in 0...points {
                    let y = size.height * CGFloat(step) / CGFloat(points)
                    let x = size.width / 2 + amplitude * sin(2 * .pi * y / wavelength + CGFloat(i))
                    path.addLine(to: CGPoint(x: x, y: y))
                }
                path.addLine(to: CGPoint(x: size.width, y: size.height))
                path.addLine(to: CGPoint(x: 0, y: size.height))
                path.closeSubpath()
            } else {
                path.move(to: CGPoint(x: 0, y: size.height / 2 + (CGFloat(i) - CGFloat(colors.count) / 2) * amplitude / CGFloat(colors.count)))
                for step in 0...points {
                    let x = size.width * CGFloat(step) / CGFloat(points)
                    let y = size.height / 2 + amplitude * sin(2 * .pi * x / wavelength + CGFloat(i))
                    path.addLine(to: CGPoint(x: x, y: y))
                }
                path.addLine(to: CGPoint(x: size.width, y: size.height))
                path.addLine(to: CGPoint(x: size.width, y: 0))
                path.closeSubpath()
            }
            
            context.fill(path, with: .color(colors[i].opacity(0.3)))
        }
    }
    
    private func drawBlocks(context: GraphicsContext, size: CGSize, vertical: Bool) {
        let blockSize = (vertical ? size.width : size.height) * 4
        
        if vertical {
            var x = 0.0
            var colorIndex = 0
            while x < size.width {
                let color = colors[colorIndex % colors.count]
                let width = min(blockSize, size.width - x)
                let rect = CGRect(x: x, y: 0, width: width, height: size.height)
                context.fill(Path(rect), with: .color(color))
                x += blockSize
                colorIndex += 1
            }
        } else {
            var y = 0.0
            var colorIndex = 0
            while y < size.height {
                let color = colors[colorIndex % colors.count]
                let height = min(blockSize, size.height - y)
                let rect = CGRect(x: 0, y: y, width: size.width, height: height)
                context.fill(Path(rect), with: .color(color))
                y += blockSize
                colorIndex += 1
            }
        }
    }
}

// MARK: - Preview

#Preview("Horizontal Patterns") {
    VStack(spacing: 20) {
        Text("Stripes").font(.caption)
        KenteDivider(pattern: .stripes)
        
        Text("Diamonds").font(.caption)
        KenteDivider(pattern: .diamonds)
        
        Text("Chevrons").font(.caption)
        KenteDivider(pattern: .chevrons)
        
        Text("ZigZag").font(.caption)
        KenteDivider(pattern: .zigzag)
        
        Text("Blocks").font(.caption)
        KenteDivider(pattern: .blocks)
    }
    .padding()
}

#Preview("Vertical Patterns") {
    HStack(spacing: 20) {
        KenteDivider(pattern: .stripes, vertical: true)
            .frame(width: 6, height: 100)
        KenteDivider(pattern: .diamonds, vertical: true)
            .frame(width: 6, height: 100)
        KenteDivider(pattern: .chevrons, vertical: true)
            .frame(width: 6, height: 100)
    }
    .padding()
}