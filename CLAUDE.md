# CLAUDE.md

## Project Overview

Oppositrack is a Kotlin Multiplatform (KMP) Compose app targeting Android and iOS. Built with Compose Multiplatform v1.10.0 and Kotlin 2.3.0.

## Build Commands

```bash
# Build Android debug APK
./gradlew :composeApp:assembleDebug

# Run tests
./gradlew test

# Clean build
./gradlew clean build

# List all tasks
./gradlew tasks
```

For iOS, open `iosApp/` in Xcode.

## Project Structure

- `composeApp/src/commonMain/` - Shared Kotlin/Compose code
- `composeApp/src/androidMain/` - Android-specific code
- `composeApp/src/iosMain/` - iOS-specific code
- `composeApp/src/commonTest/` - Shared tests
- `iosApp/` - Xcode project for iOS

Base package: `com.example.oppositrack`

## Key Conventions

- **Multiplatform pattern**: Use `expect`/`actual` for platform-specific implementations (see `Platform.kt`)
- **UI**: Material3 theme with `@Composable` functions
- **Dependencies**: Managed via version catalog in `gradle/libs.versions.toml`
- **Code style**: Official Kotlin style (configured in `gradle.properties`)
- **No linter configured** — no ktlint, detekt, or editorconfig present

## Build Config

- Min SDK: 24, Target/Compile SDK: 36
- Android Gradle Plugin: 8.11.2
- Gradle: 8.14.3
- Configuration cache and build cache enabled
