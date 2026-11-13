#!/usr/bin/env python3
"""Build the bundled SQLite Bible database from the retained USFM source archives.

The verse text is retained verbatim after removing USFM presentation markers.
The complete, unchanged source archives and their license files are kept in data-sources/.
"""
from __future__ import annotations

import re
import sqlite3
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
OUT = ROOT / "app/src/main/assets/bible_content.db"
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

MARKER = re.compile(r"\\([A-Za-z0-9-]+)\*?")
INLINE_SKIP = {"f", "fe", "x", "fig"}


def clean_usfm(text: str) -> str:
    text = re.sub(r"\\(?:f|x)\s.*?\\(?:f|x)\*", " ", text, flags=re.S)
    text = re.sub(r"\\w\s+([^|\\]+)\|[^\\]*?\\w\*", r"\1", text)
    text = re.sub(r"\\\+?(?:add|bd|bdit|bk|dc|em|it|k|nd|no|ord|pn|pro|qt|sc|sig|sls|tl|wj|w)\s*", "", text)
    text = re.sub(r"\\\+?[A-Za-z0-9-]+\*?", " ", text)
    text = re.sub(r"\|[^\s]*", "", text)
    text = re.sub(r"\s+", " ", text).strip()
    return text


def parse_book(data: str, translation: str, book_code: str):
    chapter = 0
    current_verse = None
    chunks: list[str] = []
    verses = []

    def flush():
        nonlocal chunks, current_verse
        if current_verse is not None:
            value = clean_usfm(" ".join(chunks))
            if value:
                verses.append((translation, book_code, chapter, current_verse, value))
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


def main():
    mal_names = malayalam_book_names()
    if len(mal_names) != len(BOOK_NAMES):
        raise RuntimeError(f"Expected Malayalam names for all 66 books, found {len(mal_names)}")
    OUT.parent.mkdir(parents=True, exist_ok=True)
    if OUT.exists():
        OUT.unlink()
    db = sqlite3.connect(OUT)
    db.executescript("""
        PRAGMA journal_mode=DELETE;
        CREATE TABLE translations(id TEXT PRIMARY KEY, name TEXT NOT NULL, language TEXT NOT NULL, version TEXT NOT NULL);
        CREATE TABLE books(id TEXT PRIMARY KEY, sort_order INTEGER NOT NULL, name_ta TEXT NOT NULL, name_en TEXT NOT NULL, name_ml TEXT NOT NULL, testament TEXT NOT NULL);
        CREATE TABLE verses(translation_id TEXT NOT NULL, book_id TEXT NOT NULL, chapter INTEGER NOT NULL, verse INTEGER NOT NULL, text TEXT NOT NULL, PRIMARY KEY(translation_id, book_id, chapter, verse));
        CREATE INDEX idx_verses_passage ON verses(book_id, chapter, verse);
        CREATE TABLE passage_mappings(book_id TEXT NOT NULL, chapter INTEGER NOT NULL, verse INTEGER NOT NULL, tamil_verse INTEGER NOT NULL, english_verse INTEGER NOT NULL, PRIMARY KEY(book_id, chapter, verse));
    """)
    db.executemany("INSERT INTO translations VALUES(?,?,?,?)", [
        ("tamtcv", "Tamil Old Version (BSI 1957)", "Tamil", "1957 BSI/Ceylon edition digitized by TFBF"),
        ("engwebp", "World English Bible", "English", "2020 stable text edition"),
        ("mal1910", "Sathyavedapusthakam (Malayalam 1910)", "Malayalam", "1910 public-domain edition; digitized by TFBF volunteers"),
    ])
    for order, code in enumerate(BOOK_NAMES, 1):
        ta, en = BOOK_NAMES[code]
        db.execute("INSERT INTO books VALUES(?,?,?,?,?,?)", (code, order, ta, en, mal_names[code], "OT" if order <= 39 else "NT"))
    counts = {}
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
                parsed = parse_book(raw, suffix, code)
                db.executemany("INSERT OR REPLACE INTO verses VALUES(?,?,?,?,?)", parsed)
                counts[suffix] = counts.get(suffix, 0) + len(parsed)
    db.execute("""INSERT INTO passage_mappings
        SELECT book_id, chapter, verse, verse, verse FROM verses WHERE translation_id='tamtcv'
        AND EXISTS (SELECT 1 FROM verses e WHERE e.translation_id='engwebp' AND e.book_id=verses.book_id AND e.chapter=verses.chapter AND e.verse=verses.verse)""")
    db.commit()
    db.execute("VACUUM")
    db.close()
    print(f"Created {OUT} with {counts} and {len(BOOK_NAMES)} books")


if __name__ == "__main__":
    main()
