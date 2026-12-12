# Product

<!-- impeccable:product-schema 1 -->

## Platform

android

## Users

General self-learners studying across coding, math and sciences, exams and skills, and finance (spanning the 17 curated onboarding study tracks) who rely on YouTube lectures and playlists to learn systematically without algorithmic distraction.

## Product Purpose

Lectrube turns YouTube into a focused, distraction-free lecture streaming, note-taking, and course-tracking workspace on Android. Success means a learner can discover and stream long-form educational videos without Shorts or account lock-in, capture timestamped notes and transcripts while watching, track multi-lecture course completion, and plan daily study sessions in one coherent app where each feature has one clear home.

## Positioning

Account-free, local-first Android lecture client built around uninterrupted learning: Shorts are stripped at discovery, streams fail over automatically across NewPipe, Piped, Invidious, and embedded fallback, and playback integrates directly with timestamped Markdown notes, searchable transcripts, SponsorBlock, offline MP4/M4A muxed downloads, and course mastery tracking.

## Operating Context

- **Device & window modes:** Android phones and large screens (`NavigationRail` at `>= 600.dp`), portrait workspace, landscape fullscreen cinema player, system Picture-in-Picture (PiP), and audio-only background playback.
- **Study environments:** Live streaming over Wi-Fi/mobile data, offline playback from saved MP4/M4A lectures, deep links (`ACTION_VIEW` / `ACTION_SEND` for YouTube videos, channels, and playlists), and daily "Continue Watching" reminder nudges.
- **Data ownership:** All history, queued lectures, courses, timestamped notes, timetable blocks, checklist tasks, and preferences stay local on device (Room + DataStore) with JSON / NewPipe workspace export and import.

## Capabilities and Constraints

- **Core capabilities to preserve:**
  - **Account-free streaming & discovery:** NewPipe / Piped / Invidious extraction with automatic failover, embedded playback recovery, optional YouTube/Google session dialog, and Shorts filtering across feed, search, and channel pages.
  - **Cinema & audio player:** `2 : 1 : 2` touch gestures, quality/speed/fit/captions/sleep timer controls, SponsorBlock auto-skip, Skip Silence, `+8 dB` Volume Boost, PiP, and audio-only background service.
  - **Active study workspace:** Timestamped study notes with Markdown share export, searchable WebVTT transcripts, interactive chapters, ReturnYouTubeDislike counts, and toggleable viewer comments/Q&A.
  - **Course & offline library:** Watch-later queue, watch history with exact resume timestamps, smart course playlist import and mastery tracking, and native MediaMuxer offline MP4/M4A downloads.
  - **Planning & progress:** Day-scoped study timetable with reminder notifications, daily checklist tasks, study streak/focus KPIs, topic mastery breakdown, contribution heatmap, and weekly analytics.
- **Single-home navigation rule (confirmed):**
  - **Home (`Feed`):** Discovery (`All`, `Trending`, topic chips) and single `Continue Watching` resume entry—without duplicating `Queue` or `Playlists` tabs.
  - **Channels:** Followed educators and their channel pages/uploads.
  - **Plan (`Plan & Notes`):** Unified planning hub owning `Schedule` (timetable), `Daily Checklist`, and `Study Notes` (vault).
  - **Library (`Library & Progress`):** Unified archive and analytics hub owning `Queue`, `Playlists / Courses`, `Offline Downloads`, `Watch History`, and `Progress` analytics (without repeating `Enrolled Courses` lists or checklists inside analytics).
- **Technical constraints:**
  - Native Kotlin + Jetpack Compose + Material 3 (`minSdk = 24`, `targetSdk = 36`, `Java 17`).
  - Existing Room database, DataStore preferences, and JSON/NewPipe backup schema compatibility must be preserved.
  - Existing `signingConfigs` in `app/build.gradle.kts` must remain intact.
  - *Open decision:* Exact boundary between inline player controls (`FluxVideoGestureAndHudOverlay` / Now-Playing Deck) and `PlaybackSettingsSheet` to be finalized during `/impeccable distill`.

## Brand Commitments

- **Name:** Lectrube (package namespace `com.example`, applicationId `com.aistudio.focusdeck.k7m2px`, built by Esca-Byte).
- **Voice & domain scope:** Focused, calm, general-study terminology across every screen—avoiding coding-only phrasing (e.g., "Daily Coding Checklist", "coding educators") except inside coding-specific tracks.
- **Theme support:** Crisp Light, Dark, and Pure OLED Black modes (`ThemeMode.SYSTEM`, `LIGHT`, `DARK`, `OLED`).

## Evidence on Hand

- Product overview: [README.md](README.md)
- Build & SDK config: [app/build.gradle.kts](app/build.gradle.kts)
- Navigation & app shell: [app/src/main/java/com/example/MainActivity.kt](app/src/main/java/com/example/MainActivity.kt)
- UI screens & components: `app/src/main/java/com/example/ui/screens/` and `app/src/main/java/com/example/ui/components/`
- Local persistence & backup: `app/src/main/java/com/example/data/local/` and `app/src/main/java/com/example/domain/WorkspaceBackupManager.kt`

## Product Principles

1. **Zero algorithmic distraction:** Never surface Shorts, manipulative recommendations, or engagement clutter that pulls learners away from chosen study tracks.
2. **One clear home per feature:** Discovery, channels, planning, library/progress, and playback each own distinct responsibilities without duplicating lists, sheets, or controls across multiple tabs.
3. **General-study inclusivity:** Every study track—coding, math, science, exams, or finance—receives first-class terminology, tags, and defaults.
4. **Resilient, account-free access:** Playback, notes, courses, and backups work locally and reliably even across varying network conditions or offline commutes.

## Accessibility & Inclusion

- Minimum `48.dp` touch targets across interactive icons, cards, and player controls.
- Descriptive `contentDescription` labels on icon-only controls and meaningful contrast across Light, Dark, and Pure OLED themes.
- Support for 12 lecture language filters, multi-language audio/subtitle tracks, and readable landscape/tablet layouts.
