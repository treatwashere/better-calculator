import SwiftUI

private struct NoteRoute: Identifiable {
    let id: UUID
    var isNew = false
}

/// Maths Notes list: header with count, notes, coming-soon banner, bottom search + compose.
struct NotesView: View {
    @Environment(NotesStore.self) private var store
    @Environment(\.colorScheme) private var colorScheme
    @State private var search = ""
    @State private var openNote: NoteRoute?
    @State private var speech = SpeechTranscriber()
    @FocusState private var searchFocused: Bool

    private var filteredNotes: [Note] {
        let query = search.trimmingCharacters(in: .whitespaces)
        let notes = store.sortedNotes
        guard !query.isEmpty else { return notes }
        return notes.filter { $0.body.localizedCaseInsensitiveContains(query) }
    }

    var body: some View {
        let palette = CalcPalette(colorScheme)
        VStack(alignment: .leading, spacing: 0) {
            VStack(alignment: .leading, spacing: 2) {
                Text("Maths Notes")
                    .font(.system(size: 34, weight: .bold))
                Text(countText)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .contentTransition(.numericText())
            }
            .padding(.horizontal, 20)
            .padding(.top, 4)
            .padding(.bottom, 6)

            List {
                if filteredNotes.isEmpty {
                    Section {
                        emptyState
                            .listRowBackground(Color.clear)
                    }
                } else {
                    Section {
                        ForEach(filteredNotes) { note in
                            Button {
                                Haptics.impact(.light)
                                openNote = NoteRoute(id: note.id)
                            } label: {
                                NoteRow(note: note)
                            }
                            .buttonStyle(.plain)
                            .listRowBackground(palette.card)
                            .swipeActions(edge: .trailing, allowsFullSwipe: true) {
                                Button(role: .destructive) {
                                    Haptics.notify(.warning)
                                    withAnimation { store.delete(id: note.id) }
                                } label: {
                                    Label("Delete", systemImage: "trash")
                                }
                            }
                        }
                    }
                }

                Section {
                    ComingSoonBanner()
                        .listRowInsets(EdgeInsets())
                        .listRowBackground(Color.clear)
                }
            }
            .listStyle(.insetGrouped)
            .scrollContentBackground(.hidden)
            .scrollDismissesKeyboard(.interactively)
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            bottomBar
        }
        .fullScreenCover(item: $openNote) { route in
            NoteEditorScreen(noteID: route.id, focusOnAppear: route.isNew)
        }
        .onChange(of: speech.transcript) { _, newValue in
            if !newValue.isEmpty { search = newValue }
        }
        .alert("Voice Search", isPresented: Binding(
            get: { speech.errorMessage != nil },
            set: { if !$0 { speech.errorMessage = nil } }
        )) {
            Button("OK", role: .cancel) {}
        } message: {
            Text(speech.errorMessage ?? "")
        }
        .onDisappear { speech.stop() }
    }

    private var countText: String {
        let count = store.notes.count
        return count == 1 ? "1 Note" : "\(count) Notes"
    }

    private var emptyState: some View {
        VStack(spacing: 8) {
            Image(systemName: search.isEmpty ? "square.and.pencil" : "magnifyingglass")
                .font(.system(size: 34))
                .foregroundStyle(Color.calcOrange)
            Text(search.isEmpty ? "No Notes Yet" : "No Results")
                .font(.headline)
            Text(search.isEmpty ? "Tap the compose button to start a note. Type a sum ending in = to solve it."
                                : "No notes contain “\(search)”.")
                .font(.subheadline)
                .foregroundStyle(.secondary)
                .multilineTextAlignment(.center)
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 28)
    }

