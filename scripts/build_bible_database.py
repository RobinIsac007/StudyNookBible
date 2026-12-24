#!/usr/bin/env python3
"""Build the bundled SQLite Bible database from the retained Scripture source archives.

The verse text is retained verbatim after removing presentation markup.
The complete, unchanged source archives and their license files are kept in data-sources/.
"""
from __future__ import annotations

import argparse
import hashlib
import re
import sqlite3
import xml.etree.ElementTree as ET
import zipfile
from contextlib import closing
from pathlib import Path
from tempfile import TemporaryDirectory

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "app/src/main/assets/bible_content.db"
CATHOLIC_SOURCE = ROOT / "data-sources/eng-web-c_usfx.zip"
CATHOLIC_ID = "eng-web-c"
DOUAY_SOURCE = ROOT / "data-sources/engDRA_usfx.zip"
DOUAY_RHEIMS_ID = "engDRA"
THIRUVIVILIAM_ID = "tam-thiruviviliam"
SOURCES = [
    (ROOT / "data-sources/tamilov_bsi_1957_source.zip", "tamtcv", "Tamil", "TOV"),
    (ROOT / "data-sources/engwebp_usfm.zip", "engwebp", "English", "WEB"),
    (ROOT / "data-sources/mal1910_tfbf_usfm.zip", "mal1910", "Malayalam", "MAL"),
]

BOOK_NAMES = {
    "GEN": ("ஆதியாகமம்", "Genesis"), "EXO": ("யாத்திராகமம்", "Exodus"),
    "LEV": ("லேவியராகமம்", "Leviticus"), "NUM": ("எண்ணாகமம்", "Numbers"),
    "DEU": ("உபாகமம்", "Deuteronomy"), "JOS": ("யோசுவா", "Joshua"),
    "JDG": ("நியாயாதிபதிகள்", "Judges"), "RUT": ("ரூத்", "Ruth"),
    "1SA": ("1 சாமுவேல்", "1 Samuel"), "2SA": ("2 சாமுவேல்", "2 Samuel"),
    "1KI": ("1 இராஜாக்கள்", "1 Kings"), "2KI": ("2 இராஜாக்கள்", "2 Kings"),
    "1CH": ("1 நாளாகமம்", "1 Chronicles"), "2CH": ("2 நாளாகமம்", "2 Chronicles"),
    "EZR": ("எஸ்றா", "Ezra"), "NEH": ("நெகேமியா", "Nehemiah"),
    "EST": ("எஸ்தர்", "Esther"), "JOB": ("யோபு", "Job"),
    "PSA": ("சங்கீதம்", "Psalms"), "PRO": ("நீதிமொழிகள்", "Proverbs"),
    "ECC": ("பிரசங்கி", "Ecclesiastes"), "SNG": ("உன்னதப்பாட்டு", "Song of Solomon"),
    "ISA": ("ஏசாயா", "Isaiah"), "JER": ("எரேமியா", "Jeremiah"),
    "LAM": ("புலம்பல்", "Lamentations"), "EZK": ("எசேக்கியேல்", "Ezekiel"),
    "DAN": ("தானியேல்", "Daniel"), "HOS": ("ஓசியா", "Hosea"),
    "JOL": ("யோவேல்", "Joel"), "AMO": ("ஆமோஸ்", "Amos"),
    "OBA": ("ஒபதியா", "Obadiah"), "JON": ("யோனா", "Jonah"),
    "MIC": ("மீகா", "Micah"), "NAM": ("நாகூம்", "Nahum"),
    "HAB": ("ஆபகூக்", "Habakkuk"), "ZEP": ("செப்பனியா", "Zephaniah"),
    "HAG": ("ஆகாய்", "Haggai"), "ZEC": ("சகரியா", "Zechariah"),
    "MAL": ("மல்கியா", "Malachi"), "MAT": ("மத்தேயு", "Matthew"),
    "MRK": ("மாற்கு", "Mark"), "LUK": ("லூக்கா", "Luke"),
    "JHN": ("யோவான்", "John"), "ACT": ("அப்போஸ்தலர்", "Acts"),
    "ROM": ("ரோமர்", "Romans"), "1CO": ("1 கொரிந்தியர்", "1 Corinthians"),
    "2CO": ("2 கொரிந்தியர்", "2 Corinthians"), "GAL": ("கலாத்தியர்", "Galatians"),
    "EPH": ("எபேசியர்", "Ephesians"), "PHP": ("பிலிப்பியர்", "Philippians"),
    "COL": ("கொலோசெயர்", "Colossians"), "1TH": ("1 தெசலோனிக்கேயர்", "1 Thessalonians"),
    "2TH": ("2 தெசலோனிக்கேயர்", "2 Thessalonians"), "1TI": ("1 தீமோத்தேயு", "1 Timothy"),
    "2TI": ("2 தீமோத்தேயு", "2 Timothy"), "TIT": ("தீத்து", "Titus"),
    "PHM": ("பிலேமோன்", "Philemon"), "HEB": ("எபிரெயர்", "Hebrews"),
    "JAS": ("யாக்கோபு", "James"), "1PE": ("1 பேதுரு", "1 Peter"),
    "2PE": ("2 பேதுரு", "2 Peter"), "1JN": ("1 யோவான்", "1 John"),
    "2JN": ("2 யோவான்", "2 John"), "3JN": ("3 யோவான்", "3 John"),
    "JUD": ("யூதா", "Jude"), "REV": ("வெளிப்படுத்தின விசேஷம்", "Revelation"),
}

