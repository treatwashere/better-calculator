import SwiftUI

/// Info / Settings sheet: coming-soon banner, Light/Dark toggle, haptics and data.
struct SettingsSheet: View {
    @Environment(\.dismiss) private var dismiss
    @Environment(\.colorScheme) private var colorScheme
    @Environment(HistoryStore.self) private var history
    @Environment(NotesStore.self) private var notes
    @AppStorage("appearance") private var appearance: AppearancePreference = .system
    @AppStorage(Haptics.enabledKey) private var hapticsEnabled = true
    @State private var confirmClearHistory = false

    private var darkModeBinding: Binding<Bool> {
        Binding(
            get: { colorScheme == .dark },
            set: { appearance = $0 ? .dark : .light }
        )
    }

    private var versionString: String {
        let info = Bundle.main.infoDictionary
        let version = info?["CFBundleShortVersionString"] as? String ?? "1.0"
        let build = info?["CFBundleVersion"] as? String ?? "1"
        return "\(version) (\(build))"
    }

    var body: some View {
        NavigationStack {
            List {
                Section {
                    ComingSoonBanner()
                        .listRowInsets(EdgeInsets())
                        .listRowBackground(Color.clear)
                }

                Section {
                    Picker("Appearance", selection: $appearance) {
                        ForEach(AppearancePreference.allCases) { item in
                            Text(item.title).tag(item)
                        }
                    }
                    .pickerStyle(.segmented)
                    .listRowBackground(Color.clear)
                    .listRowInsets(EdgeInsets(top: 4, leading: 0, bottom: 4, trailing: 0))

                    Toggle(isOn: darkModeBinding) {
                        Label("Dark Mode", systemImage: colorScheme == .dark ? "moon.fill" : "sun.max.fill")
                    }
                } header: {
                    Text("Appearance")
                } footer: {
                    Text("System follows your iPhone's Light & Dark setting automatically.")
                }

                Section("Feedback") {
                    Toggle(isOn: $hapticsEnabled) {
                        Label("Haptics", systemImage: "hand.tap")
                    }
                }

                Section {
                    LabeledContent {
                        Text("\(history.entries.count)")
                    } label: {
                        Label("Saved Calculations", systemImage: "clock.arrow.circlepath")
                    }
                    LabeledContent {
                        Text("\(notes.notes.count)")
                    } label: {
                        Label("Maths Notes", systemImage: "square.and.pencil")
                    }
                    Button(role: .destructive) {
                        confirmClearHistory = true
                    } label: {
                        Label("Clear History", systemImage: "trash")
                    }
                    .disabled(history.entries.isEmpty)
                } header: {
                    Text("Data")
                } footer: {
                    Text("History and notes are stored privately on this iPhone.")
                }

                Section("About") {
                    LabeledContent("Version", value: versionString)
                    LabeledContent("Currency Rates", value: "open.er-api.com")
                }
            }
            .navigationTitle("Settings")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                        .fontWeight(.semibold)
                }
            }
            .confirmationDialog("Clear all history?", isPresented: $confirmClearHistory, titleVisibility: .visible) {
                Button("Clear History", role: .destructive) {
                    Haptics.notify(.warning)
                    history.clearAll()
                }
            }
            .onChange(of: appearance) { _, _ in Haptics.selection() }
        }
        .tint(.calcOrange)
        .presentationDetents([.large])
        .presentationDragIndicator(.visible)
    }
}
