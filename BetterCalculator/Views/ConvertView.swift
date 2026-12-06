import SwiftUI

/// Convert mode: currency, length, weight and temperature. The keypad feeds the top row and the
/// bottom row shows the live result.
struct ConvertView: View {
    @Environment(CalculatorEngine.self) private var engine
    @Environment(\.colorScheme) private var colorScheme
    @State private var model = ConverterModel()

    var body: some View {
        let palette = CalcPalette(colorScheme)
        GeometryReader { geometry in
            let metrics = KeypadMetrics.make(for: geometry.size, scientific: false, reservedTop: 290)
            VStack(spacing: metrics.spacing) {
                Picker("Category", selection: Binding(get: { model.category }, set: { model.setCategory($0) })) {
                    ForEach(UnitCategory.allCases) { category in
                        Text(category.title).tag(category)
                    }
                }
                .pickerStyle(.segmented)
                .padding(.top, 4)

                Spacer(minLength: 0)

                conversionPanel(palette)

                footnote
                    .padding(.bottom, 4)

                StandardPad(metrics: metrics)
            }
            .padding(.horizontal, metrics.horizontalPadding)
            .padding(.bottom, 12)
        }
        .task { await model.refreshRates() }
        .onChange(of: model.category) { _, _ in Haptics.selection() }
    }

    private func conversionPanel(_ palette: CalcPalette) -> some View {
        HStack(spacing: 10) {
            Button {
                Haptics.impact(.medium)
                withAnimation(.snappy) { model.swapUnits() }
            } label: {
                Image(systemName: "arrow.up.arrow.down")
                    .font(.system(size: 22, weight: .semibold))
                    .foregroundStyle(Color.calcOrange)
                    .frame(width: 40, height: 64)
                    .contentShape(Rectangle())
            }
            .buttonStyle(PressScaleStyle(scale: 0.85))
            .accessibilityLabel("Swap units")

            VStack(spacing: 0) {
                ConversionRow(
                    value: engine.displayText,
                    unit: model.fromUnit,
                    units: model.units,
                    isPrimary: true,
                    onSelect: { model.setFrom($0) }
                )
                Rectangle()
                    .fill(palette.divider)
                    .frame(height: 1)
                ConversionRow(
                    value: model.formatted(model.convert(engine.currentValue)),
                    unit: model.toUnit,
                    units: model.units,
                    isPrimary: false,
                    onSelect: { model.setTo($0) }
                )
            }
        }
    }

    @ViewBuilder
    private var footnote: some View {
        if model.category == .currency {
            HStack(spacing: 6) {
                if model.isLoadingRates {
                    ProgressView().controlSize(.mini)
                }
                Text(ratesDescription)
                Button {
                    Task { await model.refreshRates(force: true) }
                } label: {
                    Image(systemName: "arrow.clockwise")
                }
                .accessibilityLabel("Refresh rates")
            }
            .font(.caption)
            .foregroundStyle(.secondary)
            .frame(maxWidth: .infinity, alignment: .trailing)
        } else {
            Text(" ").font(.caption)
        }
    }

    private var ratesDescription: String {
        guard let date = model.ratesDate else { return "Offline estimate rates" }
        return "Rates updated " + date.formatted(.dateTime.day().month(.abbreviated).hour().minute())
    }
}

struct ConversionRow: View {
    let value: String
    let unit: ConversionUnit
    let units: [ConversionUnit]
    let isPrimary: Bool
    let onSelect: (ConversionUnit) -> Void

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            Menu {
                Picker("Unit", selection: Binding(get: { unit }, set: { newUnit in
                    Haptics.selection()
                    onSelect(newUnit)
                })) {
                    ForEach(units) { item in
                        Text(item.menuTitle).tag(item)
                    }
                }
            } label: {
                HStack(spacing: 4) {
                    Text(unit.id)
                        .font(.system(size: 19, weight: .semibold))
                    Image(systemName: "chevron.down")
                        .font(.system(size: 12, weight: .bold))
                }
                .foregroundStyle(isPrimary ? Color.primary : Color.secondary)
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
                .background(.thinMaterial, in: Capsule())
            }
            .accessibilityLabel("Unit \(unit.name)")

            Spacer(minLength: 8)

            VStack(alignment: .trailing, spacing: 0) {
                Text(value)
                    .font(.system(size: isPrimary ? 50 : 42, weight: .thin))
                    .foregroundStyle(isPrimary ? Color.primary : Color.secondary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.35)
                Text(unit.name)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
        .padding(.vertical, 10)
    }
}