# The archive contains other canons as well. Use Greek Esther and Daniel in the Catholic canon.
CATHOLIC_ADDITIONS = {
    "TOB": "Tobit",
    "JDT": "Judith",
    "ESG": "Esther (Greek)",
    "WIS": "Wisdom",
    "SIR": "Sirach",
    "BAR": "Baruch",
    "1MA": "1 Maccabees",
    "2MA": "2 Maccabees",
    "DAG": "Daniel (Greek)",
}
CATHOLIC_BOOKS = (BOOK_NAMES.keys() - {"EST", "DAN"}) | CATHOLIC_ADDITIONS.keys()


MARKER = re.compile(r"\\([A-Za-z0-9-]+)\*?")
INLINE_SKIP = {"f", "fe", "x", "fig"}


CHARACTER_STYLES = r"add|bd|bdit|bk|dc|em|it|k|nd|no|ord|pn|pro|qt|sc|sig|sls|tl|wj|wh|wg|wa|w"


def clean_usfm(text: str) -> str:
    text = re.sub(r"\\(?:f|fe|x)\s.*?\\(?:f|fe|x)\*", "", text, flags=re.S)
    # Word-level markup, plain or nested (\+w), may carry attributes after "|".
    # Only the attribute inside the marker is dropped; text glued after the closing
    # marker (’s, ?, commas) belongs to the verse and must be kept.
    text = re.sub(r"\\\+?(w|wh|wg|wa)\s+([^|\\]*?)(?:\|[^\\]*)?\\\+?\1\*", r"\2", text)
    # Opening and closing character-style markers vanish without adding spaces.
    text = re.sub(r"\\\+?(?:" + CHARACTER_STYLES + r")\*", "", text)
    text = re.sub(r"\\\+?(?:" + CHARACTER_STYLES + r")(?:\s+|(?=\\)|$)", "", text)
    # Any remaining marker (paragraph, poetry, selah) separates words.
    text = re.sub(r"\\\+?[A-Za-z0-9-]+\*?", " ", text)
    if "|" in text or "\\" in text:
        raise ValueError(f"Unparsed USFM markup left in verse text: {text!r}")
    text = re.sub(r"\s+", " ", text).strip()
    return text


