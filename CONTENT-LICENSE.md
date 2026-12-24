# Scripture content notices

These notices apply to bundled Scripture text and its generated local database. They do not change the license of the app source code or design assets.

## Tamil: Tamil Old Version (BSI/Ceylon 1957 printing)

The bundled Tamil verses come from the 1957 digital copy of the Tamil Bible Old Version published by the Bible Society of India and Ceylon. The TFBF source repository describes this text as public domain in India and credits its volunteers for digitization. The source USFM archive is retained unchanged at `data-sources/tamilov_bsi_1957_source.zip`.

Source: https://github.com/tfbf/Bible-Tamil-Sathiyavedam-1957
Digitization and scanned-book reference: https://archive.org/details/Tamil-Bible-BSI-OV-1957
Edition metadata: https://arc.dbs.org/data/scripture/TAMTOV/

This app converts the USFM verse text into SQLite for offline reading. It omits headings, footnotes, cross references, and presentation formatting. TFBF states the public-domain status for India; this notice does not assert public-domain status in other jurisdictions.

## Malayalam: Sathyavedapusthakam (1910)

The bundled Malayalam text is the 1910 Sathyavedapusthakam edition. The retained TFBF USFM source headers identify it as public domain and credit TFBF volunteers for digitization. The Digital Bible Society and CrossWire module metadata also list the 1910 edition as public domain. Public-domain status is not asserted outside jurisdictions where it applies.

Source USFM snapshot: `data-sources/mal1910_tfbf_usfm.zip` from https://github.com/tfbf/Bible-Malayalam-Sathyavedapusthakam-1910
Edition metadata: https://arc.dbs.org/data/scripture/MALTBK/ and https://ftp.crosswire.org/sword/modules/ModInfo.jsp?modName=Mal1910

The app converts verse text to SQLite for offline reading and omits headings, footnotes, and presentation markup. The source project notes three merged-verse locations (Deuteronomy 13:19, Deuteronomy 28:69, and Song of Solomon 7:14); those locations require special attention in verse-level alignment.

## English: World English Bible (WEB)

The World English Bible text is public domain. “World English Bible” is a trademark of eBible.org; if the text is changed, do not call the changed text the World English Bible.

Source and official downloads: https://ebible.org/engwebp/ and https://ebible.org/find/show.php?id=engwebp

Source edition: 2020 stable text. The source USFM is retained in `data-sources/engwebp_usfm.zip`.

## English: World English Bible (Catholic Edition)

eBible.org dedicates the World English Bible text to the public domain. “World English Bible” is its trademark and applies to the unchanged wording. The app imports the verse text from the official USFX release, excluding footnotes, cross references, and layout markup.

The Catholic edition contains 73 books, including the Greek editions of Esther and Daniel. The app preserves their source references separately from the Hebrew-based editions used by the other bundled translations.

Official source and rights notice are available at https://ebible.org/eng-web-c/copyright.htm. The official archive is retained at `data-sources/eng-web-c_usfx.zip` with SHA-256 `595c5fe0d9aa27ce59b424828f96d7fcb25a752cdbd76228b6b9936af9308a00`.

## English: Douay–Rheims American Edition (1899)

The complete 73-book English Catholic edition was translated from the Latin Vulgate by the English College, Douai. eBible.org distributes this text as public domain. BibleApp preserves the source chapter and verse numbers and omits presentation markup.

Source and public-domain notice are available at https://ebible.org/engDRA/copyright.htm. The official archive is retained at `data-sources/engDRA_usfx.zip` with SHA-256 `4381661519aa3cd2c89cd6b4b792d65dfdfe109caf87c0e4c72f68bd0ec72b96`.

## Cross-references: OpenBible.info

Related-verse links come from OpenBible.info's cross-reference data, licensed under a Creative Commons Attribution License (https://www.openbible.info/labs/cross-references/). The app keeps links with at least 3 votes, up to 10 per verse; it contains references only, no Bible text from that site. The download is retained at `data-sources/openbible_cross_references.zip` with SHA-256 `eb555c29fd4e27c1c6bde5c8271a20147e834ba9dcdba93101ae8b36aca49192`.

## Online Catholic editions

Tamil Thiruviviliam and Malayalam POC Bible are available through the online readers linked from Profile. Their Scripture text is not bundled in the database. The offline Tamil Old Version and Malayalam Sathyavedapusthakam editions have the 66-book canon.

## Optional offline model

Gemma 4 E2B is downloaded by the user directly from https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm under Apache 2.0. The app does not bundle model weights or send Bible questions to a hosted inference service. The one-time model download requires internet access.

## Import sources

- `data-sources/tamilov_bsi_1957_source.zip` — TFBF's complete 1957 Tamil Old Version repository, including original USFM files and repository notices.
- `data-sources/engwebp_usfm.zip` — official eBible.org download.
- `data-sources/mal1910_tfbf_usfm.zip` — TFBF USFM source for Sathyavedapusthakam 1910.
- `data-sources/openbible_cross_references.zip` — OpenBible.info cross-references (CC BY).
- `scripts/build_bible_database.py` — local parser and SQLite database generator.

Tamil share cards and credits identify the BSI 1957 edition and TFBF source.
