# Study Nook Bible: Rebuild Roadmap

> The single plan to follow. It combines [APP_ANALYSIS.md](APP_ANALYSIS.md) and [UI_UX_IMPROVEMENT_PLAN.md](UI_UX_IMPROVEMENT_PLAN.md) with the decisions made since:
> **the reading plan is the main feature**, and **Catholic Tamil/Malayalam stay online until permission is granted**.
> Written 2026-12-22.

---

## 1. Approach: refactor in place, don't rewrite

The **architecture is sound**: clean modules, repository interfaces, Hilt, Room with migrations, and an offline content pipeline. The weak parts are the **UI layer** and **unfinished screens**. So we:

- **Keep** `:core:domain`, `:core:data`, `:core:ai`, the DB pipeline, and the backup format.
- **Rebuild** the design system and every screen, one feature at a time.
- Ship a working app at the end of **every phase** and never leave a branch half-broken.

Estimated total: **about 10–11 weeks** for one developer, in phases of 1–2 weeks.

---

## 1a. Architecture rules (non-negotiable)

### Module layout (feature-based)
```
:app                      Activity, NavHost, wires feature graphs together. No screens, no business logic
:core:domain              Models, repository interfaces, use cases. Pure Kotlin, no Android UI
:core:data                Repository implementations (SQLite Bible DB, Room, DataStore, alarms)
:core:ai                  ExplanationEngine implementation (LiteRT)
:core:designsystem        Theme, tokens, fonts, icons, shared stateless composables
:core:ui                  MVI base class + small shared UI helpers used by 2 or more features
:feature:home             Home dashboard
:feature:reader           Reader, book/chapter picker, verse actions, parallel view
:feature:plans            Plans list, details, Today, catch-up, custom builder
:feature:library          Saved verses, highlights, notes
:feature:search           Search + reference jump
:feature:settings         Reading prefs, reminders, backup, AI model, licences
:feature:ai               Ask the Bible
:feature:profile          Profile, history, verse research, Catholic online editions
```
Dependency rules:
- `:feature:*` → `:core:domain`, `:core:ui`, `:core:designsystem` only. **Never** `:core:data`, `:core:ai`, or another feature.
- `:core:data` / `:core:ai` → `:core:domain`.
- Cross-feature navigation: each feature exposes `NavGraphBuilder.xxxScreen(onOpenReader = …)` plus a type-safe route. `:app` connects the callbacks.
- **Shared state lives in the data layer, not in a shared ViewModel.** For example, the current edition and reading position come from `PersonalRepository` flows, which Home, Reader, and Plans all observe. This replaces today's `BibleViewModel` that is shared across screens.

### MVI contract (every screen)
```kotlin
// :core:ui
abstract class MviViewModel<S : Any, I : Any, E : Any>(initial: S) : ViewModel() {
    private val _state = MutableStateFlow(initial)
    val state: StateFlow<S> = _state.asStateFlow()
    private val _effects = Channel<E>(Channel.BUFFERED)
    val effects: Flow<E> = _effects.receiveAsFlow()

    abstract fun onIntent(intent: I)
    protected fun setState(reduce: S.() -> S) = _state.update(reduce)
    protected fun sendEffect(effect: E) { _effects.trySend(effect) }
}
```
Per screen, in one feature package:
| File | Contains |
|---|---|
| `XxxContract.kt` | `data class XxxState` (immutable, UI-ready), `sealed interface XxxIntent` (user actions), `sealed interface XxxEffect` (one-off: navigate, snackbar, share) |
| `XxxViewModel.kt` | `MviViewModel<XxxState, XxxIntent, XxxEffect>`. All state changes go through `setState`; one `when (intent)` in `onIntent` |
| `XxxRoute.kt` | Gets the VM, collects `state` and `effects`, turns effects into navigation callbacks |
| `XxxScreen.kt` | **Stateless** `XxxScreen(state, onIntent)`. No VM, no repository, previewable |