FOOTNOTE = re.compile(r"\\f\s+\S+\s+(.*?)\\f\*", re.S)


def footnotes_of(raw: str) -> list[tuple[int, str]]:
    """The footnotes in a verse's raw USFM, each with where it sits in the cleaned verse text."""
    notes = []
    for match in FOOTNOTE.finditer(raw):
        body = re.sub(r"\\fr\s+[^\\]*", "", match.group(1))
        body = re.sub(r"\\f(?:qa|t|q|k|l|w|p|v)\*?\s*", " ", body)
        text = clean_usfm(body)
        if text:
            notes.append((len(clean_usfm(raw[:match.start()])), text))
    return notes


def parse_book(data: str, translation: str, book_code: str, notes: list | None = None):
    """The verses of one USFM book; footnotes are added to [notes] when it is given."""
    chapter = 0
    current_verse = None
    chunks: list[str] = []
    verses = []

    def flush():
        nonlocal chunks, current_verse
        if current_verse is not None:
            raw = " ".join(chunks)
            value = clean_usfm(raw)
            if value:
                verses.append((translation, book_code, chapter, current_verse, value))
                if notes is not None:
                    notes.extend((translation, book_code, chapter, current_verse, position, text) for position, text in footnotes_of(raw))
        chunks = []

    for line in data.splitlines():
        line = line.strip()
        if line.startswith("\\c "):
            flush()
            chapter = int(line.split()[1])
            current_verse = None
        elif line.startswith("\\v "):
            flush()
            match = re.match(r"\\v\s+(\d+[a-z]?)\s*(.*)", line)
            if match:
                current_verse = int(re.match(r"\d+", match.group(1)).group())
                chunks = [match.group(2)]
        elif current_verse is not None and line and not line.startswith("\\"):
            chunks.append(line)
        elif current_verse is not None and line.startswith(("\\q", "\\m", "\\p", "\\pi", "\\li")):
            chunks.append(line)
    flush()
    return verses


def malayalam_book_names() -> dict[str, str]:
    names = {}
    archive = ROOT / "data-sources/mal1910_tfbf_usfm.zip"
    with zipfile.ZipFile(archive) as zf:
        for filename in zf.namelist():
            match = re.match(r"\d+_([A-Z0-9]{3})FBml\.usfm$", Path(filename).name)
            if not match:
                continue
            raw = zf.read(filename).decode("utf-8-sig")
            toc = re.search(r"(?m)^\\toc2\s+(.+)$", raw) or re.search(r"(?m)^\\h\s+(.+)$", raw)
            if toc:
                names[match.group(1)] = toc.group(1).strip()
    return names


def parse_usfx_book(book: ET.Element, translation_id: str, book_id: str):
    code = book.attrib["id"]
    chapter = 0
    verse = None
    chunks: list[str] = []
    rows = []

    def walk(element: ET.Element):
        nonlocal chapter, verse
        if element.tag == "c":
            chapter = int(element.attrib["id"])
        elif element.tag == "v":
            if verse is not None:
                raise ValueError(f"{code} {chapter}: verse {verse} has no end marker")
            verse = element.attrib["id"]
        elif element.tag == "ve":
            value = " ".join("".join(chunks).split())
            # Some verse markers contain only a note for text omitted in this edition.
            if value:
                rows.append((translation_id, book_id, chapter, int(verse), value))
            verse = None
            chunks.clear()
        elif element.tag not in {"f", "x"}:
            if verse is not None and element.text:
                chunks.append(element.text)
            for child in element:
                walk(child)
                if verse is not None and child.tail:
                    chunks.append(child.tail)

    walk(book)
    if verse is not None:
        raise ValueError(f"{code} {chapter}: verse {verse} has no end marker")
    return rows


