# EdgeFlow

[![Build](https://img.shields.io/badge/build-not%20configured-lightgrey)](#testing)
[![License](https://img.shields.io/badge/license-not%20configured-lightgrey)](#license)
[![Version](https://img.shields.io/badge/version-1.0.2-blue)](app/build.gradle.kts)
[![Coverage](https://img.shields.io/badge/coverage-not%20configured-lightgrey)](#testing)
[![Last commit](https://img.shields.io/github/last-commit/michaelsam94/EdgeFlow)](https://github.com/michaelsam94/EdgeFlow)
[![Open issues](https://img.shields.io/github/issues/michaelsam94/EdgeFlow)](https://github.com/michaelsam94/EdgeFlow/issues)

EdgeFlow is an Android gesture helper that turns the left and right screen edges into configurable
one-handed action zones. It is designed for Android users who want faster access to navigation,
notifications, media controls, volume controls, screenshots, accessibility shortcuts, and app launchers.

## Project Overview

EdgeFlow displays subtle edge handles and uses an accessibility service to turn hold-and-swipe gestures
into system actions. The app ships with six fixed edge zones, five circular-menu slots per zone, local
settings storage, and generated Google Play graphics.

No hosted demo is configured. The app must be installed on an Android device or emulator to try the
gesture and accessibility-service workflow.

<table>
  <tr>
    <td><img src="play-store/phone/01_dashboard.png" alt="EdgeFlow dashboard" width="220"></td>
    <td><img src="play-store/phone/02_edge_zones.png" alt="Edge zone editor" width="220"></td>
    <td><img src="play-store/phone/03_customize_actions.png" alt="Action customization" width="220"></td>
  </tr>
</table>

## Key Features

- ⚡ Six ergonomic edge zones split across the left and right screen edges.
- 🎛️ Five-action circular menus for each edge zone, with 30 default shortcuts.
- 🧭 Accessibility-service actions for Back, Home, Recents, notifications, quick settings, and more.
- 🎨 Adjustable visual handles with color, width, transparency, and touch-feedback controls.
- 📳 Optional haptic feedback for gesture arming and action execution.
- 🗃️ Local Room persistence for zones, menu items, and recent gesture activity.
- 🧪 Robolectric and Roborazzi tests for app behavior and Play Store assets.
- 🖼️ Generated Google Play screenshots, app icon, feature graphic, and listing copy.

## Architecture Overview

```mermaid
flowchart TD
    User["Android user"] --> UI["Jetpack Compose settings UI"]
    User --> Handles["Left and right edge handles"]
    UI --> Repo["EdgeFlowRepository"]
    Handles --> Service["EdgeOverlayService"]
    Service --> Recognizer["EdgeGestureRecognizer"]
    Recognizer --> Menu["Floating circular menu"]
    Menu --> Actions["Global actions, key events, intents"]
    Service --> Repo
    Repo --> Room["Room database"]
    Repo --> Prefs["SharedPreferences"]
    Tests["Robolectric and Roborazzi tests"] --> Assets["Play Store graphics"]
```

### Components And Layers

`MainActivity` hosts the Jetpack Compose setup, permission flow, settings screens, simulator view, and
zone customization UI. It observes repository state and guides the user toward overlay and accessibility
permissions.

`EdgeOverlayService` is the accessibility service declared in `AndroidManifest.xml`. It creates the edge
overlays, recognizes hold-and-swipe gestures, renders the circular menu, and executes the selected Android
action.

`EdgeFlowRepository` is the state boundary for the app. It stores zone and menu data in Room and persists
visual or feedback preferences in `SharedPreferences`.

### Request And Data Flow

1. The user grants display-over-other-apps and accessibility permissions.
2. The accessibility service creates edge handles based on repository settings.
3. A hold-and-swipe resolves the touched zone and opens the zone's five-item circular menu.
4. Releasing over a menu item executes the selected action and records a local activity entry.
5. Compose screens observe repository flows so settings and activity stay current.

### Design Patterns

EdgeFlow uses repository-based state access, Room DAOs, Kotlin sealed classes for gesture actions,
Compose state collection, and service-owned system-action execution. The UI configures behavior while the
accessibility service owns runtime overlay and action work.

## Tech Stack & Libraries

| Layer | Technology | Version | Purpose |
| --- | --- | --- | --- |
| Mobile platform | Android Gradle Plugin | 9.1.1 | Android app build system |
| Language | Kotlin | 2.2.10 | App, service, model, and test code |
| UI | Jetpack Compose BOM | 2024.09.00 | Declarative Android UI |
| UI components | Material 3 | BOM-managed | Settings, controls, and app surfaces |
| Persistence | Room | 2.7.0 | Local database for zones, menus, and logs |
| Async | Kotlin coroutines | 1.10.2 | Background repository and service work |
| Lifecycle | AndroidX Lifecycle | 2.8.7 | Lifecycle-aware Compose state collection |
| Networking | Retrofit | 2.12.0 | Available dependency; no active API client is documented |
| Networking | OkHttp | 4.10.0 | Available dependency; no active HTTP flow is documented |
| Serialization | Moshi | 1.15.2 | Available dependency and KSP code generation |
| Screenshots | Roborazzi | 1.59.0 | Play Store screenshot and graphic generation |
| Testing | JUnit | 4.13.2 | JVM unit test framework |
| Testing | Robolectric | 4.16.1 | Android tests on the JVM |
| Secrets | Secrets Gradle Plugin | 2.0.1 | Reads `.env` and `.env.example` |

## Prerequisites

| Requirement | Version | Notes |
| --- | --- | --- |
| Operating system | macOS, Linux, or Windows | Android Studio is recommended |
| Android Studio | Current stable recommended | Required for emulator and SDK management |
| JDK | 11 or newer | Project compiles with Java 11 compatibility |
| Android SDK | compileSdk 36.1 | Install through Android Studio SDK Manager |
| Gradle | Wrapper included | Use `./gradlew` from this directory |
| Android device or emulator | API 24 or newer | Required for install and permission testing |

| Variable | Required | Default | Description |
| --- | --- | --- | --- |
| `GEMINI_API_KEY` | Yes for the AI Studio secret convention | `MY_GEMINI_API_KEY` in `.env.example` | Read by the Secrets Gradle Plugin; no active Gemini feature is documented in app code. |
| `KEYSTORE_PATH` | Yes for release signing | `my-upload-key.jks` | Absolute or relative path to the release upload keystore. |
| `STORE_PASSWORD` | Yes for release signing | Not configured | Release keystore password. |
| `KEY_ALIAS` | No | `upload` | Release key alias. |
| `KEY_PASSWORD` | Yes for release signing | Not configured | Release key password. |

## Installation & Setup

1. Clone the repository:

   ```bash
   git clone https://github.com/michaelsam94/EdgeFlow.git
   cd EdgeFlow
   ```

2. Install Android Studio and the Android SDK for API 36.

3. Create the local environment file:

   ```bash
   cp .env.example .env
   ```

4. Edit `.env` if your workflow requires a real `GEMINI_API_KEY`.

5. Let Gradle download dependencies:

   ```bash
   ./gradlew tasks
   ```

6. Build a debug APK:

   ```bash
   ./gradlew assembleDebug
   ```

7. Install the app on a connected device or emulator:

   ```bash
   ./gradlew installDebug
   ```

8. Open EdgeFlow and grant the overlay and accessibility permissions when prompted.

Database setup is automatic. Room creates the local database on first launch and the repository supplies
the default edge zones and menu items.

## Configuration

Android build configuration lives in `app/build.gradle.kts`. It defines package
`com.michael.edgeflow`, min SDK 24, target SDK 36, version code 9, version name `1.0.2`, debug signing,
and release signing.

Dependency and plugin versions are centralized in `gradle/libs.versions.toml`. Runtime user preferences
are stored in `SharedPreferences` under `edgeflow_preferences` and can be changed through the app UI.

Default zones and menu actions are defined in
`app/src/main/java/com/michael/edgeflow/model/DefaultEdgeConfiguration.kt`. Changing these defaults
requires a rebuild and reinstall for fresh installs; existing local data may preserve user edits.

Accessibility-service metadata lives in `app/src/main/res/xml/accessibility_service_config.xml`.
Manifest permissions are declared in `app/src/main/AndroidManifest.xml`.

## Usage / Quick Start

### Run The Android App

Build and install the debug variant:

```bash
./gradlew installDebug
```

Then enable the required device permissions:

```text
Settings > Apps > Special app access > Display over other apps > EdgeFlow
Settings > Accessibility > EdgeFlow Gesture Controller
```

After permissions are enabled, hold on a left or right edge handle, swipe inward, keep holding, and
release over a circular menu item to trigger the selected action.

### Generate Play Store Assets

Regenerate store graphics with the Roborazzi-backed Gradle task:

```bash
./gradlew generatePlayStoreAssets
```

The output is written to `play-store/` and includes:

```text
play-store/app-icon-512.png
play-store/feature-graphic.png
play-store/phone/
play-store/tablet/
play-store/contact-sheet.png
```

### Build A Release APK

Set signing secrets, then assemble the release variant:

```bash
KEYSTORE_PATH=/absolute/path/to/my-upload-key.jks \
STORE_PASSWORD=your-store-password \
KEY_PASSWORD=your-key-password \
./gradlew assembleRelease
```

## API Reference

Not applicable. EdgeFlow is an Android application with a local accessibility service and local Room
database. This repository does not define public HTTP endpoints, a public SDK, or a command-line API.

## Project Structure

```text
.
├── README.md
├── app/
│   ├── build.gradle.kts
│   ├── proguard-rules.pro
│   └── src/
│       ├── main/              # Android app source, manifest, resources, and service config
│       ├── test/              # JVM, Robolectric, and Roborazzi tests
│       └── androidTest/       # Instrumented Android tests
├── docs/
│   └── superpowers/           # Local implementation specs and plans
├── generated-assets/          # Generated app icon source and preview assets
├── gradle/
│   ├── libs.versions.toml     # Dependency and plugin version catalog
│   └── wrapper/               # Gradle wrapper files
├── play-store/
│   ├── phone/                 # Phone screenshots for Google Play
│   ├── tablet/                # Tablet screenshots for Google Play
│   └── listing-descriptions.md
├── build.gradle.kts           # Top-level Gradle plugin declarations
├── settings.gradle.kts        # Gradle module settings
└── .env.example               # Local secret template
```

## Testing

Run JVM unit tests, Robolectric tests, and non-screenshot Compose tests:

```bash
./gradlew testDebugUnitTest
```

Run connected Android tests on an emulator or physical device:

```bash
./gradlew connectedDebugAndroidTest
```

Regenerate Roborazzi Play Store screenshots and graphics:

```bash
./gradlew generatePlayStoreAssets
```

Tests live under `app/src/test/java/com/michael/edgeflow/` and
`app/src/androidTest/java/com/michael/edgeflow/`. Test files use the `*Test.kt` naming convention, with
Play Store screenshot suites under the `playstore` package.

Coverage reporting is not configured in this repository.

## Deployment

### Android

Debug builds:

```bash
./gradlew assembleDebug
```

Release builds:

```bash
KEYSTORE_PATH=/absolute/path/to/my-upload-key.jks \
STORE_PASSWORD=your-store-password \
KEY_ALIAS=upload \
KEY_PASSWORD=your-key-password \
./gradlew assembleRelease
```

For Google Play, review `play-store/listing-descriptions.md`, upload the graphics in `play-store/`, and
provide a privacy policy URL in Play Console under App content.

Docker and docker-compose are not configured because this is a native Android project.

### Privacy Policy

Not configured in this repository. Google Play still requires a hosted privacy policy URL before release,
but no deployable privacy-policy site is tracked in this app repository.

### Health Check

Not applicable. EdgeFlow is installed locally on Android devices and does not expose a server health
endpoint.

## Contributing

1. Fork the repository and create a focused branch such as `feature/action-picker` or
   `fix/overlay-bounds`.
2. Use Conventional Commits, for example `feat: add menu action picker` or
   `fix: clamp overlay handle bounds`.
3. Keep Kotlin code formatted with the repository's official Kotlin style.
4. Run relevant tests before opening a pull request:

   ```bash
   ./gradlew testDebugUnitTest
   ```

5. Include updated screenshots or regenerated Play Store assets when UI changes affect store graphics.
6. Use this PR checklist:
   - Build or tests run locally.
   - Accessibility-service behavior reviewed on device when relevant.
   - New configuration documented in this README or a focused doc.
   - Play Store copy or screenshots updated when release-facing behavior changes.

`./docs/CONTRIBUTING.md` is not configured. Add it when contributor workflow grows beyond this README.

## Roadmap

- [ ] Configure CI for Gradle builds and unit tests.
- [ ] Add coverage reporting for JVM tests.
- [ ] Document or remove unused networking and AI-related dependencies.
- [ ] Add a dedicated contributor guide in `docs/CONTRIBUTING.md`.
- [ ] Add a release checklist for Google Play publishing.

## License

Not configured. No `LICENSE` or `COPYING` file was found in this repository.

Copyright ownership is not declared in repository files.

## Acknowledgements & Credits

EdgeFlow is built with Android, Kotlin, Jetpack Compose, Material 3, Room, Kotlin coroutines,
Robolectric, and Roborazzi. Store graphics are generated for Google Play Console, and dependency
versions are managed through Gradle's version catalog.
