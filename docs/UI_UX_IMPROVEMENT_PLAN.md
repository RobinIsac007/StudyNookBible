# Study Nook Bible: Features Review & UI/UX Improvement Plan

> Companion to [APP_ANALYSIS.md](APP_ANALYSIS.md). Based on the code as of 2026-12-22.
> It has three parts: **(A)** what is unique and worth protecting, **(B)** what is missing, and **(C)** why the UI feels below the mark, with a phased plan to fix it.

---

## A. Unique & best features (protect and promote these)

These are the app's competitive edge. Most Bible apps (YouVersion, Logos, Tamil Bible apps on Play Store) do **not** combine them.

| # | Feature | Why it is special | How to make it shine |
|---|---|---|---|
| 1 | **Trilingual South Indian reading** (Tamil OV 1957 + Malayalam 1910 + English WEB, aligned by verse) | Very few apps do Tamil plus Malayalam plus English in one parallel reader. This fits Kerala and Tamil Nadu families, CSI/Marthoma/Pentecostal and Catholic congregations, and the diaspora | Make **parallel reading** the hero. A real 2- or 3-column compare view, with the language picker always one tap away |
| 2 | **Fully offline, no account, no tracking** | Works in villages, churches with no signal, and on flights. A strong privacy story | Say it on screen: "Works offline · Nothing leaves your phone" on onboarding and Settings |
| 3 | **On-device AI grounded in Scripture** (Gemma via LiteRT, with retrieval plus a filter that removes citations the model makes up) | A real differentiator. Answers stay private, each one is backed by verses, and invented references are removed. Competitors use cloud chatbots | Show the **evidence verses as tappable chips** under each answer, and label "What the text says" versus "Interpretation" visually |
| 4 | **Verse research across editions** (Protestant + Catholic: WEB-C, Douay–Rheims, Thiruviviliam) | Serves both Catholic and Protestant readers in one app. Useful for study groups and preachers | Promote it from the Profile screen into the Reader's verse actions ("Compare editions") |
| 5 | **Honest, flexible reading plans** (pause, catch-up, per-chapter ticks, reset) | No guilt and no streak pressure. That suits real life | Add a gentle calendar and an "on track / behind by N days" state |
| 6 | **Safe, validated backup/restore** | Users can move phones without an account | Surface it in Settings, plus a "last backup" reminder |
| 7 | **Calm "study nook" tone** (copy like "Make a little room for the Word today") | A pleasant voice | Carry the same voice into empty states, errors, and notifications |

---

## B. Missing features

### B1. Routes that exist but open blank pages (must fix first)
The navigation reaches these, but the Composable body is empty, so the user lands on a **blank screen**. This is the single biggest cause of "not up to the mark".

| Screen | Location | Reached from |
|---|---|---|
| Search | `BibleAppRoot.kt:306` | Home search bar, Reader 🔍 |
| Settings | `BibleAppRoot.kt:307` | Home ⚙ |
| Notes | `PhaseScreens.kt:422` (collects state, renders nothing) | Home "My notes", Reader verse "Notes", Saved |
| History | `BibleAppRoot.kt:308` | Profile |
| Reminders | `BibleAppRoot.kt:309` | (Settings, which is itself blank) |
| Backup | `BibleAppRoot.kt:310` | (Settings) |
| Challenges | `BibleAppRoot.kt:311` | Profile |
| Journeys | `BibleAppRoot.kt:312` | Profile |
| Credits / licences | `BibleAppRoot.kt:313` | (Settings). **Legally required** for the bundled translations |

### B2. Logic exists but the UI does not use it
| Feature | Backend status | UI gap |
|---|---|---|
| Text size and line spacing | Saved in DataStore | No control anywhere |
| Theme (light/dark/system) | Saved in state | Only a light colour scheme exists |
| Highlights (colours) | `setHighlight` in repo | No colour picker in the reader |
| Malayalam in compare mode | Loaded in `malayalamVerses` | Never rendered |
| Side-by-side mode | Enum exists | Renders the same as Stacked |
| Copy / share verse, verse image card | Mentioned in README | Not in the reader |
| AI "Explain this verse" (`ExplainPassageUseCase`) | Implemented | "Discuss" opens a generic chat, not the selected verse |
| Reminder snooze, days mask | Implemented | No screen |

