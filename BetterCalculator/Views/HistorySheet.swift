import SwiftUI

/// Draggable frosted-glass history sheet with Edit / select / Clear All.
struct HistorySheet: View {
    var onSelect: (HistoryEntry) -> Void

    @Environment(HistoryStore.self) private var history
    @Environment(\.dismiss) private var dismiss
    @State private var isEditing = false
    @State private var selection: Set<UUID> = []
    @State private var confirmClear = false

    var body: some View {
        VStack(spacing: 0) {
            header
                .padding(.horizontal, 20)
                .padding(.top, 22)
                .padding(.bottom, 8)

            if history.entries.isEmpty {
                ContentUnavailableView(
                    "No History",
                    systemImage: "clock",
                    description: Text("Calculations you complete with = will appear here.")
                )
                .frame(maxHeight: .infinity)
            } else {
                list
            }
        }
        .presentationDetents([.medium, .large])
        .presentationDragIndicator(.visible)
        .presentationBackground(.ultraThinMaterial)
        .presentationCornerRadius(34)
        .confirmationDialog("Clear all history?", isPresented: $confirmClear, titleVisibility: .visible) {
            Button("Clear All", role: .destructive) {
                Haptics.notify(.warning)
                withAnimation(.snappy) {
                    history.clearAll()
                    selection.removeAll()
                    isEditing = false
                }
            }
        } message: {
            Text("This removes every saved calculation from this iPhone.")
        }
    }

    // MARK: Header

    private var header: some View {
        ZStack {
            Text("History")
                .font(.headline)

            HStack {
                if isEditing {
                    Button {
                        Haptics.impact(.light)
                        withAnimation(.snappy) {
                            isEditing = false
                            selection.removeAll()
                        }
                    } label: {
                        Image(systemName: "checkmark")
                            .font(.system(size: 16, weight: .bold))
                            .foregroundStyle(.white)
                            .frame(width: 36, height: 36)
                            .background(Color.calcOrange, in: Circle())
                    }
                    .buttonStyle(PressScaleStyle())
                    .accessibilityLabel("Done")
                    .transition(.scale.combined(with: .opacity))
                } else {
                    Button("Edit") {
                        Haptics.impact(.light)
                        withAnimation(.snappy) { isEditing = true }
                    }
                    .buttonStyle(PillButtonStyle())
                    .disabled(history.entries.isEmpty)
                    .opacity(history.entries.isEmpty ? 0.4 : 1)
                    .transition(.scale.combined(with: .opacity))
                }

                Spacer()

                if isEditing {
                    Button(selection.isEmpty ? "Clear All" : "Delete (\(selection.count))") {
                        if selection.isEmpty {
                            confirmClear = true
                        } else {
                            Haptics.notify(.success)
                            withAnimation(.snappy) {
                                history.delete(ids: selection)
                                selection.removeAll()
                                if history.entries.isEmpty { isEditing = false }
                            }
                        }
                    }
                    .buttonStyle(PillButtonStyle(foreground: .red))
                    .transition(.scale.combined(with: .opacity))
                } else {
                    Button {
                        dismiss()
                    } label: {
                        Image(systemName: "xmark")
                            .font(.system(size: 15, weight: .bold))
                            .foregroundStyle(.secondary)
                            .frame(width: 36, height: 36)
                            .background(.thinMaterial, in: Circle())
                    }
                    .buttonStyle(PressScaleStyle())
                    .accessibilityLabel("Close")
                    .transition(.scale.combined(with: .opacity))
                }
            }
        }
    }

    // MARK: List

    private var list: some View {
        ScrollView {
            LazyVStack(alignment: .leading, spacing: 0) {
                ForEach(history.sections) { section in
                    Section {
                        ForEach(section.entries) { entry in
                            row(entry)
                            if entry.id != section.entries.last?.id {
                                Divider().padding(.leading, isEditing ? 62 : 20)
                            }
                        }
                    } header: {
                        Text(section.title)
                            .font(.subheadline.weight(.semibold))
                            .foregroundStyle(.secondary)
                            .frame(maxWidth: .infinity, alignment: .leading)
                            .padding(.horizontal, 20)
                            .padding(.top, 18)
                            .padding(.bottom, 6)
                    }
                }
            }
            .padding(.bottom, 30)
        }
        .scrollIndicators(.hidden)
    }

    private func row(_ entry: HistoryEntry) -> some View {
        let isSelected = selection.contains(entry.id)
        return HStack(spacing: 14) {
            if isEditing {
                Image(systemName: isSelected ? "checkmark.circle.fill" : "circle")
                    .font(.system(size: 24))
                    .foregroundStyle(isSelected ? Color.calcOrange : Color.secondary)
                    .symbolRenderingMode(.hierarchical)
                    .transition(.move(edge: .leading).combined(with: .opacity))
            }
            VStack(alignment: .leading, spacing: 3) {
                Text(entry.expression)
                    .font(.subheadline)
                    .foregroundStyle(.secondary)
                    .lineLimit(2)
                Text(entry.result)
                    .font(.title2.weight(.bold))
                    .foregroundStyle(.primary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.5)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(.horizontal, 20)
        .padding(.vertical, 10)
        .contentShape(Rectangle())
        .onTapGesture {
            if isEditing {
                Haptics.selection()
                if isSelected { selection.remove(entry.id) } else { selection.insert(entry.id) }
            } else {
                Haptics.impact(.light)
                onSelect(entry)
                dismiss()
            }
        }
        .contextMenu {
            Button {
                UIPasteboard.general.string = entry.result.replacingOccurrences(of: ",", with: "")
            } label: {
                Label("Copy Result", systemImage: "doc.on.doc")
            }
            Button(role: .destructive) {
                withAnimation(.snappy) { history.delete(ids: [entry.id]) }
            } label: {
                Label("Delete", systemImage: "trash")
            }
        }
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}
