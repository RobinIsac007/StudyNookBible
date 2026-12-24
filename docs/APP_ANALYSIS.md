# Study Nook Bible: App Analysis

> Features, UI style, architecture, and design patterns, with a review of gaps and risks.
> Based on the working tree as of 2026-12-22 (branch `master`, one commit plus uncommitted work).

---

## 1. At a glance

| Item | Value |
|---|---|
| App name / ID | Study Nook Bible / `com.studynookbible` |
| Platform | Android, minSdk 26, targetSdk 36, compileSdk 37 |
| Language | Kotlin 2.3 (JVM 17) |
| UI | Jetpack Compose + Material 3 (single Activity) |
| DI | Hilt 2.60 |
| Persistence | Read-only bundled SQLite (Bible text), Room (user data), DataStore (preferences), SharedPreferences (small flags) |
| Async | Kotlin Coroutines + Flow / StateFlow |
| Navigation | Navigation-Compose (string routes) |
| On-device AI | Google LiteRT-LM (Gemma 4 E2B, downloaded or imported) |
| Animation | Lottie (AI assistant orb) |
| Data pipeline | `scripts/build_bible_database.py` (USFM/USFX → SQLite) |
| Size | About 3,400 lines of Kotlin in 6 Gradle modules |
| Tests | None yet |

**Core idea:** an **offline-first, multilingual (Tamil / Malayalam / English) Bible reader**. Personal study data stays on the device, and an optional on-device LLM grounds its answers in retrieved verses.

---

## 2. Features

### 2.1 Reading (Phase 1)
| Feature | Where | Notes |
|---|---|---|
| Offline Bible editions | `LocalBibleRepository` | Tamil OV (BSI 1957) `tamtcv`, English WEB `engwebp`, Malayalam 1910 `mal1910`, Douay–Rheims 73 books `engDRA`, WEB Catholic `eng-web-c` (research only), optional Thiruviviliam `tam-thiruviviliam` |
| Reading modes | `ReadingMode` enum | Tamil, Malayalam, English, SideBySide ("Compare"), Stacked, Thiruviviliam, DouayRheims. Edition modes appear only when that edition is in the DB |
| Book/chapter navigation | `TableOfContentsScreen` | OT/NT filter chips, trilingual book search, expandable chapter grid (5 per row), auto-scroll to the current book |
| Previous/next chapter | `BibleViewModel.next/previousChapter` | Moves across book boundaries |
| Reading-position memory | `ReaderScreen` + Room `reading_position` | Saves the verse and scroll offset, debounced 500 ms |
| Verse actions | `ReaderScreen` | Tap to select, then Bookmark / Notes / Discuss (AI) |
| Bookmarks & highlights | `RoomPersonalRepository` | Toggle semantics, deterministic IDs `trans:book:ch:v:kind` |
| Saved screen | `SavedScreen` | Lists bookmarks and highlights with verse text |
| Verse research | `VerseResearchScreen` | Compares one reference across all bundled editions; sealed `ResearchResult` (Loading/Missing/Failed/Found) |
| Catholic online editions | `CatholicBibleScreen` | Sandboxed WebView for Thiruviviliam (catholicgallery.org) and POC Bible (pocbible.com), limited to an HTTPS host allow-list |
| Reference parsing | `parseReference` | `John 3:16`, `யோவான் 3:16`, Malayalam names, USFM IDs, small alias map |

### 2.2 Study & habits (Phases 2–3)
| Feature | Where | Notes |
|---|---|---|
| Reading plans | `PhaseViewModel.makeTemplates` | Gospels 30d, NT 60/90d, whole Bible 180/365d. Chapters are spread evenly across days |
| Plan progress | `PlanDetailsScreen` | Per-chapter and per-session completion, pause/resume, catch-up (shift start date), reset with confirmation |
| Daily verse | `DailyVerseScreen` | 12-verse rotating list chosen by `epochDay % n`, trilingual, share intent, rechecked every 15 min for a date change |
| Notes | `NotesScreen` | Linked to a passage, with title/body/tags |
| Reading history | Room `reading_history` | Recorded on every chapter open (up to 500 shown) |
| Reminders | `ReminderScheduler` + `ReadingReminderReceiver` | AlarmManager `setAndAllowWhileIdle`, weekday bitmask, snooze, rescheduled after boot, timezone change, or time change |
| Backup / restore | `RoomPhaseRepository.export/validateAndRestore` | Versioned JSON (`bibleapp-user-data` v1), strict validation (size limits, edition allow-list, verse existence), transactional Room restore |
| Profile | `ProfileScreen` | Name and private goal, local only |
| Journeys & challenges | Domain/data layer | Reflection entries, quiz rewards (UI is stubbed, see §7) |