### B3. New features worth adding (ranked by value for this audience)
| Priority | Feature | Why |
|---|---|---|
| ★★★ | **Onboarding** (pick languages, default Bible, text size, optional reminder) | Today, first launch drops the user on Home with Tamil preselected |
| ★★★ | **Fast reference jump** ("jn 3 16", "யோ 3:16", full abbreviation table) | Core Bible-app behaviour; current aliases cover about 12 books |
| ★★★ | **Audio Bible / Text-to-Speech** (Android TTS supports Tamil, Malayalam, English offline) | Elderly readers and commuters. Big value, low cost |
| ★★★ | **Verse image creator** (background templates, Tamil fonts, share to WhatsApp) | This is how verses spread in Tamil and Malayalam communities |
| ★★ | **Home-screen widget**: daily verse | Daily return trigger |
| ★★ | **Sepia / night reading themes** and a **reading-focus mode** (hide chrome on scroll) | Long-form reading comfort |
| ★★ | **Cross-references and footnotes** (the source archives contain them; the importer strips them) | Study depth |
| ★★ | **Notes with rich linking** (tags, link to multiple verses, search) | Notes are planned but have no UI yet |
| ★★ | **Strong's / word study** (English WEB has Strong's-tagged editions) | For preachers and students |
| ★ | **Church/group mode**: share a plan via link or QR, offline | Community without accounts |
| ★ | **Lectionary** (Catholic daily readings, CSI lectionary) | Strong fit for the Catholic editions already bundled |
| ★ | **Localised UI chrome** (Tamil/Malayalam menus) | Content is trilingual; menus are English-only |

---

## C. UI/UX: why it feels below the mark

### C1. Diagnosis (what a user actually experiences)

**1. Broken trust: blank screens.** Nine entry points lead to empty pages. One blank screen makes the whole app feel unfinished.

**2. The reader, the most important screen, is built like a list of cards.**
- Every verse is its own `Card` with 20 dp corners and padding. Scripture reads as **chopped tiles, not flowing text**. Good Bible readers show continuous prose with small inline verse numbers.
- Tapping a verse shows "Save" inside the card **and** a bottom action row with "Bookmark". Two controls do the same thing.
- There is no copy, share, highlight, or compare in the action row. "Discuss" ignores which verse was selected.
- The mode-chip row (7 chips scrolling sideways) sits permanently on top. It mixes **language** (Tamil/English) with **layout** (Compare/Stacked) and **edition** (Douay–Rheims).
- The Previous/Next buttons appear only at the very bottom; there is no swipe between chapters.
- The top bar and chips never hide, so reading space on small phones is small.

**3. Inconsistent visual system.**
- Font sizes are hard-coded everywhere (`10.sp`, `12.sp`, `27.sp`…) instead of the type scale. Hierarchy feels random.
- Corner radii range over 14, 15, 16, 18, 19, 20, 22, 23, 24, 25, 26, 28 dp. There is no shape scale.
- Background colours differ per screen (Plans uses `surfaceVariant`, Daily uses the default, others use `background`).
- Unicode characters (`⌕ › ↗ ⋯ ♡ ↑ + −`) are used as icons next to custom cartoon icons, so the iconography is mixed. The Home search has both a search icon and a "⌕" button.
- `Icon(tint=…)` is ignored, so icons cannot follow the theme or show selection.
- The status bar colour is hard-coded to RGB(240,241,240).

**4. Typography is not tuned for Tamil and Malayalam.** Sora (a Latin geometric font) is used for headings, while Indic scripts fall back to the system font. Tamil/Malayalam body text needs a larger line height (about 1.7×) and a proper Indic font (Noto Sans/Serif Tamil, Noto Sans Malayalam, or Mukta Malar / Manjari).

**5. Information architecture.**
- Five bottom tabs, yet Search, Notes, and Settings are buried. Profile is overloaded (Bible selection + research + history + journeys + challenges + profile form).
- Choosing a Bible happens in three places (Home language chips, Reader chips, Profile dialog) with different labels.
- Routes like Daily, Notes, and AI have no consistent top bar or back button (Daily has none).

**6. Raw data is shown to users.** "JHN 3:16" instead of "John 3:16 / யோவான் 3:16"; "SHA-256 a3f9…" in the AI status line; "started 2026-12-01" as an ISO date.

**7. Weak feedback and states.**
- The AI shows no "thinking…" indicator while generating (it can take 10 seconds or more), and chat history is kept in `remember`, so it is **lost on rotation or navigation**.
- Save, bookmark, and delete give no snackbar or undo ("Remove" in Saved deletes instantly).
- The plan "message" (`Plan started`, `Note saved`) is set in state but never shown.
- Loading is a bare spinner; there are no skeletons.

**8. Accessibility.** There is no font scaling beyond the stored preference, some touch targets are small (the 10 sp "SEE ALL →" text link), some icons have empty content descriptions, and contrast has not been checked for `onSurfaceVariant` on `surfaceVariant`.

### C2. Design direction: "Study Nook 2.0"

