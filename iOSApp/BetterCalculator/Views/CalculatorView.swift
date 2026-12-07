import SwiftUI

/// Basic and Scientific modes: display + keypad(s).
struct CalculatorView: View {
    let isScientific: Bool

    var body: some View {
        GeometryReader { geometry in
            let metrics = KeypadMetrics.make(for: geometry.size, scientific: isScientific)
            VStack(spacing: metrics.spacing) {
                Spacer(minLength: 0)
                DisplayView(fontSize: metrics.displayFont, showsAngleBadge: isScientific)
                    .padding(.horizontal, 6)
                    .padding(.bottom, isScientific ? 4 : 12)
                if isScientific {
                    ScientificPad(metrics: metrics)
                        .transition(.move(edge: .bottom).combined(with: .opacity))
                }
                StandardPad(metrics: metrics)
            }
            .padding(.horizontal, metrics.horizontalPadding)
            .padding(.bottom, 12)
        }
    }
}

/// Right-aligned, thin, auto-shrinking result with a muted expression preview above it.
/// Swipe left or right on the number to delete the last digit.
struct DisplayView: View {
    let fontSize: CGFloat
    var showsAngleBadge = false

    @Environment(CalculatorEngine.self) private var engine
    @Environment(\.colorScheme) private var colorScheme

    var body: some View {
        let palette = CalcPalette(colorScheme)
        let text = engine.displayText
        let preview = engine.expressionPreview

        VStack(alignment: .trailing, spacing: 2) {
            Text(preview.isEmpty ? " " : preview)
                .font(.system(size: max(20, fontSize * 0.34), weight: .regular))
                .foregroundStyle(palette.secondaryText)
                .lineLimit(1)
                .minimumScaleFactor(0.5)
                .truncationMode(.head)
                .frame(maxWidth: .infinity, alignment: .trailing)
                .accessibilityLabel(preview.isEmpty ? "" : "Expression \(preview)")

            HStack(alignment: .lastTextBaseline, spacing: 8) {
                if showsAngleBadge && engine.angleMode == .radians {
                    Text("Rad")
                        .font(.system(size: 15, weight: .medium))
                        .foregroundStyle(palette.secondaryText)
                }
                Spacer(minLength: 0)
                Text(text)
                    .font(.system(size: fittedSize(for: text), weight: .thin))
                    .foregroundStyle(colorScheme == .dark ? Color.white : Color.black)
                    .lineLimit(1)
                    .minimumScaleFactor(0.3)
                    .animation(.easeOut(duration: 0.12), value: text)
                    .accessibilityLabel(text)
                    .accessibilityAddTraits(.updatesFrequently)
            }
        }
        .contentShape(Rectangle())
        .gesture(
            DragGesture(minimumDistance: 18)
                .onEnded { value in
                    let dx = value.translation.width
                    guard abs(dx) > 36, abs(dx) > abs(value.translation.height) else { return }
                    engine.backspace()
                    Haptics.impact(.soft)
                }
        )
        .contextMenu {
            Button {
                UIPasteboard.general.string = text.replacingOccurrences(of: ",", with: "")
            } label: {
                Label("Copy", systemImage: "doc.on.doc")
            }
        }
    }

    /// Shrinks the font as more digits are entered so the number stays on one line.
    private func fittedSize(for text: String) -> CGFloat {
        let count = CGFloat(text.count)
        let comfortable: CGFloat = 7
        guard count > comfortable else { return fontSize }
        return max(fontSize * comfortable / count * 1.1, fontSize * 0.42)
    }
}