### Clean-code rules ("no unwanted code")
- Add a **use case only when it holds real logic** (e.g. `PlanEngine`, `AskBibleQuestionUseCase`) or combines repositories. A ViewModel may call a repository directly for a plain read or write; no pass-through wrappers.
- No speculative abstractions, base classes, or "for later" parameters. Build for the current phase only.
- Mapping (entity ↔ domain ↔ UI) happens at layer boundaries, nowhere else.
- When a change makes code dead, delete it in the same change (old screens, stubs, unused state fields).
- Each feature module's public API is its nav entry point only; everything else is `internal`.
- Tests sit next to the logic: domain use cases and reducers are unit-tested; screens are tested through `XxxScreen(state, onIntent)`.

---

## 2. Phase overview

| Phase | Goal | Time | Result for the user |
|---|---|---|---|
| **0** | Foundation & cleanup | 1 wk | App looks coherent; no blank screens |
| **1** | **Reading Plan v2** ⭐ | 2 wks | Plans track themselves and guide you daily |
| **2** | Reader rebuild | 2 wks | Reading feels premium; plan bar inside the reader |
| **3** | Complete the app | 1.5 wks | Search, Settings, Library (saved + notes), Backup, Reminders |
| **4** | Delight & sharing | 2 wks | Onboarding, read-aloud, verse images, AI polish, widget |
| **5** | Depth | in progress | Journeys, challenges, cross-refs, UI in Tamil/Malayalam, tablets |
| **∥** | Catholic content (parallel track) | — | Permission letters → offline Thiruviviliam / POC when approved |

---

## Phase 0: Foundation & cleanup ✅ done (2026-12-23)

- [x] `build-logic` convention plugins: `studynook.android.library`, `.compose`, `.hilt`, `.feature`; all modules moved onto them.
- [x] `:core:ui` with `MviViewModel` (State / Intent / Effect).
- [x] Design system: Light (warm paper), **Sepia**, **Dark** colour schemes, including surface-container roles; shape scale; `Spacing`; `readingLineHeight()`.
- [x] Theme preference (`AppTheme`: System/Light/Sepia/Dark) drives the whole app and the system bars from `MainActivity`; the forced light status bar was removed.
- [x] New icon set generated by `scripts/generate_icons.py` (25 icons, one grid and stroke, tintable), with a preview at `docs/icons/preview.html`. Material icons library and old SVG assets removed.
- [x] **`:feature:settings`**: first MVI feature module (theme, text size, line spacing with live Tamil preview, licences & credits), with typed navigation and ViewModel unit tests.
- [x] Every blank stub screen removed with its entry points (Search, Notes, History, Reminders, Backup, Challenges, Journeys); dead ViewModel code deleted.
- [x] `.gitignore`: crash logs and `.kotlin/`.

Decisions made while doing it (follow the "no unwanted code" rule):
- Shared components (`AppTopBar`, `EmptyState`, `ReferenceText`…) are created in `:core:designsystem` when a **second** feature needs them, not ahead of time.
- Strings and typed routes are used in new feature modules; old screens move over when they are rebuilt.
- Indic fonts: the system's Noto Sans Tamil/Malayalam is used for now. Bundling Noto Serif needs a font download (ask first).
- Known for later: the WEB/DRA importer leaves `*` footnote markers in verse text (fix in the DB script); the old Plans template generation is slow (replaced in Phase 1).

## Phase 1: Reading Plan v2 ✅ done (2026-12-23)

New module **`:feature:plans`** (MVI: Plans list, Plan details, Plan setup) on top of a pure domain layer.

- [x] `PlanEngine` (`:core:domain`, unit-tested): schedules **balanced by verse count**; `PlanStatus` = `Upcoming | OnTrack | Behind(n) | Ahead(n) | Paused | Completed`; pause/resume moves the schedule; catch-up `ShiftSchedule`, `SpreadMissed(days)`, `SkipMissed`.
- [x] `PlanRepository` with dated per-chapter progress. Room **3 → 4**: `plan_chapter_progress(planId, ref, completedAt)`; `reading_plans` gains `edition` and `pausedOn`. Old ticks and completed days are carried over (checked on the emulator by upgrading a real v3 database).
- [x] Backup format **v2** (still reads v1).
- [x] Templates: Gospels 30 (all 89 chapters), Psalms & Proverbs 60, NT 60/90, Whole Bible 180/365, **Catholic Bible in a year (73 books, Douay–Rheims)**, and **Create your own** (books, 66/73 canon, 7–365 days, start date, name).
- [x] **Auto-tick**: staying at the last verse of a chapter for 2 s marks it read in every plan that has it.
- [x] **Reader plan bar**: "Day 2 · 1 of 4 · Done · Next".
- [x] **Today card** on Home and the Plans tab: status chip, today's reading, one tap to read; "N days read this month".
- [x] Plan details: overview, catch-up banner + sheet, up next, month calendar of reading days, schedule with tick boxes per day and per chapter, menu (pause/resume, daily reminder with notification permission, start again, remove).
- [x] Shared `AppTopBar` moved to `:core:designsystem` (used by Settings and Plans).