def import_catholic(db: sqlite3.Connection):
    with zipfile.ZipFile(CATHOLIC_SOURCE) as archive:
        with archive.open("eng-web-c_usfx.xml") as source:
            books = ET.parse(source).getroot().findall("book")

    imported = set()
    for book in books:
        code = book.attrib["id"]
        if code not in CATHOLIC_BOOKS:
            continue
        rows = parse_usfx_book(book, CATHOLIC_ID, code)
        if not rows or code in imported:
            raise ValueError(f"Invalid {CATHOLIC_ID} book: {code}")
        db.executemany("INSERT INTO verses VALUES(?,?,?,?,?)", rows)
        imported.add(code)
    if imported != CATHOLIC_BOOKS or len(imported) != 73:
        raise ValueError(f"Incomplete Catholic canon: missing {CATHOLIC_BOOKS - imported}")


def import_douay_rheims(db: sqlite3.Connection) -> None:
    with zipfile.ZipFile(DOUAY_SOURCE) as archive:
        with archive.open("engDRA_usfx.xml") as source:
            books = ET.parse(source).getroot().findall("book")

    expected_books = (CATHOLIC_BOOKS - {"ESG", "DAG"}) | {"EST", "DAN"}
    if len(books) != 73 or {book.get("id") for book in books} != expected_books:
        raise ValueError("Expected all 73 Douay–Rheims books")

    db.execute("INSERT INTO translations VALUES(?,?,?,?)", (
        DOUAY_RHEIMS_ID, "Douay–Rheims (1899)", "English", "American Edition of 1899"
    ))
    # Keep the extended Esther and Daniel distinct from the shorter 66-book editions.
    aliases = {"EST": "ESG", "DAN": "DAG"}
    for order, book in enumerate(books, 1):
        code = book.attrib["id"]
        book_id = aliases.get(code, code)
        name = book.findtext("toc[@level='2']", "").strip()
        rows = parse_usfx_book(book, DOUAY_RHEIMS_ID, book_id)
        source_refs = [verse.attrib["bcv"] for verse in book.iter("v")]
        imported_refs = [f"{code}.{chapter}.{verse}" for _, _, chapter, verse, _ in rows]
        source_chapters = [int(chapter.attrib["id"]) for chapter in book.iter("c")]
        if (
            not name
            or not rows
            or imported_refs != source_refs
            or len(set(imported_refs)) != len(imported_refs)
            or sorted({row[2] for row in rows}) != source_chapters
        ):
            raise ValueError(f"Invalid or incomplete Douay–Rheims book: {code}")
        db.execute(
            "INSERT INTO edition_books(translation_id, book_id, sort_order, name_en) VALUES(?,?,?,?)",
            (DOUAY_RHEIMS_ID, book_id, order, name),
        )
        db.executemany("INSERT INTO verses VALUES(?,?,?,?,?)", rows)