**Principles**
1. **Text first.** Scripture is the interface; chrome gets out of the way.
2. **One tap to anything core**: read, search, compare, save.
3. **Bilingual by nature.** Every reference is shown in the reader's language, and the UI chrome is localised.
4. **Calm and warm.** Parchment and forest green, soft motion, no gamified pressure.
5. **Honest AI.** Evidence first, with the generated text clearly labelled.

**Design tokens (put them all in `:core:designsystem`)**
| Token group | Proposal |
|---|---|
| Colour themes | **Light** (current greens on `#F6F4EF` warm paper), **Sepia** (`#F4ECD8` bg, `#5B4636` text), **Dark** (`#121412` bg, `#E6E8E4` text, primary `#8FCB9B`), with optional Material You dynamic colour |
| Type scale | Use `MaterialTheme.typography` only. Headings: Sora (Latin) or Noto Sans Tamil/Malayalam SemiBold by locale. **Reading font:** Noto Serif (EN), Noto Serif Tamil, Noto Serif Malayalam, user-selectable |
| Reading metrics | Size 16–34 sp; line height 1.6× (EN), 1.75× (TA/ML); max line width about 640 dp on tablets |
| Shapes | `small 8dp · medium 16dp · large 24dp · full` only |
| Spacing | 4-pt grid: 4, 8, 12, 16, 24, 32 |
| Elevation | 0 / 1 / 3 only; express state with tonal colour |
| Icons | One consistent set (keep the cartoon set **or** Material Symbols Rounded, not both). Remove the Unicode glyph icons and fix tinting |
| Motion | 200–300 ms standard easing; shared-element transition for verse → detail; haptic tick on bookmark |

**Shared components to build**
`AppTopBar` (title + back + actions, collapses on scroll) · `SectionHeader` · `VerseText` (inline numbers, highlight spans) · `ReferenceText` (localised book name) · `EmptyState` · `ErrorState` · `SkeletonList` · `ActionSheet` (verse actions) · `LanguageSwitcher` · `ProgressRing` · `AppSnackbar` with undo.

### C3. Screen-by-screen redesign

**Reader (top priority)**
- **Flowing text**: one `Text` per paragraph built with `AnnotatedString`, small superscript verse numbers, and highlight backgrounds as spans. No card per verse.
- **Top bar**: `[≡ Book ▾ Chapter ▾]  [Aa]  [🔍]`. The book/chapter pill opens a bottom-sheet picker (book grid, then chapter grid) instead of a separate screen.
- **One language switcher**: a segmented control `தமிழ் | മലയാളം | EN` plus a **"Parallel" toggle** that opens a sheet to pick 2–3 editions and a layout (columns or interleaved). Catholic editions sit in the same edition sheet.
- **Tap a verse → bottom ActionSheet**: Highlight (5 colour dots) · Bookmark · Copy · Share · Image · Note · Compare editions · Explain (AI, using the verse). Long-press to select several verses.
- **Aa sheet**: font size slider, line spacing, reading font, theme (Light/Sepia/Dark).
- **Swipe left/right** to change chapter, plus a floating ‹ › pair that hides on scroll. Chrome hides on scroll down and returns on scroll up.
- A thin progress bar for position in the chapter. Resume shows "Continue at verse 12" as a snackbar.

**Home**
- Merge the two search controls into one search field that also accepts references.
- "Continue reading" hero shows the **localised** book name and a one-line preview of the verse.
- Daily verse card shows the user's languages only, with Share/Image actions inline.
- Plan card shows "Day 12 of 60 · on track", and tapping it opens **today's reading** directly.
- Remove the language chips from Home (they belong in the reader and in Settings).

**Search**
- Single field; shows a reference match first ("Go to John 3:16"), then text results grouped by book with the query highlighted, filter chips (OT/NT/edition), and recent searches.

**Plans**
- Use the same background as other screens; put "Active plan" on a full-width card with a ring and today's list. Show templates in a horizontal carousel with a duration badge.
- Plan detail: week-strip calendar, ticked chapters, "Mark today done" primary button, and catch-up as an explicit "You're 3 days behind: Shift schedule / Read double" choice.

**Saved & Notes**
- Merge into a **Library** tab: segments `Highlights · Bookmarks · Notes`, colour filter for highlights, swipe-to-delete with undo, search.
- Note editor: linked reference chip, title, body, tags; open it from a verse with the reference pre-filled.

**Ask the Bible (AI)**
- Move chat history into the ViewModel (or Room) so it survives navigation.
- A typing/"Reading Scripture…" indicator with a stop button.
- Answer layout: **Evidence** (verse chips, tappable to open the reader) → **What the text says** → **Possible interpretation** (labelled), plus a copy button.
- First-time setup: a full-screen explainer ("Private, on-device, about 2 GB, Wi-Fi recommended") instead of an AlertDialog with stacked buttons. Hide SHA details under "Model details".
- Opening from a verse pre-fills "Explain {verse}".