Left for later:
- Chronological plan: needs a chronological chapter order (data we don't have yet).
- Completion Lottie: there's no suitable animation asset; a "You finished this plan" card is shown instead.
- The reminder is the app's single daily reminder (opens Plans), not one per plan.
- The old reader still hosts the plan bar; Phase 2 moves it into the new reader.

## Phase 2: Reader rebuild ✅ done (2026-12-23)

New module **`:feature:reader`** (MVI: `ReaderViewModel` + stateless screen and sheets). Reading position, edition and parallel choices live in the data layer (`PersonalRepository`), so Home, Saved, Profile and Ask read them without a shared ViewModel. The old reader, table of contents and the reader half of `BibleViewModel` are deleted.

- [x] **Flowing text**: superscript verse numbers, no card per verse; highlights are a soft tint behind the verse. (The bundled text has no paragraph marks, so each verse starts a line.)
- [x] Top bar `John 3 ▾ · English +1 · Aa`, hiding on scroll. **Picker sheet**: book (opens at the current testament) → chapter (opens it) → optional verse.
- [x] **Editions sheet**: read in Tamil / Malayalam / English / Douay–Rheims (and Thiruviviliam once imported); **read alongside** up to two editions of the same numbering, under each verse or side by side. Malayalam is finally readable in parallel.
- [x] **Verse actions**: tap verses to select one or several, then highlight (4 colours, remove), bookmark, copy, share, compare (every edition of that verse), explain (opens Ask the Bible).
- [x] **Aa sheet**: text size, line spacing, theme (System/Light/Sepia/Dark), with a live preview.
- [x] **Swipe between chapters** (a pager over every chapter of the edition, across books); "Next: John 4 →" at the end of each chapter.
- [x] Resumes at the saved verse; links (saved verses, daily verse, plans, Home) open at their verse.
- [x] Plan bar and auto-tick moved in; the plan-step logic is now `PlanEngine.stepFor` (unit-tested).
- [x] The WEB text's stray `*` footnote marks are removed when read.
- Taps: John 3:16 = 4 (title, John, 3, 16); highlight a verse = 2; share = 2.

Left for later:
- Notes on a verse: Phase 3 (Library) builds notes, then the action sheet gets "Note".
- Reading fonts: needs the font licence/download OK.
- Online Catholic editions (Thiruviviliam/POC web) are still reached from Profile, not the editions sheet.
- "Explain" opens Ask the Bible on the chapter, without the verse filled in yet.
- **Bundled WEB text has lost punctuation** (e.g. "seek first God Kingdom", missing "?" and "'s"): a content re-import, separate from the reader.

---

## Phase 3: Complete the app — ✅ done (2026-12-23)

- [x] **Search** (`:feature:search`): the reference match comes first ("Go to John 3:16"), then results grouped by book with the words highlighted, Whole Bible/OT/NT and edition filters, and recent searches. The reference parser (`core/domain/reference/ReferenceParser`) reads EN/TA/ML names, codes, common abbreviations, name starts, "1 Cor", "I Cor", "First Corinthians" and Malayalam ൧ digits. It replaces the old 20-alias table, and Ask the Bible and Compare use it too.
- [x] **Library tab** (`:feature:library`, replaces Saved): Highlights · Bookmarks · Notes with counts, a colour filter, and swipe-to-delete with Undo (restores the exact item).
- [x] **Notes** editor linked to verses: opened from the reader's new "Note" action (it reopens that verse's note if one exists). It saves on leaving, removes a note that's been emptied, and links back to the passage. Verses with a note show a pencil mark.
- [x] **History** screen: chapters by day, opened from the Library.
- [x] Bottom nav: `Home · Bible · Plans · Library · Me`. Search is on Home and in the reader's top bar.
- [x] **Settings**: Reading · **Bibles & languages** (the edition the Bible opens in; it keeps your place) · **Reminders** (daily time, days of the week, notification permission on Android 13+) · **Backup & restore** (a JSON file through the system file picker; restore asks "add to this phone" or "replace everything") · **AI model** (status, remove, and set up in Ask the Bible) · About & licences.
- [ ] Performance: search uses LIKE over one edition (fast enough on a 2020 phone). Android's built-in SQLite has FTS4, not FTS5, so an FTS4 table would be the step if it's ever needed.