### 2.3 Offline AI ("Ask the Bible")
| Feature | Where | Notes |
|---|---|---|
| Model management | `LiteRtExplanationEngine` | Downloads Gemma 4 E2B from Hugging Face or imports a `.litertlm` file; checks size and free space; streams SHA-256; does a trial `Engine.initialize()` before activating; atomic swap with rollback |
| Ask anything (RAG) | `AskBibleQuestionUseCase` | Keyword retrieval (stop-words in English and Tamil, hit/score ranking, top 8) → prompt → **citation guard** replaces any `[ref]` not among the retrieved references |
| Explain passage | `ExplainPassageUseCase` | ±2 verses of context; **reference validator** removes references the model invents that do not exist in any edition |
| Explain chapter | `AiStudyViewModel.explainChapter` | Uses the whole chapter as context |
| Graceful degradation | All use cases | With no model installed, shows the retrieved verses instead of a generated answer |

---

## 3. Architecture

### 3.1 Module graph

```
                 ┌──────────┐
                 │   :app   │  MainActivity, BibleApplication (@HiltAndroidApp), Manifest
                 └────┬─────┘
      ┌───────────┬───┴───────┬──────────────┬──────────────┐
      ▼           ▼           ▼              ▼              ▼
 ┌─────────┐ ┌──────────┐ ┌─────────┐ ┌──────────────┐ ┌──────────┐
 │:feature │ │:core:data│ │:core:ai │ │:core:design- │ │:core:    │
 │ UI + VM │ │Room/SQL/ │ │LiteRT-LM│ │   system     │ │ domain   │
 │         │ │DataStore │ │ engine  │ │ BibleTheme   │ │          │
 └──┬───┬──┘ └────┬─────┘ └────┬────┘ └──────────────┘ └──────────┘
    │   └─────────┼────────────┼──────────► designsystem     ▲
    └─────────────┴────────────┴─────────────────────────────┘
                     all depend on :core:domain
```

- **`:core:domain`** is pure Kotlin models, repository **interfaces**, and use cases. It has no Android framework dependencies apart from `javax.inject`.
- **`:core:data`** implements `BibleRepository`, `PersonalRepository`, `PhaseRepository`, and `ReminderController`.
- **`:core:ai`** implements `ExplanationEngine`. The model runtime can be swapped without touching the UI.
- **`:feature`** contains all Composables and ViewModels. It depends **only on domain and designsystem**, never on data or ai. This keeps the dependency rule clean.
- **`:app`** is the composition root. It wires every module together for Hilt.

This is **Clean Architecture with feature/core modularisation**, close to the "Now in Android" reference layout.

### 3.2 Layers & data flow

```
Compose Screen ──(events: vm.setMode(), vm.toggleBookmark())──► ViewModel
      ▲                                                            │
      │ collectAsStateWithLifecycle()                              │ suspend / Flow
      │                                                            ▼
 StateFlow<UiState> ◄──── _state.update { copy(...) } ◄──── Repository (interface, domain)
                                                                   │
                                     ┌─────────────────────────────┼──────────────────────┐
                                     ▼                             ▼                      ▼
                         bible_content.db (read-only)     user_data.db (Room v3)   DataStore / SharedPrefs
```

### 3.3 Storage strategy
| Store | Content | Lifecycle |
|---|---|---|
| `assets/bible_content.db` → copied to `filesDir` | Scripture text: `translations`, `books`, `verses`, `edition_books`, `passage_mappings` | Replaced when `bible_content.sha256` changes (staged copy, then rename) |
| `user_data.db` (Room, version 3, schemas exported) | Bookmarks, position, notes, plans, history, reminder, profile, journeys, challenges | Migrations 1→2→3 preserve user data |
| DataStore `reading_settings` | Theme, font size, line spacing | |
| SharedPreferences | Reminder snooze minutes, model SHA/size | |
| `filesDir/offline-study.litertlm` | AI model (1–4 GB) | User downloads, imports, or deletes it |

**Key decision:** replaceable content (Bible DB, model) is kept separate from irreplaceable user data, so content updates never touch personal records.

