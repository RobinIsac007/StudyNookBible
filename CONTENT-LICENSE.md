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

## Optional offline model

Gemma 4 E2B is downloaded by the user directly from https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm under Apache 2.0. The app does not bundle model weights or send Bible questions to a hosted inference service. The one-time model download requires internet access.

## Import sources

- `data-sources/tamilov_bsi_1957_source.zip` — TFBF's complete 1957 Tamil Old Version repository, including original USFM files and repository notices.
- `data-sources/engwebp_usfm.zip` — official eBible.org download.
- `data-sources/mal1910_tfbf_usfm.zip` — TFBF USFM source for Sathyavedapusthakam 1910.
- `scripts/build_bible_database.py` — local parser and SQLite database generator.

Tamil share cards and credits identify the BSI 1957 edition and TFBF source.
