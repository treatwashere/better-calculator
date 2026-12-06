import SwiftUI

@main
struct BetterCalculatorApp: App {
    @State private var engine = CalculatorEngine()
    @State private var history = HistoryStore()
    @State private var notes = NotesStore()
    @AppStorage("appearance") private var appearance: AppearancePreference = .system

    var body: some Scene {
        WindowGroup {
            ContentView()
                .environment(engine)
                .environment(history)
                .environment(notes)
                .tint(.calcOrange)
                .onAppear {
                    applyAppearance(appearance)
                    DispatchQueue.main.async { applyAppearance(appearance) }
                }
                .onChange(of: appearance) { _, newValue in applyAppearance(newValue) }
        }
    }

    /// Overrides the window's interface style so the whole app, sheets included, switches
    /// instantly and returns cleanly to the system setting.
    private func applyAppearance(_ preference: AppearancePreference) {
        let style: UIUserInterfaceStyle
        switch preference {
        case .system: style = .unspecified
        case .light: style = .light
        case .dark: style = .dark
        }
        for scene in UIApplication.shared.connectedScenes {
            guard let windowScene = scene as? UIWindowScene else { continue }
            for window in windowScene.windows {
                window.overrideUserInterfaceStyle = style
            }
        }
    }
}