def import_thiruviviliam(db: sqlite3.Connection, source: Path) -> None:
    """Import a publisher-approved Catholic USFM archive using its printed references."""
    aliases = {"EST": "ESG", "DAN": "DAG"}
    publication_material = {"FRT", "INT", "BAK", "GLO", "CNC", "TDX", "NDX", "OTH"}
    books = {}
    with zipfile.ZipFile(source) as archive:
        for item in sorted(archive.infolist(), key=lambda entry: entry.filename.casefold()):
            if item.is_dir() or Path(item.filename).suffix.lower() not in {".usfm", ".sfm"}:
                continue
            data = archive.read(item).decode("utf-8-sig")
            identifier = re.search(r"(?m)^\s*\\id[ \t]+([A-Z0-9]{3})\b", data)
            if identifier is None:
                raise ValueError(f"Missing USFM book ID in {item.filename}")
            source_code = identifier.group(1)
            if source_code in publication_material:
                continue
            code = aliases.get(source_code, source_code)
            if code not in CATHOLIC_BOOKS or code in books:
                raise ValueError(f"Unsupported or duplicate Thiruviviliam book: {source_code}")
            name = re.search(r"(?m)^\s*\\toc2[ \t]+([^\r\n]+)", data)
            if name is None:
                name = re.search(r"(?m)^\s*\\h[ \t]+([^\r\n]+)", data)
            if name is None:
                raise ValueError(f"Missing printed book name for {source_code}")
            labels = re.findall(r"\\v[ \t]+([^\s\\]+)", data)
            if any(re.fullmatch(r"[1-9]\d*", label) is None for label in labels):
                raise ValueError(f"{source_code} contains verse labels that need an explicit mapping")
            rows = parse_book(data, THIRUVIVILIAM_ID, code)
            chapters = sorted({row[2] for row in rows})
            if not chapters or chapters != list(range(1, chapters[-1] + 1)):
                raise ValueError(f"Invalid or missing chapters in {source_code}")
            if len(rows) != len(labels) or len({(row[2], row[3]) for row in rows}) != len(rows):
                raise ValueError(f"Unparsed, empty, or duplicate verses in {source_code}")
            books[code] = (name.group(1).strip(), rows)

    if books.keys() != CATHOLIC_BOOKS:
        raise ValueError(f"Incomplete Thiruviviliam Catholic canon; missing: {', '.join(sorted(CATHOLIC_BOOKS - books.keys()))}")

    db.execute("INSERT INTO translations VALUES(?,?,?,?)", (
        THIRUVIVILIAM_ID, "Thiruviviliam (1995)", "Tamil", "1995 Tamil Common Language Bible"
    ))
    for order, (code, (name, rows)) in enumerate(books.items(), 1):
        db.execute("INSERT INTO edition_books(translation_id, book_id, sort_order, name_ta) VALUES(?,?,?,?)", (THIRUVIVILIAM_ID, code, order, name))
        db.executemany("INSERT INTO verses VALUES(?,?,?,?,?)", rows)


# OpenBible.info (CC-BY) cross-references: book names there, USFM codes here.
OPENBIBLE_BOOKS = {
    "Gen": "GEN", "Exod": "EXO", "Lev": "LEV", "Num": "NUM", "Deut": "DEU", "Josh": "JOS", "Judg": "JDG", "Ruth": "RUT",
    "1Sam": "1SA", "2Sam": "2SA", "1Kgs": "1KI", "2Kgs": "2KI", "1Chr": "1CH", "2Chr": "2CH", "Ezra": "EZR", "Neh": "NEH",
    "Esth": "EST", "Job": "JOB", "Ps": "PSA", "Prov": "PRO", "Eccl": "ECC", "Song": "SNG", "Isa": "ISA", "Jer": "JER",
    "Lam": "LAM", "Ezek": "EZK", "Dan": "DAN", "Hos": "HOS", "Joel": "JOL", "Amos": "AMO", "Obad": "OBA", "Jonah": "JON",
    "Mic": "MIC", "Nah": "NAM", "Hab": "HAB", "Zeph": "ZEP", "Hag": "HAG", "Zech": "ZEC", "Mal": "MAL", "Matt": "MAT",
    "Mark": "MRK", "Luke": "LUK", "John": "JHN", "Acts": "ACT", "Rom": "ROM", "1Cor": "1CO", "2Cor": "2CO", "Gal": "GAL",
    "Eph": "EPH", "Phil": "PHP", "Col": "COL", "1Thess": "1TH", "2Thess": "2TH", "1Tim": "1TI", "2Tim": "2TI", "Titus": "TIT",
    "Phlm": "PHM", "Heb": "HEB", "Jas": "JAS", "1Pet": "1PE", "2Pet": "2PE", "1John": "1JN", "2John": "2JN", "3John": "3JN",
    "Jude": "JUD", "Rev": "REV",
}
CROSS_REFERENCE_MIN_VOTES = 3
CROSS_REFERENCES_PER_VERSE = 10


