# AuraLingo — Real-Time Speech Transcription & Personal Vocabulary Builder

[![Android Minimum SDK](https://img.shields.io/badge/Android-API%2026%2B%20%28Android%208.0%29-brightgreen?logo=android)](https://developer.android.com/)
[![Language](https://img.shields.io/badge/Language-Kotlin%202.0%2B-orange?logo=kotlin)](https://kotlinlang.org/)
[![UI Framework](https://img.shields.io/badge/UI-Jetpack%20Compose-blue?logo=jetpackcompose)](https://developer.android.com/jetpack/compose)
[![Architecture](https://img.shields.io/badge/Architecture-MVVM%20%2B%20Repository-purple)](https://developer.android.com/topic/architecture)
[![License](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

**AuraLingo** is a native Android application built to reduce language barriers during live lectures, conversations, and international meetings. Instead of pausing a conversation to switch to a dictionary app, **AuraLingo transcribes speech in real time, lets you tap any word for instant on-device translation, and turns saved terms into a personal flashcard deck.**

---

## Authors

- **Nicolò Cigalotti** ([cigalotty] (https://github.com/cigalotty)
- **Matteo Mastrosanti** ([mastroky] (https://github.com/mastroky))

---

## Problem & Solution

- **The Problem:** Following fast-paced lectures or discussions in a foreign language requires constant focus. Stopping to look up unfamiliar words breaks concentration and causes you to miss what comes next.
- **The Solution:** AuraLingo turns the live speech transcript into an interactive reading surface. Tapping any transcribed word extracts its surrounding sentence context, translates it offline into your native language, and saves it to your account's vocabulary bank in one tap.

---

## Key Features

- **Live Multi-Language Transcription (`Live`):** Continuous speech-to-text capture supporting English (`en`), Spanish (`es`), Italian (`it`), French (`fr`), and German (`de`) via Android's `SpeechRecognizer` API, with per-segment language tagging.
- **Interactive On-Device Word Lookup:** Tapping any word in the live transcript opens a bottom sheet with the original term, bounded sentence context, part-of-speech tag, and offline neural translation powered by Google ML Kit.
- **Multi-Profile Vocabulary Bank (`Vocabulary`):** Per-user local storage with instant search, language and part-of-speech filters, manual word creation/editing, localized metadata badges, and Snackbar **Undo** recovery on deletion.
- **Active Recall Flashcard Review (`Review`):** Interactive 3D flip cards with session filters (by language, part of speech, and *Word First* / *Translation First* mode) and progress tracking.
- **Dynamic Per-App Localization (`Profile`):** Full UI translation across 5 languages (`en`, `it`, `es`, `fr`, `de`) synced reactively with the active user's native language via `AppCompatDelegate` without restarting the app.
- **Cyber-Violet Material 3 Interface:** Dark-first UI designed with `48dp` minimum touch targets, clear visual feedback, and confirmation/undo flows.

---

## Screenshots

| Live Transcription | Vocabulary Bank | Flashcard Review | User Profile |
| :---: | :---: | :---: | :---: | :---: |
| ![Live](docs/screenshots/live.jpg) | ![Vocabulary](docs/screenshots/vocabulary.jpg) | ![Review](docs/screenshots/flashcards.jpg) | ![Profile](docs/screenshots/profile.jpg) |

---

## Architecture & Tech Stack

AuraLingo uses a layered **MVVM + Repository** architecture with unidirectional data flow (`StateFlow` / `Flow`), keeping UI rendering decoupled from persistence and speech/translation services.

| Component | Technology & Version | Purpose |
| :--- | :--- | :--- |
| **Language** | [Kotlin](https://kotlinlang.org/) `2.0+` | Primary application language and coroutines |
| **Android SDK** | **Min SDK 26** (Android 8.0) / **Target SDK 35** | Wide device compatibility and modern runtime APIs |
| **UI Toolkit** | [Jetpack Compose](https://developer.android.com/jetpack/compose) + Material 3 | Declarative UI and custom Cyber-Violet theme |
| **Local Database** | [Room](https://developer.android.com/training/data-storage/room) `2.6.1` | Isolated per-user SQLite storage (`UserProfile` & `VocabularyWord`) |
| **Session Preferences** | Jetpack DataStore Preferences | Persistent active user session management |
| **Async & State** | Kotlin Coroutines & `StateFlow` | Non-blocking I/O, model downloads, and reactive UI state |
| **Speech Engine** | Android `SpeechRecognizer` API | Real-time partial and final speech recognition |
| **Translation Engine** | [Google ML Kit Translate](https://developers.google.com/ml-kit/language/translation) `17.0.3` | On-device neural translation without external backend servers |
| **Localization** | AndroidX `AppCompatDelegate` | Per-app dynamic locale switching across 5 languages |

### Layer Breakdown

1. **UI Layer (`ui/live`, `ui/vocabulary`, `ui/review`, `ui/profile`, `ui/auth`, `ui/components`):** Stateless Jetpack Compose screens observing immutable `UiState` objects via `collectAsStateWithLifecycle()`.
2. **ViewModel Layer (`LiveSessionViewModel`, `SpeechViewModel`, `VocabularyViewModel`, `ReviewViewModel`, `ProfileViewModel`, `AuthViewModel`):** Scoped per active `userId` (`key = "..._$userId"`), handling user actions, input validation, and coroutine execution on `viewModelScope`.
3. **Repository & Data Layer (`data/auth`, `data/local`, `data/repository`):**
   - `AuthRepository` & `AuthDatabase`: Manages user registration, salted SHA-256 password hashing, login, and profile updates.
   - `UserDatabaseManager` & `VocabularyRepository`: Opens an isolated Room database file (`auralingo_vocab_<userId>.db`) per user account so data never leaks across profiles.
   - `TranslationRepository` & `SpeechRecognizerManager`: Wraps ML Kit language model downloads/translation and Android speech recognition callbacks.

---

## Database Schema (Room)

```kotlin
// AuthDatabase — Registered user accounts
@Entity(tableName = "user_profiles")
data class UserProfile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nickname: String,
    val email: String,
    val passwordHash: String,
    val nativeLanguageCode: String,
    val avatarUri: String? = null
)

// Per-User AppDatabase — Isolated personal vocabulary entries
@Entity(tableName = "vocabulary_words")
data class VocabularyWord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val originalWord: String,
    val translatedWord: String,
    val contextSentence: String,
    val categoryTag: String,
    val languageCode: String = "en",
    val partOfSpeech: String = "other",
    val timestamp: Long = System.currentTimeMillis()
)
