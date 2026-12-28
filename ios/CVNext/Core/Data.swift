import Foundation
import UIKit

struct Grade: Hashable {
    var subject: String, date: String, value: String
    var decimal: Double?
    var type: String, notes: String, period: String
    var periodPos: Int
    var counts: Bool
    var id: Int = 0
    /// Peso del voto nella media: 1 = 100%.
    var weight: Double = 1

    /// "Peso 50%" quando il voto non pesa il 100%, altrimenti vuoto.
    var weightLabel: String { abs(weight - 1) < 1e-6 ? "" : "Peso \(Int((weight * 100).rounded()))%" }
}

/// Classeviva manda il peso in `weightFactor` come percentuale (100 = peso pieno).
/// Se arrivasse come frazione (1 = peso pieno) lo si riconosce dal valore: nessun peso reale è sotto il 5%.
func gradeWeight(_ raw: Double?) -> Double {
    guard let raw, !raw.isNaN, raw >= 0 else { return 1 }
    return raw >= 5 ? raw / 100 : raw
}

struct Event: Hashable {
    var date: String, time: String, subject: String, author: String, notes: String
    var homework: Bool
    var id: Int = 0
    var cls: String = ""
}

struct Absence: Hashable { var date: String, type: String; var justified: Bool; var reason: String }
struct Attachment: Hashable { var name: String; var num: Int }
struct Notice: Hashable {
    var title: String, date: String
    var read: Bool
    var category: String, code: String
    var id: Int
    var attachments: [Attachment]
    /// Cosa chiede la circolare sul registro: firma, adesione, risposta o file.
    var actions: [NoticeAction] = []
}

enum NoticeAction: String, CaseIterable, Hashable {
    case sign = "needSign", join = "needJoin", reply = "needReply", file = "needFile"

    var label: String {
        switch self { case .sign: "firma"; case .join: "adesione"; case .reply: "risposta"; case .file: "un file" }
    }

    /// "Da firmare", "Richiede adesione e risposta", ...
    static func summary(_ list: [NoticeAction]) -> String {
        if list.isEmpty { return "" }
        if list == [.sign] { return "Da firmare" }
        let l = list.map(\.label)
        return "Richiede " + (l.count == 1 ? l[0] : l.dropLast().joined(separator: ", ") + " e " + l.last!)
    }
}

/// Testo della circolare e se sul registro risulta già una risposta (firma, adesione, testo o file).
struct NoticeBody { var text: String; var answered: Bool }
struct Lesson: Hashable { var date: String; var hour: Int, hours: Int; var subject: String, topic: String, author: String; var cls: String = "" }

struct Period: Hashable {
    var pos: Int, name: String, start: String, end: String
    var current: Bool {
        let today = Day.iso(Date())
        let s = String(start.prefix(10)), e = String(end.prefix(10))
        return s.count == 10 && e.count == 10 && today >= s && today <= e
    }
}

struct School { var name: String, city: String }
struct Payment: Hashable { var id: String, title: String, amount: String, due: String }
struct NoteItem: Hashable {
    var type: String, date: String, author: String, text: String; var read: Bool; var id: Int = 0; var code = ""
    /// Classeviva manda il testo delle note non ancora lette come "...": si ottiene solo segnandole come lette.
    var hidden: Bool { text.trimmingCharacters(in: CharacterSet(charactersIn: ".…").union(.whitespacesAndNewlines)).isEmpty }
}

struct DidContent: Hashable { var id: Int, name: String, type: String, date: String }
struct DidFolder: Hashable { var name: String, date: String, contents: [DidContent] }
struct DidTeacher: Hashable { var name: String, folders: [DidFolder] }

enum Opened { case file(URL), link(String), text(String) }

struct SchoolDoc: Hashable { var hash: String, title: String }
struct SchoolReport: Hashable { var title: String, url: String }
struct Documents { var docs: [SchoolDoc], reports: [SchoolReport] }

