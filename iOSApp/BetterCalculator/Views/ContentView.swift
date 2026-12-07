import SwiftUI

struct ContentView: View {
    @Environment(CalculatorEngine.self) private var engine
    @Environment(HistoryStore.self) private var history
    @Environment(\.colorScheme) private var colorScheme
    @AppStorage("calculatorMode") private var mode: CalculatorMode = .basic
    @AppStorage("appearance") private var appearance: AppearancePreference = .system
    @State private var showHistory = false
    @State private var showSettings = false

    var body: some View {
        let palette = CalcPalette(colorScheme)
        VStack(spacing: 0) {
            TopControls(
                mode: $mode,
                appearance: $appearance,
                onHistory: { showHistory = true },
                onSettings: { showSettings = true }
            )
            .padding(.horizontal, 20)
            .padding(.top, 4)

            Group {
                switch mode {
                case .basic: CalculatorView(isScientific: false)
                case .scientific: CalculatorView(isScientific: true)
                case .notes: NotesView()
                case .convert: ConvertView()
                }
            }
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .transition(.opacity)
        }
        .background(palette.background.ignoresSafeArea())
        .animation(.snappy(duration: 0.3), value: mode)
        .onChange(of: mode) { _, _ in Haptics.selection() }
        .onAppear {
            engine.onEvaluate = { [history] expression, result, value in
                history.add(expression: expression, result: result, value: value)
            }
        }
        .sheet(isPresented: $showHistory) {
            HistorySheet { entry in
                engine.load(expression: entry.expression, value: entry.value)
                if mode == .notes { mode = .basic }
            }
        }
        .sheet(isPresented: $showSettings) {
            SettingsSheet()
        }
    }
}

/// Top-left History button and top-right mode menu.
struct TopControls: View {
    @Binding var mode: CalculatorMode
    @Binding var appearance: AppearancePreference
    let onHistory: () -> Void
    let onSettings: () -> Void

    var body: some View {
        HStack {
            Button {
                Haptics.impact(.light)
                onHistory()
            } label: {
                FrostedCircle(systemName: "clock.arrow.circlepath")
            }
            .buttonStyle(PressScaleStyle())
            .accessibilityLabel("History")

            Spacer()

            Menu {
                Picker("Mode", selection: $mode) {
                    ForEach(CalculatorMode.allCases) { item in
                        Label(item.title, systemImage: item.systemImage).tag(item)
                    }
                }
                Divider()
                Picker(selection: $appearance) {
                    ForEach(AppearancePreference.allCases) { item in
                        Label(item.title, systemImage: item.systemImage).tag(item)
                    }
                } label: {
                    Label("Appearance", systemImage: "circle.lefthalf.filled")
                }
                .pickerStyle(.menu)
                Button {
                    onSettings()
                } label: {
                    Label("Settings & Info", systemImage: "gearshape")
                }
            } label: {
                FrostedCircle(systemName: "plus.forwardslash.minus")
            }
            .menuOrder(.fixed)
            .accessibilityLabel("Calculator mode")
        }
        .frame(height: 52)
    }
}
