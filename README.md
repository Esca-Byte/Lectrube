# Lectrube

**Lectrube** is a distraction-free, YouTube-powered Android learning & lecture streaming app built with Kotlin, Jetpack Compose, Material 3, Media3 ExoPlayer, Room, and NewPipeExtractor.

## Highlights
- **Account-Free Video Streaming**: Watch lectures via NewPipe, Invidious, or Piped with automatic fastest-server failover and embedded playback recovery.
- **In-Video Cinema Controls**: Switch **Quality**, **Playback Speed**, **Screen Fit (Fit / Fill / Zoom)**, **Closed Captions (CC)**, and **Sleep Timer** directly on the video player—in both portrait and fullscreen landscape.
- **Tactile Gesture HUD**: `2 : 1 : 2` touch zones for instant single-tap HUD, double-tap rewind/forward, vertical brightness & volume swipes, and hold-for-`2x`.
- **Smart Study Tools**: Vertical-scrolling video chapters, chapter-notched SponsorBlock seekbar, live WebVTT captions, Skip Silence, `+8 dB` Volume Boost, offline MP4/M4A downloads, timestamped Markdown notes, and daily study planning.
- **Course Mastery & Smart Nudges**: Track enrolled YouTube playlists with completion percentages, mastery stages, next-lecture resume, and customizable daily **Continue Watching** notifications.
- **Customizable Onboarding**: 17 curated study tracks across Coding, Math & Sciences, and Exams & Skills, plus 12 lecture language filters and JSON/NewPipe workspace backup portability.

## Build Locally
1. Open the repository in **Android Studio**.
2. Sync Gradle (`JDK 17+` / Android Studio JBR).
3. Run unit tests & build:
   ```bash
   ./gradlew testDebugUnitTest assembleDebug
   ```

## Developer
Built by **[Esca-Byte](https://github.com/Esca-Byte)**