extension Data {
    var isPdf: Bool { count > 4 && prefix(4) == Data("%PDF".utf8) }
}

extension Api {
    func grades() async throws -> [Grade] {
        try await get("/grades").list("grades").map {
            Grade(
                subject: $0.str("subjectDesc").pretty, date: $0.str("evtDate"), value: $0.str("displayValue"),
                decimal: $0.double("decimalValue"), type: $0.str("componentDesc"), notes: $0.str("notesForFamily"),
                period: $0.str("periodDesc"), periodPos: $0.int("periodPos"),
                counts: $0.str("color") != "blue" && !$0.bool("canceled") && !$0.bool("noAverage") && gradeWeight($0.double("weightFactor")) > 0, id: $0.int("evtId"),
                weight: gradeWeight($0.double("weightFactor"))
            )
        }.sorted { $0.date > $1.date }
    }

    /// Agenda dei 30 giorni prima e dopo oggi.
    func agenda() async throws -> [Event] {
        let today = Day.today
        return try await agenda(from: Day.add(today, -30), to: Day.add(today, 30))
    }

    /// Tutta l'agenda dell'anno scolastico in corso, per l'elenco completo delle verifiche.
    func yearAgenda() async throws -> [Event] {
        let year = Day.schoolYear()
        return try await agenda(from: year.start, to: year.end, cacheAs: "/agenda/year")
    }

    /// I compiti assegnati dalla sezione "Compiti" del registro (rest/w1 homeworks) non sono nell'agenda dell'app ufficiale
    /// (rest/v1): si aggiungono quelli che scadono nel periodo, saltando quelli già presenti in agenda con lo stesso testo.
    func agenda(from: Date, to: Date, cacheAs: String? = nil) async throws -> [Event] {
        let path = "/agenda/all/\(Day.basic(from))/\(Day.basic(to))"
        let o: JSON
        if let cacheAs { o = try await get(path, cacheAs: cacheAs) } else { o = try await get(path) }
        let events = o.list("agenda").map { self.event($0) }
        let known = Set(events.map { $0.date + Api.key($0.notes) })
        let start = Day.iso(from), end = Day.iso(to)
        // Se il registro web non risponde valgono i compiti dell'ultima volta: altrimenti sparirebbero dall'app
        // e al controllo successivo tornerebbero tutti come notifiche nuove.
        var web = try? await webGet("/homeworks/index")
        if web == nil { web = try? await Api.$cacheOnly.withValue(true) { try await webGet("/homeworks/index") } }
        let homework = (web?.list("items") ?? []).map { self.homework($0) }
            .filter { $0.date.count == 10 && $0.date >= start && $0.date <= end && !known.contains($0.date + Api.key($0.notes)) }
        return (events + homework).sorted { $0.date + $0.time < $1.date + $1.time }
    }

    /// Un compito della sezione "Compiti" del registro, con la scadenza come data dell'evento.
    private func homework(_ o: JSON) -> Event {
        Event(
            date: String(o.str("expiryDate").prefix(10)), time: String(o.str("expiryTime").prefix(5)),
            subject: o.str("subjectDesc").pretty, author: o.str("teacherName").pretty,
            notes: o.str("homeworkDesc"), homework: true, id: o.int("evtId"), cls: ""
        )
    }

    private static func key(_ s: String) -> String {
        String(Rx("[^\\p{L}\\p{N}]+").replace(s.plain, " ").trimmingCharacters(in: .whitespaces).prefix(40))
    }

    private func event(_ o: JSON) -> Event {
        let begin = o.str("evtDatetimeBegin")
        let time = o.bool("isFullDay") ? "" : String(begin.dropFirst(11).prefix(5))
        let linked = o["homeworkId"].map { !($0 is NSNull) } ?? false
        return Event(
            date: String(begin.prefix(10)), time: time, subject: o.str("subjectDesc").pretty, author: o.str("authorName").pretty,
            notes: o.str("notes"), homework: o.str("evtCode") == "AGHW" || linked,
            id: o.int("evtId"), cls: o.str("classDesc")
        )
    }

