# AuraLingo — Real-Time Speech Transcription & Personal Vocabulary Builder

[![Android Minimum SDK](https://img.shields.io/badge/Android-API%2026%2B%20%28Android%208.0%29-brightgreen?logo=android)](https://developer.android.com/)
[![Language](https://img.shields.io/badge/Language-Kotlin%202.0%2B-orange?logo=kotlin)](https://kotlinlang.org/)
[![UI Framework](https://img.shields.io/badge/UI-Jetpack%20Compose-blue?logo=jetpackcompose)](https://developer.android.com/jetpack/compose)
[![Architecture](https://img.shields.io/badge/Architecture-MVVM%20%2B%20Repository-purple)](https://developer.android.com/topic/architecture)
[![License](https://img.shields.io/badge/License-MIT-yellow.svg)](LICENSE)

**AuraLingo** is a native Android application built to reduce language barriers during live lectures, conversations, and international meetings. Instead of pausing a conversation to switch to a dictionary app, **AuraLingo transcribes speech in real time, lets you tap any word for instant on-device translation, and turns saved terms into a personal flashcard deck.**

---

## Authors

- **Nicolò Cigalotti** ([@cigalotty](https://github.com/cigalotty))
- **Matteo Mastrosanti** ([@mastroky](https://github.com/mastroky))

---

## Overview & Objectives

- **The Problem:** Following fast-paced lectures or discussions in a foreign language requires constant focus. Stopping to look up unfamiliar words breaks concentration and causes you to miss what comes next.
- **The Solution:** AuraLingo turns the live speech transcript into an interactive reading surface. Tapping any transcribed word extracts its surrounding sentence context, translates it offline into your native language, and saves it to your personal vocabulary bank in one tap.

### Project Objectives

1. **Real-Time Speech Capture:** Provide continuous, low-latency speech transcription in multiple languages with clear visual separation between provisional and confirmed segments.
2. **Contextual On-Device Translation:** Translate both isolated words and their surrounding sentence context locally via Google ML Kit without relying on external servers.
3. **Multi-User Data Isolation:** Support multiple local accounts on a single device with salted SHA-256 authentication and physically isolated Room databases per user.
4. **Active Recall Study Mode:** Reinforce vocabulary retention through interactive 3D flip flashcards filtered dynamically by the user's active native language.
5. **Accessible Multilingual Experience:** Deliver a responsive Material Design 3 dark interface localized across 5 languages (`en`, `es`, `it`, `fr`, `de`).

---

## Key Features

- **Live Multi-Language Transcription (`Live`):** Continuous speech-to-text capture supporting English (`en`), Spanish (`es`), Italian (`it`), French (`fr`), and German (`de`) via Android's `SpeechRecognizer` API, with per-segment source language tagging.
- **Interactive On-Device Word Lookup:** Tapping any word in the live transcript opens a bottom sheet with the original term, bounded sentence context (`±8` words), part-of-speech tag, and offline neural translation powered by Google ML Kit.
- **Multi-Profile Vocabulary Bank (`Vocabulary`):** Per-user local storage filtered by the active native language, featuring instant search, language and part-of-speech filters, manual word creation/editing, localized badges, and Snackbar **Undo** recovery on deletion.
- **Active Recall Flashcard Review (`Review`):** Interactive 3D flip cards with session filters (by language, part of speech, and *Word First* / *Translation First* mode) and mastery progress tracking.
- **Dynamic Per-App Localization (`Profile`):** Full UI translation across 5 languages (`en`, `it`, `es`, `fr`, `de`) synced reactively with the active user's native language via `AppCompatDelegate` without restarting the app.
- **Cyber-Violet Material 3 Interface:** Dark-first UI designed with `48dp × 48dp` minimum touch targets, clear visual feedback, and confirmation/undo flows.

---

## Screenshots

| Live Transcription | Vocabulary Bank | Flashcard Review | User Profile |
| :---: | :---: | :---: | :---: |
| ![Live](docs/screenshots/live.jpg) | ![Vocabulary](docs/screenshots/vocabulary.jpg) | ![Review](docs/screenshots/flashcards.jpg) | ![Profile](docs/screenshots/profile.jpg) |

---

## Tech Stack & Tooling Versions

| Category | Technology / Tool | Version / Target | Purpose |
| :--- | :--- | :--- | :--- |
| **Language** | [Kotlin](https://kotlinlang.org/) | `2.0.21+` | Primary application language and coroutines |
| **Build System** | Android Gradle Plugin (AGP) / Gradle | `AGP 8.7+` / `Gradle 8.9+` | Build automation, KSP annotation processing, and dependency management |
| **Android SDK** | `minSdk` / `compileSdk` / `targetSdk` | `API 26` (Android 8.0) / `API 35` | Broad compatibility and modern per-app locale & runtime APIs |
| **UI Toolkit** | [Jetpack Compose](https://developer.android.com/jetpack/compose) + Material 3 | Compose BOM `2024.10+` | Declarative UI and custom Cyber-Violet dark theme |
| **Local Database** | [Room](https://developer.android.com/training/data-storage/room) + KSP | `2.6.1` | Isolated per-user SQLite storage (`UserProfile` & `VocabularyWord`) |
| **Session Storage** | Jetpack DataStore Preferences | `1.1.1` | Asynchronous persistence of the active user session |
| **Async & State** | Kotlin Coroutines & `StateFlow` | `1.8.1+` | Non-blocking I/O, parallel translation, and reactive UI state |
| **Speech Engine** | Android `SpeechRecognizer` API | Platform SDK | Continuous partial and final speech recognition |
| **Translation Engine** | [Google ML Kit Translate](https://developers.google.com/ml-kit/language/translation) | `17.0.3` | On-device neural translation without external backend servers |
| **Localization & Media** | AndroidX `AppCompat` / Coil | `1.7.0` / `2.7.0` | Dynamic per-app locale switching and profile avatar loading |
| **Testing** | JUnit 4 & `kotlinx-coroutines-test` | `4.13.2` / `1.8.1` | Automated unit testing for ViewModels and text/language utilities |

---

## Architecture & Project Structure

AuraLingo follows a layered **MVVM + Repository** architecture with unidirectional data flow (`StateFlow` / `Flow`), keeping UI rendering decoupled from persistence and speech/translation services.

### Layer Breakdown

1. **UI Layer (`ui/live`, `ui/vocabulary`, `ui/review`, `ui/profile`, `ui/auth`, `ui/components`):** Stateless Jetpack Compose screens and modal bottom sheets observing immutable `UiState` objects via `collectAsStateWithLifecycle()`.
2. **ViewModel Layer (`LiveSessionViewModel`, `SpeechViewModel`, `VocabularyViewModel`, `ReviewViewModel`, `ProfileViewModel`, `AuthViewModel`):** Scoped per active `userId` (`key = "u$userId"`), handling user actions, form validation, and coroutine execution on `viewModelScope`.
3. **Repository, Data & Utility Layer (`data/auth`, `data/local`, `data/repository`, `util`):**
   - `AuthRepository` & `AuthDatabase`: Manages user registration, salted SHA-256 password hashing, login, and reactive profile updates.
   - `UserDatabaseManager` & `VocabularyRepository`: Opens and caches (`ConcurrentHashMap`) an isolated Room database file (`auralingo_vocab_<userId>.db`) per account so data never leaks across profiles.
   - `TranslationRepository` & `SpeechRecognizerManager`: Wraps ML Kit language model downloads/translation and Android speech recognition callbacks.
   - `TextAndLanguageUtils` & `LocaleManager`: Handles sentence-bounded context extraction, canonical ISO language normalization, and runtime locale synchronization.

### Directory Structure

```text
app/src/
├── main/
│   ├── java/com/example/auralingo/
│   │   ├── data/
│   │   │   ├── auth/          # AuthDatabase, AuthRepository, SessionManager, UserDao, UserProfile
│   │   │   ├── local/         # AppDatabase, UserDatabaseManager, VocabularyDao, VocabularyWord
│   │   │   └── repository/    # TranslationRepository, TranslationState, VocabularyRepository
│   │   ├── ui/
│   │   │   ├── auth/          # AuthScreen, LoginScreen, RegisterScreen, AuthViewModel
│   │   │   ├── components/    # Reusable dropdown selectors and vocabulary filter bar
│   │   │   ├── live/          # LiveSessionScreen, TranscriptionScreen, WordLookupBottomSheet, LiveSessionViewModel
│   │   │   ├── main/          # MainScreen (Material 3 NavigationBar & keyed ViewModels)
│   │   │   ├── profile/       # ProfileScreen, ProfileViewModel
│   │   │   ├── review/        # ReviewScreen (3D flashcards), ReviewViewModel
│   │   │   ├── speech/        # SpeechRecognizerManager, SpeechViewModel, TranscriptSegment
│   │   │   ├── theme/         # Cyber-Violet Color.kt & Theme.kt
│   │   │   └── vocabulary/    # VocabularyScreen, Add/EditWordBottomSheet, VocabularyViewModel
│   │   ├── util/              # LocaleManager, SupportedLanguages, TextAndLanguageUtils
│   │   └── MainActivity.kt    # Entry point extending AppCompatActivity
│   └── res/                   # Adaptive launcher icons, locales_config.xml, strings.xml (en, es, it, fr, de)
└── test/
    └── java/com/example/auralingo/
        ├── ui/                # AuthViewModelTest, LiveSessionViewModelTest, ProfileViewModelTest, ReviewViewModelTest, VocabularyViewModelTest
        └── util/              # TextAndLanguageUtilsTest
```

### Database Schema (Room)

```kotlin
// AuthDatabase — Registered user accounts (auralingo_auth.db)
@Entity(tableName = "user_profiles")
data class UserProfile(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val nickname: String,
    val email: String,
    val passwordHash: String,
    val nativeLanguageCode: String,
    val avatarUri: String? = null
)

// Per-User AppDatabase — Isolated personal vocabulary entries (auralingo_vocab_<userId>.db)
@Entity(tableName = "vocabulary_words")
data class VocabularyWord(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val originalWord: String,
    val translatedWord: String,
    val contextSentence: String,
    val categoryTag: String,
    val languageCode: String = "en",
    val targetLanguage: String = "en",
    val partOfSpeech: String = "other",
    val timestamp: Long = System.currentTimeMillis()
)
```

---

## Services, Permissions & Resources

- **Android `SpeechRecognizer`:** Requires the `android.permission.RECORD_AUDIO` runtime permission (requested interactively when starting live transcription). Uses the device's built-in speech recognition service.
- **Google ML Kit On-Device Translation:** Downloads compact language models (~30 MB per language) on first use over `INTERNET` / `ACCESS_NETWORK_STATE`. Once downloaded, all word and sentence translations run 100% offline on the device. **No cloud API keys, `.env` files, or external credentials are required.**
- **Graphic Assets & Licensing:** Custom application icon (`aura_icon_transparent.png` and adaptive launcher layers) created specifically for AuraLingo. All third-party dependencies are open-source libraries distributed via Google Maven and Maven Central.

---

## Setup, Build & Run Instructions

### Prerequisites

- **Android Studio:** Ladybug (`2024.2.1`) or newer
- **JDK:** Java Development Kit **17** or **21** (bundled with Android Studio)
- **Android SDK:** Android SDK Platform **35** and Build-Tools `35.0.0`
- **Target Device:** Physical Android device running **Android 8.0 (API 26) or higher** with Google Speech Services installed (recommended for real microphone testing), or an Android Studio Emulator (API 35).

### 1. Clone the Repository

```bash
git clone [https://github.com/mastroky/AuraLingo.git](https://github.com/mastroky/AuraLingo.git)
cd AuraLingo
```

### 2. Open and Sync in Android Studio

1. Launch **Android Studio** and select **File > Open...**, choosing the cloned `AuraLingo` directory.
2. Wait for **Gradle Sync** to download dependencies and configure KSP automatically.

### 3. Build & Run the Application

**Option A — From Android Studio:**
1. Connect a physical Android device via USB (with **USB Debugging** enabled) or start an Android Emulator.
2. Select the `app` run configuration and click **Run** (`Shift + F10`).

**Option B — From the Command Line (Gradle Wrapper):**

```bash
# Build the debug APK (macOS / Linux)
./gradlew assembleDebug

# Build the debug APK (Windows PowerShell / CMD)
.\gradlew.bat assembleDebug
```

The generated APK will be located at:
`app/build/outputs/apk/debug/app-debug.apk`

### 4. Run Automated Unit Tests

To execute the local unit test suite in `app/src/test`:

```bash
./gradlew testDebugUnitTest
```

> **Note for Live Demo / Testing:** An internet connection is only needed the first time a new language pair is translated so Google ML Kit can download the offline model (~30 MB). Once cached, airplane mode / offline operation is fully supported.

---

## License

This project is licensed under the **MIT License** — see the [LICENSE](LICENSE) file for details.