### 3.4 ViewModels
| ViewModel | Scope | Responsibility |
|---|---|---|
| `BibleViewModel` | Activity (shared by root) | Reader state, mode, chapter loading, search (debounced 250 ms), bookmarks, prefs, active tab |
| `PhaseViewModel` | Per nav destination | Plans, notes, history, journeys, reminder, profile, daily verse, backup |
| `AiStudyViewModel` | AI screen | Model lifecycle, ask/explain |
| `TableOfContentsViewModel` | TOC screen | Chapter counts |
| `SavedVerseTextViewModel` | Saved screen | Resolves verse text for saved items |
| `VerseResearchViewModel` | Research screen | Cross-edition comparison; keeps the query in `SavedStateHandle` |

---

## 4. Design patterns used

| Pattern | Where | Comment |
|---|---|---|
| **Repository** | `BibleRepository`, `PersonalRepository`, `PhaseRepository` | Interfaces live in domain, implementations in data |
| **Dependency Inversion + DI** | `RepositoryBindings` (`@Binds`), `PersonalDataModule`, `AiBindings` (`@Provides`) | All singletons belong to `SingletonComponent` |
| **Use case / Interactor** | `ExplainPassageUseCase`, `AskBibleQuestionUseCase`, `ParsePassageReference` | `operator fun invoke` style |
| **MVVM with unidirectional data flow (MVI-flavoured)** | Every ViewModel exposes one immutable `data class` UI state via `StateFlow`, updated with `_state.update { it.copy() }` | Events are plain method calls, not a sealed `Intent` class, so it is "MVI-lite" |
| **Strategy / Adapter** | `ExplanationEngine` interface → `LiteRtExplanationEngine` | The LLM backend can be swapped |
| **Mapper (Entity ↔ Model)** | `PhaseData.kt` private extension funcs `model()` / `entity()` | Keeps Room types out of domain |
| **Singleton row** | `reading_position`, `reminder_settings`, `user_profile` use a fixed PK `1` | |
| **Sealed result type** | `ResearchResult` | Exhaustive UI states |
| **Lazy initialisation** | `LocalBibleRepository.db`, `bookRows` (`lazy(SYNCHRONIZED)`) | DB copy and open happen on first use |
| **Atomic file swap / staged install** | Bible DB copy, model install (temp → verify → rename, with rollback) | Corruption-safe |
| **Facade** | `Icons.Default.*` object over `BibleIcon` enum | Mirrors the Material Icons API so call sites did not change when the custom icons replaced Material ones |
| **Guard / Validator** | Backup restore `require(...)` chain; AI citation filtering | Defensive input handling |
| **Fire-and-forget write scope** | `RoomPersonalRepository.writes` (`SupervisorJob + IO`) | Lets bookmark toggles be non-suspend |
| **goAsync BroadcastReceiver** | `ReadingReminderReceiver` | Background DB read after boot |
| **RAG (Retrieval-Augmented Generation)** | `relevantPassages` + prompt + citation filtering | Grounds the LLM in Scripture |

---

## 5. UI style & design system

### 5.1 Theme (`core/designsystem/BibleTheme.kt`)
| Token | Colour | Use |
|---|---|---|
| `primary` Forest | `#01411C` | Primary actions, selected chips, hero card |
| `primaryContainer` | `#DCE7DF` | Selected verse, glyph backgrounds |
| `secondary` Ink | `#111311` | Search button, dark accents |
| `background` LightGrey | `#F0F1F0` | Screen background, status and nav bars |
| `surface` CardGrey | `#F8F9F8` | Cards |
| `surfaceVariant` | `#E2E5E2` | Chapter chips, progress track |
| `onSurfaceVariant` | `#59615B` | Secondary text |
| `outlineVariant` | `#CDD2CE` | Unselected chip borders |
| Launcher background | `#F5EFE6` | Warm parchment |

- **Typography:** **Sora** variable font (OFL, bundled) for display, headline, and `titleLarge`. Body text uses the system default, which matters for Tamil and Malayalam glyph coverage.
- **Mood:** calm, "study nook", monochrome green on grey. Copy is reflective ("Make a little room for the Word today.", "A moment of stillness").

### 5.2 Visual language
- **Very rounded shapes:** cards use 20–28 dp corners, chips are `CircleShape`, buttons 14–19 dp.
- **Soft elevation:** 0–4 dp; the selected state changes colour more than shadow.
- **Hero card:** the Forest green "Continue reading" card with a hand-drawn open-book Canvas illustration.
- **Custom vector glyphs:** drawn with `Canvas` paths (book, notes, ask, heart) instead of icons on the home screen.
- **"Cartoon" icon set:** 22 custom drawables (`ic_cartoon_*`) replace Material Icons through the `Icons` facade.
- **Small caps labels:** 10 sp uppercase with letter spacing ("PICK UP WHERE YOU LEFT OFF", "SEE ALL →").
- **Unicode glyph affordances:** `⌕ › ↗ ⋯ + −` used as lightweight icons.
- **Lottie orb** on the AI screen.
- **Edge-to-edge** with light system bars set to match the background.
- **Bottom navigation** with 5 tabs: Home · Bible · Plans · Saved · Profile.