    private var bottomBar: some View {
        HStack(spacing: 12) {
            HStack(spacing: 8) {
                Image(systemName: "magnifyingglass")
                    .foregroundStyle(.secondary)
                TextField("Search", text: $search)
                    .focused($searchFocused)
                    .submitLabel(.search)
                    .autocorrectionDisabled()
                if !search.isEmpty {
                    Button {
                        search = ""
                    } label: {
                        Image(systemName: "xmark.circle.fill")
                            .foregroundStyle(.secondary)
                    }
                    .accessibilityLabel("Clear search")
                }
                Button {
                    Haptics.impact(.light)
                    searchFocused = false
                    speech.toggle()
                } label: {
                    Image(systemName: speech.isRecording ? "mic.fill" : "mic")
                        .foregroundStyle(speech.isRecording ? Color.calcOrange : Color.secondary)
                        .symbolEffect(.pulse, isActive: speech.isRecording)
                        .frame(width: 28, height: 28)
                }
                .accessibilityLabel(speech.isRecording ? "Stop dictation" : "Search by voice")
            }
            .padding(.horizontal, 14)
            .frame(height: 46)
            .background(.ultraThinMaterial, in: Capsule())
            .overlay(Capsule().strokeBorder(Color.primary.opacity(0.08), lineWidth: 0.5))

            Button {
                Haptics.impact(.medium)
                let note = store.create()
                openNote = NoteRoute(id: note.id, isNew: true)
            } label: {
                Image(systemName: "square.and.pencil")
                    .font(.system(size: 19, weight: .semibold))
                    .foregroundStyle(Color.calcOrange)
                    .frame(width: 46, height: 46)
                    .background(.ultraThinMaterial, in: Circle())
                    .overlay(Circle().strokeBorder(Color.primary.opacity(0.08), lineWidth: 0.5))
            }
            .buttonStyle(PressScaleStyle())
            .accessibilityLabel("New note")
        }
        .padding(.horizontal, 16)
        .padding(.top, 8)
        .padding(.bottom, 6)
    }
}

struct NoteRow: View {
    let note: Note

    var body: some View {
        HStack(alignment: .center, spacing: 12) {
            VStack(alignment: .leading, spacing: 3) {
                Text(note.title)
                    .font(.headline)
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                HStack(spacing: 6) {
                    Text(dateText)
                    Text(note.preview)
                        .lineLimit(1)
                }
                .font(.subheadline)
                .foregroundStyle(.secondary)
            }
            Spacer(minLength: 8)
            if let result = note.lastResult {
                Text(result)
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(Color.calcOrange)
                    .lineLimit(1)
            }
        }
        .padding(.vertical, 4)
        .contentShape(Rectangle())
    }

    private var dateText: String {
        if Calendar.current.isDateInToday(note.modified) {
            return note.modified.formatted(date: .omitted, time: .shortened)
        }
        return note.modified.formatted(.dateTime.day().month(.abbreviated))
    }
}

/// Full-screen note editor with live inline maths.
struct NoteEditorScreen: View {
    let noteID: UUID
    var focusOnAppear = false

    @Environment(NotesStore.self) private var store
    @Environment(\.dismiss) private var dismiss
    @Environment(\.colorScheme) private var colorScheme
    @State private var text = ""
    @State private var loaded = false

    var body: some View {
        let palette = CalcPalette(colorScheme)
        NavigationStack {
            Group {
                if loaded {
                    MathNoteTextView(text: $text, focusOnAppear: focusOnAppear)
                        .ignoresSafeArea(.container, edges: .bottom)
                } else {
                    Color.clear
                }
            }
            .background(palette.background.ignoresSafeArea())
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .topBarLeading) {
                    Button {
                        close()
                    } label: {
                        HStack(spacing: 4) {
                            Image(systemName: "chevron.left")
                                .fontWeight(.semibold)
                            Text("Maths Notes")
                        }
                    }
                }
                ToolbarItem(placement: .topBarTrailing) {
                    ShareLink(item: text) {
                        Image(systemName: "square.and.arrow.up")
                    }
                    .disabled(text.isEmpty)
                }
                ToolbarItem(placement: .topBarTrailing) {
                    Button("Done") {
                        UIApplication.shared.sendAction(#selector(UIResponder.resignFirstResponder), to: nil, from: nil, for: nil)
                    }
                    .fontWeight(.semibold)
                }
            }
        }
        .tint(.calcOrange)
        .onAppear {
            text = store.note(id: noteID)?.body ?? ""
            loaded = true
        }
        .onChange(of: text) { _, newValue in
            store.update(id: noteID, body: newValue)
        }
    }

    private func close() {
        Haptics.impact(.light)
        store.update(id: noteID, body: text)
        store.removeIfBlank(id: noteID)
        dismiss()
    }
}