def import_cross_references(db):
    """The strongest links for each verse, as voted on OpenBible.info."""
    def point(text):
        book, chapter, verse = text.split(".")
        return OPENBIBLE_BOOKS[book], int(chapter), int(verse)

    by_verse: dict[tuple, list] = {}
    with zipfile.ZipFile(ROOT / "data-sources/openbible_cross_references.zip") as zf:
        lines = zf.read("cross_references.txt").decode("utf-8").splitlines()[1:]
    for line in lines:
        source, target, votes = line.split("\t")
        if int(votes) < CROSS_REFERENCE_MIN_VOTES:
            continue
        start, _, end = target.partition("-")
        to_book, to_chapter, to_verse = point(start)
        end_book, end_chapter, end_verse = point(end) if end else (to_book, to_chapter, to_verse)
        if end_book != to_book:
            continue
        by_verse.setdefault(point(source), []).append((int(votes), to_book, to_chapter, to_verse, end_chapter, end_verse))
    rows = []
    for (book, chapter, verse), links in by_verse.items():
        for order, (votes, *target) in enumerate(sorted(links, reverse=True)[:CROSS_REFERENCES_PER_VERSE]):
            rows.append((book, chapter, verse, order, *target))
    db.executemany("INSERT INTO cross_references VALUES(?,?,?,?,?,?,?,?,?)", rows)