**Profile → split**
- **Settings** (new screen, reached from Home ⚙ and Profile): Reading (font, size, spacing, theme), Bibles & languages, Reminders, Backup & restore, AI model, About & licences.
- **Profile**: name, goals, history, journeys, challenges.

**Bottom navigation (proposed)**: `Home · Bible · Plans · Library · Me`. Search is reachable from Home and the Reader top bar.

---

## D. Phased roadmap

Effort estimates assume one developer. Each phase ends with a usable, shippable app.

### Phase 0: Foundation (about 1 week)
- [ ] Design tokens: colour schemes (Light/Sepia/Dark), type scale, shapes, spacing in `:core:designsystem`; `BibleTheme(theme=…)` driven by preferences; status bar follows the theme.
- [ ] Bundle Noto Serif/Sans Tamil and Malayalam; a locale-aware reading font.
- [ ] Fix the `Icon` tint wrapper; pick one icon set; remove the Unicode glyph icons.
- [ ] Shared components: `AppTopBar`, `EmptyState`, `ErrorState`, `ReferenceText`, `AppSnackbar`.
- [ ] Book-name localisation helper (replace raw `JHN` everywhere).
- [ ] Move strings to `strings.xml` (EN first; TA/ML later).

### Phase 1: No more blank screens (about 1.5 weeks)
- [ ] **Search** screen (VM logic already exists) plus a full abbreviation table for reference jump.
- [ ] **Settings** screen with Reading, Bibles, Reminders, Backup, AI model, About/Credits.
- [ ] **Notes** list + editor.
- [ ] **History**, **Reminders**, **Backup** (file picker), **Credits/licences**.
- [ ] Show the existing `PhaseState.message` as snackbars; undo on remove.
- [ ] Temporarily hide Challenges and Journeys from Profile until Phase 4 (better than blank pages).

### Phase 2: Reader rebuild (about 2 weeks) ← the biggest UX gain
- [ ] Flowing-text reader with inline verse numbers and highlight spans.
- [ ] Book/chapter bottom-sheet picker.
- [ ] Language segmented control + Parallel sheet (real 2/3-column and interleaved layouts, including Malayalam).
- [ ] Verse ActionSheet: highlight colours, bookmark, copy, share, compare, note, explain.
- [ ] Aa reading-settings sheet; swipe between chapters; chrome hides on scroll.

### Phase 3: Delight & differentiators (about 2 weeks)
- [ ] Onboarding (languages → default Bible → text size → reminder).
- [ ] Verse image creator (templates, Indic fonts, share).
- [ ] Text-to-speech read-aloud with verse follow-along highlighting.
- [ ] AI screen redesign: persistent chat, thinking state, evidence chips, verse-aware explain, setup screen.
- [ ] Daily-verse home-screen widget.
- [ ] Plans redesign (today view, calendar strip, catch-up choices).

### Phase 4: Depth (ongoing)
- [ ] Journeys and Challenges UI (after the editorial review noted in the README).
- [ ] Cross-references and footnotes in the DB build script.
- [ ] Tamil and Malayalam UI translation.
- [ ] Tablet / foldable two-pane layout.
- [ ] Lectionary; group plan sharing via QR.

### Quality gates (every phase)
- Compose UI tests for the new screens; screenshot tests (Paparazzi/Roborazzi) for Light/Sepia/Dark × EN/TA/ML.
- Accessibility: 48 dp touch targets, TalkBack labels, contrast ≥ 4.5:1, works at 200 % font scale.
- Performance: reader opens in under 300 ms, chapter swipe without dropped frames (Macrobenchmark).

---

## E. How we will know it worked

| Metric (measured locally / via beta testers) | Target |
|---|---|
| Blank or dead-end screens | 0 |
| Taps to open John 3:16 from launch | ≤ 3 |
| Taps to highlight and share a verse | ≤ 3 |
| Beta-tester "reading comfort" rating (1–5) | ≥ 4.3 |
| Day-7 return (beta) | ↑ after the widget and reminders ship |
| Crash-free sessions | ≥ 99.5 % |

---

## F. Suggested order of work (TL;DR)

1. **Design tokens + dark/sepia + Indic fonts + icon fix** → the app instantly looks coherent.
2. **Fill the blank screens** (Search, Settings, Notes first) → the app feels complete.
3. **Rebuild the Reader** as flowing text with a verse action sheet and a real parallel view → the app feels premium.
4. **Onboarding, verse images, TTS, AI polish, widget** → the app feels special and people share it.
