import Foundation
import Observation

// MARK: - Local JSON persistence

enum JSONStorage {
    static func url(for fileName: String) -> URL {
        let directory = FileManager.default.urls(for: .applicationSupportDirectory, in: .userDomainMask)[0]
        try? FileManager.default.createDirectory(at: directory, withIntermediateDirectories: true)
        return directory.appendingPathComponent(fileName)
    }

    static func exists(_ fileName: String) -> Bool {
        FileManager.default.fileExists(atPath: url(for: fileName).path)
    }

    static func load<T: Decodable>(_ type: T.Type, from fileName: String) -> T? {
        guard let data = try? Data(contentsOf: url(for: fileName)) else { return nil }
        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .iso8601
        return try? decoder.decode(type, from: data)
    }

    static func save<T: Encodable>(_ value: T, to fileName: String) {
        let encoder = JSONEncoder()
        encoder.dateEncodingStrategy = .iso8601
        guard let data = try? encoder.encode(value) else { return }
        try? data.write(to: url(for: fileName), options: [.atomic])
    }
}

// MARK: - History

struct HistoryEntry: Identifiable, Codable, Hashable {
    var id = UUID()
    var expression: String
    var result: String
    var value: Double
    var date: Date
}

struct HistorySection: Identifiable {
    let id: String
    let entries: [HistoryEntry]
    var title: String { id }
}

@Observable
final class HistoryStore {
    private static let fileName = "history.json"
    static let maximumEntries = 1000

    private(set) var entries: [HistoryEntry]

    init() {
        entries = JSONStorage.load([HistoryEntry].self, from: Self.fileName) ?? []
    }

    var sections: [HistorySection] { Self.group(entries) }

    func add(expression: String, result: String, value: Double, date: Date = .now) {
        entries.insert(HistoryEntry(expression: expression, result: result, value: value, date: date), at: 0)
        if entries.count > Self.maximumEntries {
            entries.removeLast(entries.count - Self.maximumEntries)
        }
        save()
    }

    func delete(ids: Set<UUID>) {
        entries.removeAll { ids.contains($0.id) }
        save()
    }

    func clearAll() {
        entries.removeAll()
        save()
    }

    private func save() {
        JSONStorage.save(entries, to: Self.fileName)
    }

    /// Groups like the iOS Calculator: Today, Yesterday, Previous 7 Days, Previous 30 Days,
    /// then month names ("October"), with the year added for earlier years.
    static func group(_ entries: [HistoryEntry], now: Date = .now, calendar: Calendar = .current) -> [HistorySection] {
        let monthFormatter = DateFormatter()
        monthFormatter.calendar = calendar
        monthFormatter.setLocalizedDateFormatFromTemplate("LLLL")
        let monthYearFormatter = DateFormatter()
        monthYearFormatter.calendar = calendar
        monthYearFormatter.setLocalizedDateFormatFromTemplate("LLLL yyyy")

        let today = calendar.startOfDay(for: now)
        var order: [String] = []
        var buckets: [String: [HistoryEntry]] = [:]

        for entry in entries.sorted(by: { $0.date > $1.date }) {
            let day = calendar.startOfDay(for: entry.date)
            let days = calendar.dateComponents([.day], from: day, to: today).day ?? 0
            let title: String
            if days <= 0 {
                title = "Today"
            } else if days == 1 {
                title = "Yesterday"
            } else if days < 7 {
                title = "Previous 7 Days"
            } else if days < 30 {
                title = "Previous 30 Days"
            } else if calendar.isDate(entry.date, equalTo: now, toGranularity: .year) {
                title = monthFormatter.string(from: entry.date)
            } else {
                title = monthYearFormatter.string(from: entry.date)
            }
            if buckets[title] == nil {
                order.append(title)
                buckets[title] = []
            }
            buckets[title]?.append(entry)
        }
        return order.map { HistorySection(id: $0, entries: buckets[$0] ?? []) }
    }
}

// MARK: - Maths Notes

struct Note: Identifiable, Codable, Hashable {
    var id = UUID()
    var body: String
    var created: Date
    var modified: Date

    private var nonEmptyLines: [String] {
        body.components(separatedBy: "\n")
            .map { $0.trimmingCharacters(in: .whitespaces) }
            .filter { !$0.isEmpty }
    }

    var title: String { nonEmptyLines.first ?? "New Note" }

    var preview: String {
        nonEmptyLines.dropFirst().first ?? "No additional text"
    }

    var lastResult: String? { MathNoteProcessor.results(in: body).last }

    var isBlank: Bool { nonEmptyLines.isEmpty }
}

@Observable
final class NotesStore {
    private static let fileName = "notes.json"

    private(set) var notes: [Note]

    init() {
        if let saved = JSONStorage.load([Note].self, from: Self.fileName) {
            notes = saved
        } else {
            notes = [Self.welcomeNote]
            JSONStorage.save(notes, to: Self.fileName)
        }
    }

    var sortedNotes: [Note] { notes.sorted { $0.modified > $1.modified } }

    func note(id: UUID) -> Note? { notes.first { $0.id == id } }

    @discardableResult
    func create() -> Note {
        let note = Note(body: "", created: .now, modified: .now)
        notes.append(note)
        save()
        return note
    }

    func update(id: UUID, body: String) {
        guard let index = notes.firstIndex(where: { $0.id == id }), notes[index].body != body else { return }
        notes[index].body = body
        notes[index].modified = .now
        save()
    }

    func delete(id: UUID) {
        notes.removeAll { $0.id == id }
        save()
    }

    func removeIfBlank(id: UUID) {
        if note(id: id)?.isBlank == true { delete(id: id) }
    }

    private func save() {
        JSONStorage.save(notes, to: Self.fileName)
    }

    static var welcomeNote: Note {
        Note(
            body: """
            Welcome to Maths Notes
            Type a sum and finish it with = to see the answer.
            500 × 10 = 5,000
            (1,250 + 750) ÷ 4 = 500
            √144 + 2^3 = 20
            Dinner: £86 + 12.5% = 96.75
            Rent split: 1,850 ÷ 3 = 616.6666667
            """,
            created: .now,
            modified: .now
        )
    }
}