### 5.3 Screens & navigation map
```
home ─┬─ search*      reader ─┬─ toc            plans ── planDetails/{id}
      ├─ settings* ──┬─ credits*  ├─ search*        saved ── notes
      │              └─ reminders*/backup*/history* ├─ notes      profile ─┬─ verseResearch ── catholicBible/{tamil|malayalam}
      ├─ daily        ├─ ai                          ├─ history*
      ├─ plans        └─ plans                       ├─ journeys*
      ├─ toc / notes / ai / saved                    └─ challenges*
                                     (* = route registered but the screen is an empty stub)
```

---

## 6. Strengths

1. **Clean module boundaries.** The feature module cannot reach data or ai, and domain is framework-free.
2. **Offline-first and privacy-first.** No account, no analytics, the backup is user-controlled, and AI inference runs on the device.
3. **Responsible AI design.** Retrieval grounding, citation and reference validators, "separate text from interpretation" prompting, and a useful fallback when no model is installed.
4. **Robust file handling.** Staged copies, SHA-based versioning, verified model activation with rollback, free-space checks, and cancellation via `ensureActive()`.
5. **Defensive restore.** Size and count limits, edition allow-list, verse-existence checks, a transactional write, and value clamping.
6. **Room schema export plus explicit migrations**, so user data survives upgrades.
7. **Reproducible content pipeline.** The Python script builds the DB from source archives kept in `data-sources/`.
8. **Sandboxed WebView.** File and content access are off, and only HTTPS on the allow-listed host is permitted.

---

## 7. Gaps, bugs & risks

### 7.1 Functional gaps (README promises more than the UI delivers)
| Issue | Location |
|---|---|
| `SearchScreen`, `SettingsScreen`, `HistoryScreen`, `ReminderScreen`, `BackupScreen`, `ChallengesScreen`, `JourneysScreen`, `CreditsScreen` are **empty stubs** ("Dummy composable stubs"). Their routes navigate to blank pages | `BibleAppRoot.kt:305-313` |
| Search logic exists in the VM (`setQuery`, debounce, `searchNow`), but there is no UI to use it | `BibleViewModel.kt` |
| Font size, line spacing, and theme preferences are stored, but with no Settings UI they cannot be changed | — |
| **Dark mode is not implemented.** `BibleTheme` only has a `lightColorScheme`, and the root forces light status bars, so `theme` in state is ignored | `BibleTheme.kt`, `BibleAppRoot.kt:88-98` |
| Malayalam verses are loaded for Compare/Stacked modes but never rendered; only English is shown under Tamil. SideBySide and Stacked also look identical | `ReaderScreen.kt:1039-1041` (`VerseContent`) |
| Highlights can be stored, but the reader has no highlight colour picker, and the README's verse-card PNG and copy are not reachable from the reader | `ReaderScreen.kt` |

### 7.2 Correctness / quality
| Issue | Detail |
|---|---|
| `Icon(tint=…)` is ignored | The wrapper always passes `Color.Unspecified` (`BibleIcons.kt`), so every `tint =` argument at call sites does nothing |
| Reference alias map is tiny | Only about 12 books have short aliases (`gen`, `matt`, …). "1 Cor 13", "Ps 23", or "Phil 4:6" fail unless the full name matches |
| `chapterCount` fallback | Returns `1` when nothing matches for the standard editions, but `0` for edition IDs. This is inconsistent |
| Search uses `LIKE '%q%'` | Full table scan with no FTS index, limited to 200 results. Fine for now but slow for multi-term queries; `relevantPassages` runs up to 8 scans |
| AI engine is re-created per question | `Engine(...).initialize()` runs on every `explain()`, which is slow (seconds) on phones. Caching the engine would help |
| `ReminderReceiver` builds a second Room instance | It bypasses Hilt, and the migration list is duplicated in three places. A shared factory would remove the duplication |
| `PhaseViewModel` is created per destination | Several `hiltViewModel()` instances each collect the same Flows. The daily-verse polling loop (`while(true) delay(15min)`) runs in every instance |
| `BibleUiState` is broad | One state object holds reader, search, prefs, and tab state. It is fine at this size but will grow |
| `HomeScreen` hard-codes `"John"` | Used as the fallback title when no position exists |
| Hard-coded English strings | No `strings.xml`, so the UI chrome cannot be localised to Tamil or Malayalam even though the content is trilingual |
| Fire-and-forget writes | `toggleBookmark` errors are swallowed silently by the `SupervisorJob` scope |