    func absences() async throws -> [Absence] {
        try await get("/absences/details").list("events").map {
            let code = $0.str("evtCode")
            let type = code == "ABA0" ? "Assenza"
                : code.hasPrefix("ABA") ? "Assenza parziale"
                : code.hasPrefix("ABU") ? "Uscita anticipata" : "Ritardo"
            return Absence(date: $0.str("evtDate"), type: type, justified: $0.bool("isJustified"), reason: $0.str("justifReasonDesc"))
        }.sorted { $0.date > $1.date }
    }

    func notices() async throws -> [Notice] {
        try await get("/noticeboard").list("items").map { it in
            Notice(
                title: it.str("cntTitle"), date: it.str("pubDT"), read: it.bool("readStatus"), category: it.str("cntCategory"),
                code: it.str("evtCode"), id: it.int("pubId"),
                attachments: it.list("attachments").map { Attachment(name: $0.str("fileName"), num: $0.int("attachNum", 1)) },
                actions: NoticeAction.allCases.filter { a in it.bool(a.rawValue) }
            )
        }.sorted { $0.date > $1.date }
    }

    /// Apre la comunicazione (e la segna come letta). Il testo arriva in HTML.
    func readNotice(_ n: Notice) async throws -> String { try await openNotice(n).text }

    /// Segna la circolare come letta e ne legge il testo e la risposta già data sul registro.
    func openNotice(_ n: Notice) async throws -> NoticeBody {
        let res = try await post("/noticeboard/read/\(n.code)/\(n.id)/101")
        let html = res.obj("item")?.str("text") ?? ""
        var text = ""
        if !html.isEmpty { text = await MainActor.run { htmlToText(html) } }
        return NoticeBody(text: text, answered: res.obj("reply").map(replyGiven) ?? false)
    }

    func attachment(_ n: Notice, _ a: Attachment) async throws -> URL {
        let file = Api.downloads.appendingPathComponent("notice_\(n.id)_\(a.num).pdf")
        if let size = try? file.resourceValues(forKeys: [.fileSizeKey]).fileSize, size > 0 { return file }
        func download() async -> Data? {
            if let d = try? await bytes("/noticeboard/attach/\(n.code)/\(n.id)/\(a.num)"), d.isPdf { return d }
            if let d = try? await bytes("/noticeboard/attach/\(n.code)/\(n.id)/101"), d.isPdf { return d }
            return nil
        }
        // Una circolare appena arrivata (ad esempio aperta da una notifica) dà 404 sugli allegati finché non risulta letta:
        // se il primo tentativo fallisce la segna come letta e riprova.
        var data = await download()
        if data == nil {
            _ = try? await readNotice(n)
            try? await Task.sleep(for: .milliseconds(800))
            data = await download()
        }
        guard let data else { throw ApiError("Allegato non ancora disponibile. Riprova tra qualche secondo.") }
        try data.write(to: file)
        return file
    }

    func periods() async throws -> [Period] {
        var seen = Set<Int>()
        return try await get("/periods").list("periods")
            .map { Period(pos: $0.int("periodPos"), name: $0.str("periodDesc").pretty, start: $0.str("dateStart"), end: $0.str("dateEnd")) }
            .filter { !$0.name.trimmed.isEmpty && seen.insert($0.pos).inserted }
            .sorted { $0.pos < $1.pos }
    }

    func school() async throws -> School {
        let c = try await get("/card").obj("card") ?? [:]
        let name = [c.str("schName").pretty, c.str("schDedication").replacingOccurrences(of: "\"", with: "").trimmed.pretty]
            .filter { !$0.trimmed.isEmpty }.joined(separator: " ")
        return School(
            name: Rx("\\s+").replace(name, " "),
            city: [c.str("schCity").pretty, c.str("schProv").uppercased()].filter { !$0.trimmed.isEmpty }.joined(separator: " ")
        )
    }

