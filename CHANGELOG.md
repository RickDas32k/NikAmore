# Changelog

All notable changes to the **PineApple Music** project will be documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/spec/v2.0.0.html).

---

## [2.0.0] - 2026-12-04

### Added
- **Merged App + YouTube Account Replay**: Restored and upgraded `AccountReplay`, `YtMusicRepository.accountReplay`, and `InnertubeParser.parseHistoryFeed` so when signed in with a Google/YouTube account, Replay and Recap merge local in-app listening (`ListeningStats`) with YouTube Music history and Recap playlists cleanly (while using local app data only when signed out).
- **Listening Age Recap Slide (`YearSlide.LISTENING_AGE`)**: Added an animated `"Based on your taste in music, your listening age is"` Recap slide computing an era and genre taste Listening Age with orbital ring graphics and static card shareability.
- **`"Your sound this year"` Genre Engine**: Enabled zero-key genre and release-era resolution in `ArtistFacts` (iTunes metadata lookup + local script and keyword inference across Electronic, Jazz, Desi, Punjabi, Hip-Hop, Pop, Rock, Indie, Lo-Fi, Classical, etc.) so the `"Your sound this year"` slide populates reliably offline and without requiring a Last.fm API key.
- **120Hz Refresh Rate Support**: Enabled high refresh rate performance mode by default (`AppSettings.highPerformanceMode`), selected the matching-resolution 120Hz `Display.Mode` (`preferredDisplayModeId`) alongside `preferredRefreshRate` and Android 15 `requestedFrameRate`, and re-applied display rate preferences across view attach, resume, and focus changes.

### Changed
- **Rolled Back to v1.0.8 Base with Static v1.0.7 Replay Sharing**: Kept Listen Together removed and onboarding simplified from v1.0.8, removed experimental MP4 video exports from `ReplayYearShareSheet`, and restored v1.0.7's crisp static PNG Replay 2026 card sharing (`YearCardStill`).
- **Replay Share Caption**: Retained `"Get Yours Now : https://linkly.link/3Hwqi"` (`REPLAY_SHARE_CAPTION`) on Replay 2026 and monthly Replay shares.
- **Immediate Update Fullscreen Recap Banner**: Updated `ReplayYear.isAutoRecapDate` and version-tracked `AppSettings.recapLandingSeenVersion` so the fullscreen `"Your 2026 Recap is here."` banner shows immediately after updating to **2.0.0** (unlocking the Home `REPLAY'26` badge right away instead of waiting for December 20).
- **Version Bump**: Incremented `nikampVersionCode` to `42` (`nikampVersionName` `"2.0.0"`).

---

## [1.0.8] - 2026-12-03

### Added
- **Replay 2026 Coming Soon Banner**: Added a full-screen animated banner (`RecapComingSoonScreen`) shown on first open before December 20, encouraging users to keep listening for a better recap and tracked once per install via `AppSettings.recapComingSoonSeenYear`.

### Changed
- **Replay 2026 MP4 Video Sharing**: Replaced static PNG card exports in `ReplayYearShareSheet` with animated 9:16 MP4 video previews and exports via Media3 `Transformer` (`ReplayYearVideo`) with best-part audio.
- **Home Screen Replay 2026 Gate**: Kept the Home screen `REPLAY'26` badge hidden until December 20, revealing it only after the December 20 full-screen `RecapLandingScreen` banner has been shown.
- **Onboarding Simplification**: Streamlined `OnboardingScreen` directly to Google account connection.
- **Version Bump**: Incremented `nikampVersionCode` to `37` and `nikampVersionName` to `1.0.8`.

### Removed
- **Listen Together**: Completely removed the Listen Together feature, backend server code, invite deep links, party queue sync, settings entries, TV handling, onboarding name step, and associated tests/strings across all modules.

## [1.0.7] - 2026-12-02

