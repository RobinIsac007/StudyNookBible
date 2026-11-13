# Study Nook Bible (Phases 1–3 implementation)

An offline-first Android Bible reader built with Kotlin, Jetpack Compose, MVI-style ViewModels/StateFlow, Hilt, Room, and DataStore.

## Open the project

Open this folder in Android Studio and sync Gradle. The application ID is `com.studynookbible`, minimum Android version is API 26, target SDK is API 36, and compile SDK is API 37.

## Phase 1 features

- Offline full-canon Tamil Old Version (BSI 1957), Malayalam Sathyavedapusthakam (1910), and English WEB reading, with book/chapter navigation.
- Tamil, Malayalam, English, side-by-side, and stacked comparison modes. The app labels a verse without an available counterpart.
- Local word/phrase search and direct reference navigation, in either language.
- Reading position persistence with verse and list scroll offset.
- Persistent bookmarks and highlights, with a Saved screen.
- Adjustable text size, line spacing, and light/dark/system appearance.
- Accessible verse controls, copy/share text, and a previewable offline verse-card PNG.
- Translation details and required credit/license information in Settings.
- Home daily-verse and reading-plan cards link to the working Phase 2 screens.

## Local Bible data

The app reads `app/src/main/assets/bible_content.db` while offline. To regenerate it, run:

```powershell
python scripts/build_bible_database.py
```

The Tamil Old Version and Malayalam Sathyavedapusthakam source snapshots, plus the official English WEB archive, are kept in `data-sources/` for reproducibility. The importer retains verse wording while moving USFM verse text to SQLite; source headings, footnotes, and cross references are not shown in Phase 1. Bilingual comparison uses matching book/chapter/verse anchors and explicitly reports missing verse counterparts. Edition mappings should be reviewed against each source before public release.

## Architecture

- `:app` owns the Activity, root navigation, and dependency graph.
- `:feature` owns Compose routes, screens, and ViewModel state.
- `:core:domain` owns business models and repository contracts.
- `:core:data` owns the read-only bundled Bible database, Room personal database, and DataStore settings.
- `:core:designsystem` owns the app theme.

Personal data is stored separately from replaceable Bible content. The app does not require an account or network connection for Phase 1 reading.

See `CONTENT-LICENSE.md` for the bundled translation notices and sharing terms.

## Phase 2 and 3 features

- Plans: selected Gospel chapters over 30 days; New Testament chapters over 60 or 90 days; or the full bundled canon over 180 or 365 days. Each plan shows its coverage and generated assignments before enrolment. Progress is explicit; pause, resume, shift remaining dates, and confirmed reset are available.
- Daily verse: a local-date-selected offline catalogue with Tamil and English text, context links, bookmark, and share actions.
- Reminders: local-time/day selection, Android notification permission handling, reboot/timezone rescheduling, and approximate delivery.
- Notes and history: passage-linked editable notes with independent search, and recent chapter-opening history.
- Backup: versioned JSON export/import via Android file pickers. Restore validates the complete payload and applies Room records transactionally. Backup files are unencrypted and exclude Bible assets/model files. Room records restore transactionally; Android DataStore preferences are restored separately.
- Profile and challenges: optional avatar/inspiration selections, private self-reported goals, passage-based comprehension prompts, repeatable answers, and idempotent cosmetic rewards.
- Verse-to-Life journeys: optional local action/reflection entries with deletion controls. These starter prompts are editorial drafts and need human review before release.
- Offline AI: local full-Bible keyword retrieval with cited evidence, Ask Anything and verse explanation, one-time direct Gemma 4 E2B download or user-selected `.litertlm` import, runtime initialization check, SHA-256 display, local generation, and model deletion. The model is not bundled; after download, questions and prompts stay on-device with no answer server. Quality and device performance still need measurement on target phones.

The separate `:core:ai` module owns the replaceable model runtime; `:core:domain` owns the explanation contract; `:core:data` owns the personal data schema and migration. Migration from the Phase 1 database preserves existing bookmarks and reading position.