def build_database(destination: Path, thiruviviliam_source: Path | None = None):
    mal_names = malayalam_book_names()
    if len(mal_names) != len(BOOK_NAMES):
        raise RuntimeError(f"Expected Malayalam names for all 66 books, found {len(mal_names)}")
    with closing(sqlite3.connect(destination)) as db:
        db.executescript("""
            PRAGMA journal_mode=DELETE;
            CREATE TABLE translations(id TEXT PRIMARY KEY, name TEXT NOT NULL, language TEXT NOT NULL, version TEXT NOT NULL);
            CREATE TABLE books(id TEXT PRIMARY KEY, sort_order INTEGER NOT NULL, name_ta TEXT NOT NULL, name_en TEXT NOT NULL, name_ml TEXT NOT NULL, testament TEXT NOT NULL);
            CREATE TABLE verses(translation_id TEXT NOT NULL, book_id TEXT NOT NULL, chapter INTEGER NOT NULL, verse INTEGER NOT NULL, text TEXT NOT NULL, PRIMARY KEY(translation_id, book_id, chapter, verse));
            CREATE INDEX idx_verses_passage ON verses(book_id, chapter, verse);
            CREATE TABLE edition_books(translation_id TEXT NOT NULL, book_id TEXT NOT NULL, sort_order INTEGER NOT NULL, name_ta TEXT NOT NULL DEFAULT '', name_en TEXT NOT NULL DEFAULT '', PRIMARY KEY(translation_id, book_id));
            CREATE TABLE footnotes(translation_id TEXT NOT NULL, book_id TEXT NOT NULL, chapter INTEGER NOT NULL, verse INTEGER NOT NULL, position INTEGER NOT NULL, text TEXT NOT NULL);
            CREATE INDEX idx_footnotes_chapter ON footnotes(translation_id, book_id, chapter);
            CREATE TABLE cross_references(book_id TEXT NOT NULL, chapter INTEGER NOT NULL, verse INTEGER NOT NULL, rank INTEGER NOT NULL, to_book TEXT NOT NULL, to_chapter INTEGER NOT NULL, to_verse INTEGER NOT NULL, to_end_chapter INTEGER NOT NULL, to_end_verse INTEGER NOT NULL, PRIMARY KEY(book_id, chapter, verse, rank)) WITHOUT ROWID;
            CREATE TABLE passage_mappings(book_id TEXT NOT NULL, chapter INTEGER NOT NULL, verse INTEGER NOT NULL, tamil_verse INTEGER NOT NULL, english_verse INTEGER NOT NULL, PRIMARY KEY(book_id, chapter, verse));
        """)
        db.executemany("INSERT INTO translations VALUES(?,?,?,?)", [
            ("tamtcv", "Tamil Old Version (BSI 1957)", "Tamil", "1957 BSI/Ceylon edition digitized by TFBF"),
            ("engwebp", "World English Bible", "English", "2020 stable text edition"),
            (CATHOLIC_ID, "World English Bible (Catholic Edition)", "English", "2020 stable text, Catholic book order"),
            ("mal1910", "Sathyavedapusthakam (Malayalam 1910)", "Malayalam", "1910 public-domain edition; digitized by TFBF volunteers"),
        ])
        for order, code in enumerate(BOOK_NAMES, 1):
            ta, en = BOOK_NAMES[code]
            db.execute("INSERT INTO books VALUES(?,?,?,?,?,?)", (code, order, ta, en, mal_names[code], "OT" if order <= 39 else "NT"))
        for order, (code, name) in enumerate(CATHOLIC_ADDITIONS.items(), len(BOOK_NAMES) + 1):
            db.execute("INSERT INTO books VALUES(?,?,?,?,?,?)", (code, order, "", name, "", "OT"))
        import_cross_references(db)
        import_catholic(db)
        import_douay_rheims(db)
        if thiruviviliam_source is not None:
            import_thiruviviliam(db, thiruviviliam_source)

        for archive, suffix, language, name in SOURCES:
            with zipfile.ZipFile(archive) as zf:
                for filename in zf.namelist():
                    if name == "TOV":
                        m = re.match(r"\d+_([A-Z0-9]{3})FBta\.usfm$", Path(filename).name)
                    elif name == "MAL":
                        m = re.match(r"\d+_([A-Z0-9]{3})FBml\.usfm$", Path(filename).name)
                    else:
                        m = re.match(r"\d+-([A-Z0-9]{3})" + suffix + r"\.usfm$", Path(filename).name)
                    if not m:
                        continue
                    code = m.group(1)
                    if code not in BOOK_NAMES:
                        continue
                    raw = zf.read(filename).decode("utf-8-sig")
                    notes: list = []
                    parsed = parse_book(raw, suffix, code, notes)
                    db.executemany("INSERT OR REPLACE INTO verses VALUES(?,?,?,?,?)", parsed)
                    db.executemany("INSERT INTO footnotes VALUES(?,?,?,?,?,?)", notes)
        db.execute("""INSERT INTO passage_mappings
            SELECT book_id, chapter, verse, verse, verse FROM verses WHERE translation_id='tamtcv'
            AND EXISTS (SELECT 1 FROM verses e WHERE e.translation_id='engwebp' AND e.book_id=verses.book_id AND e.chapter=verses.chapter AND e.verse=verses.verse)""")
        db.commit()
        db.execute("VACUUM")
        counts = dict(db.execute("SELECT translation_id, COUNT(*) FROM verses GROUP BY translation_id"))
        counts["footnotes"] = db.execute("SELECT COUNT(*) FROM footnotes").fetchone()[0]
        counts["cross_references"] = db.execute("SELECT COUNT(*) FROM cross_references").fetchone()[0]
        return counts


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--thiruviviliam-usfm", type=Path, help="Publisher-approved Thiruviviliam USFM ZIP")
    parser.add_argument("--output", type=Path, default=OUT)
    args = parser.parse_args()
    out = args.output.resolve()
    out.parent.mkdir(parents=True, exist_ok=True)
    with TemporaryDirectory(dir=out.parent) as temp:
        staged = Path(temp) / out.name
        counts = build_database(staged, args.thiruviviliam_usfm)
        with staged.open("rb") as database:
            checksum = hashlib.file_digest(database, "sha256").hexdigest()
        staged_checksum = staged.with_suffix(".sha256")
        staged_checksum.write_text(checksum + "\n", encoding="ascii")
        staged.replace(out)
        staged_checksum.replace(out.with_suffix(".sha256"))
    print(f"Created {out} with {counts}")


if __name__ == "__main__":
    main()