### Fixed
- **Library & Replay Story Crash**: Replaced `painterResource(R.drawable.ic_logo)` (an Android `<bitmap>` XML wrapper unsupported by Compose's vector XML loader) with `painterResource(R.drawable.nikamp_mark)` across `LibraryReplayEntry`, `ReplayStories`, `ReplayYearStories`, and `RecapLandingScreen`.

### Changed
- **Version Bump**: Incremented `nikampVersionCode` to `36` and `nikampVersionName` to `1.0.7`.

---

## [1.0.6] - 2026-12-02

### Added
- **Animated Video Lyrics Sharing**: Upgraded the Share Lyrics sheet with `Video` vs `Image` export mode (MP4 rendering powered by Media3 Transformer & Effects), live animated card preview with syllable sweep/word lift/glow, `Gradient`, `Apple Music Canvas`, `Spotify Canvas`, and `Canvas` background choices, `Story (9:16)` vs `Card` format switcher, Instagram share icon, and a `"Show PineApple Music logo"` toggle displaying the PineApple Music mark and wordmark.
- **2026 Year Recap & Animated Stories**: Added the full-screen interactive `ReplayYearStories` experience with kinetic typography, slammed year numerals, `CoverWall`, `OrbitRings`, particle `Burst`, haptic beats, best-part audio previews, and exportable Year Recap share sheets branded for PineApple Music.
- **December 20th Auto-Triggered Recap Landing Screen**: Added `RecapLandingScreen` announcing `"Your 2026 Recap is here."` with kinetic motion, teaser stats chips, `"Dive in"` action into Replay stories, and automatic once-per-year Home screen trigger starting December 20.
- **Home Header Recap Badge**: Added the animated `REPLAY'26 ▶` pill (`ReplayYearButton`) beside the Home greeting header when December Replay data is available.

### Changed
- **Redesigned Library Replay Experience**: Rebuilt `LibraryReplayEntry` and `ReplayScreen` with a dedicated Replay header, live Year Recap spotlight card with mesh-gradient artwork backdrop, Lifetime-first stats wallet cards, and PineApple Purple (`#A855F7`) rank accents.
- **Version Bump**: Incremented `nikampVersionCode` to `35` and `nikampVersionName` to `1.0.6`.

---

## [1.0.5] - 2026-11-27

### Changed
- **Categorized Settings UI**: Reorganized the Settings screen into categorized sections with dedicated category pages (`Downloads`, `Playback`, `Appearance`, `Storage`, `Language`) while preserving PineApple Music's existing settings options and keeping cross-category search on the main Settings page.
- **Full-Page Choice Pickers**: Replaced modal bottom-sheet pickers for `On Wi-Fi`, `On mobile data`, `Download quality`, and `Automix performance` with dedicated `SettingsChoicePage` screens.
- **iOS-Style Controls & Glyphs**: Added `IosSwitch`, `PillSegmentedControl` (`SquirclePillShape`), `SfIcons` (SF Symbols), and Google Account avatar display on the Account & integrations row.
- **Version Bump**: Incremented `nikampVersionCode` to `34` and `nikampVersionName` to `1.0.5`.

---

## [1.0.4] - 2026-11-21

### Fixed
- **In-App Package Installer Disappearing Bug**: Replaced deprecated `ACTION_INSTALL_PACKAGE` intent and conflicting flags (`EXTRA_RETURN_RESULT` and `EXTRA_NOT_UNKNOWN_SOURCE`) with standard `Intent.ACTION_VIEW` and clean FileProvider URI read grants. This prevents Android PackageInstaller from silently closing without installing.
- **Update Dialog Dismissal**: Automatically dismisses the in-app update prompt sheet once the user taps "Install Now" to prevent prompt re-triggering while the package installer executes.

### Changed
- **Version Bump**: Incremented `nikampVersionCode` to `33` and `nikampVersionName` to `1.0.4`.

---

## [1.0.3] - 2026-11-21

### Added
- **One-Tap Google Sign-In**: Integrated native Android Google Account picker dialog (`GoogleSignInClient` / `DEFAULT_SIGN_IN`), allowing users to instantly select an existing Google account from their device without manual password entry.
- **YouTube Music Library & Profile Sync**: Automatic fetching of user profile photo, display name, channel switcher, and complete library synchronization (saved songs, albums, and playlists).
- **Spotify-Inspired Home Screen**:
  - Contextual time-based greeting header (*"Good morning"*, *"Good afternoon"*, *"Good evening"*).
  - Quick-access recents/favorites grid with direct one-tap playback.
  - Real-time animated playing waveform indicators on active tracks.
  - Curated recommendation shelves with horizontal scrolling and hero cards.
  - Interactive category filter chips (*All*, *Music*, *Podcasts*).

### Changed
- **PineApple Music Brand Color Accent**: Replaced all green accent colors (`#1DB954`) with vibrant **PineApple Purple** (`#A855F7`), matching the official PineApple Music logo across filter chips, floating play badges, waveforms, and header links.
- **Streamlined Account & Integrations**: Cleaned up the settings interface by removing Spotify, Discord Rich Presence, ListenBrainz, and Last.fm integrations. The screen now exclusively focuses on Google Account authentication, channel management, and sign-out.
- **Simplified Storage Sources**: Hidden WebDAV and SMB options under Settings > Sources to reduce complexity.
- **Version Bump**: Incremented `nikampVersionCode` to `32` and `nikampVersionName` to `1.0.3` across all application modules.

---

## [1.0.2] - 2026-11-20

### Added
- Initial implementation of the Spotify-style home feed and hero carousel.
- YouTube Music Google Account authentication infrastructure.

### Changed
- Refactored media session and audio pipeline for lower latency playback.

---

## [1.0.1] - 2026-11-16

### Added
- PineApple Music branding and application icon.
- Offline downloads management and playback improvements.

### Fixed
- Fixed audio equalizer state persistence across app restarts.

---

## [1.0.0] - 2026-10-28

### Added
- Initial release of PineApple Music client for Android and Android TV.
- Stream music from YouTube Music without ads.
- Time-synced lyrics with Romanized pronunciation support.
- Local audio playback and caching.