Checked on a real phone (Realme RMX2151, Android 12): reference jump, word search, Note → Library, highlight/bookmark, swipe-delete + Undo, History, the Settings sections, setting a reminder (alarm scheduled, then cancelled), and Back up (file written with the note in it). Restore is covered by unit tests; picking the file on the phone was not done, to avoid browsing personal files. 45 unit tests pass.

Left for later: the reminder still has a second entry point in plan details (both edit the same setting); restoring brings back only theme, size and spacing among the reading preferences (not the parallel editions).

Fixed on the way: in SwipeToDismissBox, `onDismiss` runs again on every recomposition while a row is swiped away, and the default swipe state is saved under the item key. Rows now use an unsaved state and delete only once.

---

## Phase 4: Delight & sharing — ✅ done (2026-12-23)

- [x] **Onboarding** (`:feature:onboarding`): which Bible → look and text size (applied at once, with John 3:16 as a sample) → daily reminder (asks for notifications on Android 13+) → "Choose a reading plan" or "Start reading". People who already have a reading place never see it.
- [x] **Read aloud**: ▶ in the reader, using the phone's offline voices. It starts at the selected verse (or where you are), highlights and follows the verse being read, goes on to the next chapter, has 1× / 1.25× / 1.5× / 0.75× speed, and offers "Get voice" when the phone has no voice for the language.
- [x] **Verse image**: Share opens a sheet with a square card in four styles (Dawn, Meadow, Night, Paper), with "Share image" (PNG through the share menu) or "Share text". It uses the phone's own fonts; no fonts were downloaded.
- [x] **AI screen** (`:feature:assistant`, replacing the old `AiStudyScreen` and its Lottie dependency):
  - The chat lives in the ViewModel, so it survives rotation and trips to the reader. It is not saved to Room; a chat starts fresh each time.
  - "Reading Scripture…" then "Writing…" while the answer streams, with a Stop button that keeps what was written.
  - Verse chips open the reader. Without the model, the matching verses are shown in full so the screen is still useful.
  - Answers come in labelled parts, "Text says" and "Interpretation". `AskScripture` (domain) gives the model only the found verses and removes citations of any other verse.
  - A question is searched in the Bible of the language it is written in (Tamil, Malayalam or English script), and answered in that language.
  - Explain in the reader now opens it about the selected verses (plus two on each side); the focus chip clears it.
  - Full-screen model setup with download progress and Cancel, import, replace and remove. Settings opens it directly.
  - The engine keeps the model loaded between questions, streams the reply and frees the model when the chat is closed.
- [x] **Home-screen widget** (`:feature:widget`, built-in app widgets, no new library): the verse of the day in the edition you read, plus today's plan reading. Tapping the verse opens it in the reader; tapping the plan opens Plans. It refreshes hourly and whenever you leave the app.