    func payments() async throws -> [Payment] {
        let raw = try await webPage(Endpoints.payments(try await studentId()))
        guard let json = (try? JSONSerialization.jsonObject(with: Data(raw.utf8))) as? JSON else {
            throw ApiError("Impossibile accedere ai pagamenti online (sessione web scaduta)")
        }
        let today = Day.iso(Date())
        return json.list("items").flatMap { e in
            e.list("payPlan").filter {
                $0.int("payStatus") == 1 && $0.str("deadlineDate") >= today && ($0.double("amountPaid") ?? 0) < ($0.double("amountDue") ?? 0)
            }.map {
                Payment(id: $0.str("payId"), title: e.str("evtDesc").trimmed.lowercased().capFirst, amount: num($0.double("amountDue") ?? 0), due: $0.str("deadlineDate"))
            }
        }.sorted { $0.due < $1.due }
    }

    /// Le ore consecutive della stessa lezione vengono unite ("2-3").
    func lessons(from: Date, to: Date) async throws -> [Lesson] {
        let list = try await get("/lessons/\(Day.basic(from))/\(Day.basic(to))").list("lessons").map {
            Lesson(date: $0.str("evtDate"), hour: $0.int("evtHPos"), hours: max($0.int("evtDuration", 1), 1),
                   subject: $0.str("subjectDesc").pretty, topic: $0.str("lessonArg"), author: $0.str("authorName").pretty, cls: $0.str("classDesc"))
        }.sorted { ($0.date, $0.hour) < ($1.date, $1.hour) }
        var out: [Lesson] = []
        for l in list {
            if let p = out.last, p.date == l.date, p.subject == l.subject, p.topic == l.topic, p.hour + p.hours == l.hour {
                out[out.count - 1].hours += l.hours
            } else {
                out.append(l)
            }
        }
        return out
    }

    func notes() async throws -> [NoteItem] {
        let o = try await get("/notes/all")
        let types = [("NTCL", "Nota disciplinare"), ("NTWN", "Richiamo"), ("NTTE", "Annotazione"), ("NTST", "Sanzione disciplinare")]
        return types.flatMap { key, label in
            o.list(key).map { NoteItem(type: label, date: $0.str("evtDate"), author: $0.str("authorName").pretty, text: $0.str("evtText"), read: $0.bool("readStatus"), id: $0.int("evtId"), code: key) }
        }.sorted { $0.date > $1.date }
    }

    /// Apre la nota (e la segna come letta): solo così il registro manda il testo.
    func readNote(_ n: NoteItem) async throws -> String {
        try await post("/notes/\(n.code)/read/\(n.id)").obj("event")?.str("evtText").trimmed ?? ""
    }

    func didactics() async throws -> [DidTeacher] {
        try await get("/didactics").list("didacticts").map { t in
            DidTeacher(name: t.str("teacherName").pretty, folders: t.list("folders").map { f in
                DidFolder(name: f.str("folderName"), date: f.str("lastShareDT"), contents: f.list("contents").map {
                    DidContent(id: $0.int("contentId"), name: $0.str("contentName"), type: $0.str("objectType"), date: $0.str("shareDT"))
                })
            }.sorted { $0.date > $1.date })
        }.filter { !$0.folders.isEmpty }.sorted { $0.name < $1.name }
    }

    func didacticItem(_ c: DidContent) async throws -> Opened {
        let data = try await bytes("/didactics/item/\(c.id)")
        if !data.isPdf, let item = ((try? JSONSerialization.jsonObject(with: data)) as? JSON)?.obj("item") {
            if let link = item.str("link").ifBlank { return .link(link) }
            if let text = item.str("text").ifBlank { return .text(text) }
        }
        let ext = data.isPdf ? "pdf" : String((c.name.contains(".") ? (c.name.split(separator: ".").last.map(String.init) ?? "bin") : "bin").lowercased().prefix(5))
        let file = Api.downloads.appendingPathComponent("did_\(c.id).\(ext)")
        try data.write(to: file)
        return .file(file)
    }