### 7.3 Security / privacy
| Issue | Detail |
|---|---|
| Backup is unencrypted JSON | Documented, but notes and goals are personal |
| Model download has no pinned hash | It verifies size and runtime init, but not a known SHA-256 for the recommended URL |
| Receiver is `exported="true"` with custom actions | Any app can send `READING_REMINDER` or `SNOOZE`. Consider `exported=false` for the custom actions (system broadcasts still arrive with a separate filter) |
| `allowBackup="false"` | Good, user data stays out of cloud backup |

### 7.4 Engineering hygiene
- **No unit, Room-migration, or Compose tests.** `validateAndRestore`, `parseReference`, plan `spread()`, and the citation guards are all easy, high-value targets.
- Uncommitted crash dumps (`hs_err_pid*.log`, `replay_pid*.log`) and `.kotlin/` sit in the root and should go in `.gitignore`.
- Large binaries are tracked in git: `bible_content.db` (about 50 MB), and under `artifacts/` a debug APK (about 76 MB) and an old SQLite snapshot (about 23 MB). Consider Git LFS, or keep the build outputs out of git.
- There is no `buildSrc` or convention plugin, so `compileSdk`, JVM 17, and similar settings are repeated in 6 build files.
- Dense one-line code style (multiple statements per line in `PhaseData.kt` and the ViewModels) hurts readability and diffs.

---

## 8. Recommended next steps (priority order)

1. **Implement the stub screens**: Search first (the VM is ready), then Settings (text size, spacing, theme, credits), Backup, Reminders, History.
2. **Add a dark colour scheme** and drive `BibleTheme(darkTheme = …)` from `state.theme`.
3. **Fix the Compare/Stacked rendering** (show Malayalam, give SideBySide a real two-column layout) and **honour `tint`** in the `Icon` wrapper.
4. **Add tests**: domain use cases (citation guard), `parseReference`, plan generation, backup validation, Room migrations 1→3.
5. **Performance**: an FTS5 virtual table in the build script for search and retrieval; cache the LiteRT `Engine`.
6. **Expand book aliases** (all 73 books, common abbreviations, in all three languages), ideally generated into the DB by the Python script.
7. **Extract strings** to resources and localise the UI chrome to Tamil and Malayalam.
8. **Gradle convention plugin** for shared Android config; tidy `.gitignore`.

---

## 9. File map (quick reference)

| Path | Purpose |
|---|---|
| `app/.../MainActivity.kt` | Edge-to-edge, `setContent { BibleAppRoot() }` |
| `feature/.../BibleAppRoot.kt` | NavHost, bottom bar, Home screen, stubs |
| `feature/.../BibleViewModel.kt` | Reader state machine |
| `feature/.../ReaderScreen.kt` | Verse list, mode chips, verse actions |
| `feature/.../TableOfContentsScreen.kt` | Book/chapter picker + its VM |
| `feature/.../PhaseScreens.kt` / `PhaseViewModel.kt` | Plans, daily verse, notes |
| `feature/.../SavedProfileScreens.kt` | Saved list, profile, Bible selector dialog |
| `feature/.../AiStudyScreen.kt` | AI chat UI, model management + VM |
| `feature/.../VerseResearchScreen.kt` | Cross-edition comparison |
| `feature/.../CatholicBibleScreen.kt` | Allow-listed WebView |
| `feature/.../BibleIcons.kt` | Custom icon facade |
| `core/domain/.../Models.kt`, `PhaseModels.kt`, `Explanation.kt` | Models, repository contracts, AI use cases |
| `core/data/.../LocalBibleRepository.kt` | SQLite Bible access, search, retrieval, reference parsing |
| `core/data/.../PersonalData.kt`, `PhaseData.kt` | Room DB, DAOs, migrations, backup |
| `core/data/.../ReminderScheduler.kt` | Alarms, notification, receiver |
| `core/ai/.../LiteRtExplanationEngine.kt` | Model download/import/verify/infer |
| `core/designsystem/.../BibleTheme.kt` | Colours, Sora typography |
| `scripts/build_bible_database.py` | Content build pipeline |