Shared pieces moved into the domain: `DailyVerse` (also used by the old daily screen), `readingLabel`, `LaunchExtras`; the time picker moved to the design system.
Checked: read aloud, verse images and Ask the Bible (without a model) on the Realme phone; onboarding and the widget on the emulator (a fresh install, so the phone's data was not cleared). 62 unit tests pass.
Not yet checked: answers from the model itself, which needs the 2–3 GB download on a phone. Keyword search is weak for questions such as "worry" (the WEB says "anxious"); synonyms or embeddings belong in Phase 5.

---

## Phase 5: Depth (in progress; first part done 2026-12-23)
- [x] **Better search.** `QueryTerms` (domain) matches a word's other forms ("worried" finds "worry", "worries"). Ask the Bible also looks for related words ("worry" finds "anxious"); word search stays literal, like a concordance. English words typed while reading Tamil or Malayalam are searched in the English Bible, until an edition is picked by hand. Whole words are highlighted.
- [x] **WEB footnotes.** The importer keeps the 1,223 World English Bible translator notes (new `footnotes` table; the verse text is unchanged). The reader shows a small letter where each note belongs; tapping it opens the note.
- [x] **Tamil and Malayalam UI.** Every screen's text is in resources (the old home module's typed-in text was moved out), with `values-ta` and `values-ml` for all modules. Settings → App language: Same as the phone, English, தமிழ், മലയാളം. Android 13+ uses the system per-app language (also in phone settings, via `locales_config.xml`); older Android saves the choice and applies it per activity (`AndroidAppLanguage.wrap`). Bible names stay as proper names.
- [x] **Tablets and foldables.** At 600 dp and wider the tabs move to a side rail, and every scrolling screen keeps a readable width (`Modifier.readableWidth()`, 680 dp; the reader allows one per edition side by side). Search, Library, Onboarding and Ask the Bible centre their headers, tabs, buttons and input bar in that column too. Checked on a Pixel Tablet emulator (1280×800 dp landscape, 800 dp portrait) on 2026-12-25: Home, Reader, Library, Search, Settings, Onboarding, Ask the Bible.
- [ ] Journeys & challenges UI: needs editorial review of the content first.
- [x] **Cross-references** (2026-12-24): 158,703 links from OpenBible.info (CC BY; at least 3 votes, up to 10 per verse), in a `cross_references` table. Select a verse → Related lists the linked passages in the edition you read; tapping one opens it. Credited in Licences and CONTENT-LICENSE.md. The selection bar now scrolls if its seven actions do not fit.
- [ ] Catholic lectionary: needs a data source with permission.
- [ ] Plan sharing via QR: needs a QR library (a new download), so ask first.

Checked: word forms, Ask the Bible ("worry" now starts with Matthew 6:34), Tamil and Malayalam on the Realme phone (put back to "Same as the phone" afterwards); footnotes and the tablet layout on the emulator. 68 unit tests pass.
Not yet checked: the translations by a native reader. They were written for this app and should be reviewed, Malayalam especially.

---

## ∥ Parallel track: Catholic Tamil & Malayalam

| Step | Owner | Status |
|---|---|---|
| Draft permission letters (EN + TA) to the **Tamil Nadu Bishops' Council Bible Commission** (Thiruviviliam) and the **KCBC Bible Commission** (POC Malayalam) | Claude drafts, you send | To do |
| On approval: receive a USFM/text file → `python scripts/build_bible_database.py --thiruviviliam-usfm <zip>` | — | Importer ready |
| Add a POC Malayalam importer (same pattern) | Claude | After approval |
| Enable "Whole Catholic Bible" plans in Tamil | Claude | After approval |
| Update `CONTENT-LICENSE.md` with the granted terms | Claude | After approval |

Until then: online in-app reader with native chrome (Phase 2), and offline English Catholic (Douay–Rheims, WEB-C).

---

## 3. Quality gates (every phase)
- Unit tests for domain logic; Room migration tests; Compose UI tests for new screens.
- Screenshot tests: Light/Sepia/Dark × EN/TA/ML.
- Accessibility: 48 dp targets, TalkBack labels, contrast ≥ 4.5:1, works at 200 % font scale.
- One commit per checklist item where practical; the app builds and runs at the end of every phase.

## 4. Recommended start
**Phase 0 (about 1 week) → Phase 1 Reading Plan v2.** Phase 0 is short but makes Phase 1's new screens consistent from the first day. If you want the reading plan sooner, Phase 1's **domain work** (`PlanEngine`, tracking, migration) can start alongside Phase 0's design-system work, since they touch different modules.