    func documents() async throws -> Documents {
        let o = try await post("/documents")
        return Documents(
            docs: o.list("documents").map { SchoolDoc(hash: $0.str("hash"), title: $0.str("desc")) },
            reports: o.list("schoolReports").map { SchoolReport(title: $0.str("desc"), url: $0.str("viewLink")) }
        )
    }

    func document(_ d: SchoolDoc) async throws -> URL {
        let file = Api.downloads.appendingPathComponent("doc_\(d.hash).pdf")
        if let size = try? file.resourceValues(forKeys: [.fileSizeKey]).fileSize, size > 0 { return file }
        _ = try? await post("/documents/check/\(d.hash)")
        let data = try await postBytes("/documents/read/\(d.hash)")
        guard data.isPdf else { throw ApiError("Documento non disponibile") }
        try data.write(to: file)
        return file
    }
}

@MainActor
func htmlToText(_ html: String) -> String {
    guard let data = html.data(using: .utf8),
          let s = try? NSAttributedString(data: data, options: [.documentType: NSAttributedString.DocumentType.html, .characterEncoding: String.Encoding.utf8.rawValue], documentAttributes: nil)
    else { return html }
    return s.string.trimmed
}

// MARK: medie

extension Array where Element == Double {
    var avg: Double? { isEmpty ? nil : reduce(0, +) / Double(count) }
}

/// La risposta conta come data se c'è un'adesione, un testo, un file o una firma (campi null finché non si risponde).
func replyGiven(_ reply: JSON) -> Bool {
    if reply.bool("replJoin") { return true }
    return ["replText", "replFile", "replSign"].contains { k in
        let v = reply.str(k).trimmed
        return !v.isEmpty && v != "false" && v != "0"
    }
}

/// Somma dei voti moltiplicati per il loro peso e somma dei pesi: la media è sum / weight.
struct Tally {
    var sum: Double, weight: Double
    var avg: Double? { weight > 0 ? sum / weight : nil }
    init(sum: Double, weight: Double) { self.sum = sum; self.weight = weight }
    init(_ values: [Double]) { self.init(sum: values.reduce(0, +), weight: Double(values.count)) }
}

extension Array where Element == Grade {
    var tally: Tally {
        let l = filter { $0.counts && $0.decimal != nil && $0.weight > 0 }
        return Tally(sum: l.reduce(0) { $0 + $1.decimal! * $1.weight }, weight: l.reduce(0) { $0 + $1.weight })
    }
    /// Media ponderata dei voti che fanno media, come nel registro.
    var gradeAvg: Double? { tally.avg }
    var subjectsAvg: Double? { Dictionary(grouping: self, by: \.subject).values.compactMap { $0.gradeAvg }.avg }
}

/// Cosa serve per portare la media dei voti almeno a un obiettivo.
enum Needed { case reached, one(Double), two(Double), impossible }

private func quarterUp(_ x: Double) -> Double { (x * 4 - 1e-9).rounded(.up) / 4 }

/// Il voto minimo al prossimo compito (con peso pieno) per non scendere sotto [target].
func keepGrade(_ t: Tally, _ target: Double) -> Double {
    min(max(quarterUp(target * (t.weight + 1) - t.sum), 1), 10)
}
func keepGrade(_ values: [Double], _ target: Double) -> Double { keepGrade(Tally(values), target) }

/// Il voto che serve ai prossimi compiti, ognuno con peso pieno, per arrivare a [target].
func neededGrade(_ t: Tally, _ target: Double) -> Needed {
    if t.weight > 0 && t.sum / t.weight >= target - 1e-9 { return .reached }
    let one = quarterUp(target * (t.weight + 1) - t.sum)
    if one <= 10 { return .one(max(one, 1)) }
    let two = quarterUp((target * (t.weight + 2) - t.sum) / 2)
    return two <= 10 ? .two(two) : .impossible
}
func neededGrade(_ values: [Double], _ target: Double) -> Needed { neededGrade(Tally(values), target) }
