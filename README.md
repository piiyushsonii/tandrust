# Tandrust

<p align="center">
  <strong>Liquid Glass AI Calorie, Macro &amp; Workout Tracker for Android</strong> — built natively with Kotlin, Jetpack Compose, Navigation 3, Health Connect, and English/Hinglish meal logging.
</p>

<p align="center">
  <img alt="Platform" src="https://img.shields.io/badge/Android-minSdk%2026%20%7C%20targetSdk%2036-0f2922?style=flat-square">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-2.3.20-0f2922?style=flat-square">
  <img alt="Compose" src="https://img.shields.io/badge/Jetpack%20Compose-BOM%202026.03.01-0f2922?style=flat-square">
  <img alt="Navigation" src="https://img.shields.io/badge/Navigation%203-1.0.1-10b981?style=flat-square">
</p>

<p align="center">
  <a href="https://piiyushsonii.github.io/tandrust/"><strong>Live Showcase Site &rarr;</strong></a>
</p>

---

## Visual Tour

### Onboarding, Daily Energy & Meal Logging

| Personalized Onboarding | Today Dashboard | Food Database | Voice / Text (English &amp; Hinglish) |
| :---: | :---: | :---: | :---: |
| <img src="./docs/assets/onboarding.png" width="210" alt="Tandrust onboarding target calculator"> | <img src="./docs/assets/dashboard.png" width="210" alt="Tandrust liquid-glass Daily Energy dashboard"> | <img src="./docs/assets/food-database.png" width="210" alt="Tandrust searchable Indian and global food database"> | <img src="./docs/assets/voice-logger.png" width="210" alt="Tandrust English and Hinglish voice or text meal logger"> |

### Workouts &amp; Progress

| Strength Workout Logger | 7-Day Moving Avg &amp; Adherence |
| :---: | :---: |
| <img src="./docs/assets/workouts.png" width="260" alt="Tandrust Upper Push Pull workout logger"> | <img src="./docs/assets/progress.png" width="260" alt="Tandrust progress chart and 7-day calorie adherence"> |

---

## Highlights

- **Liquid Glass Interface:** Translucent layered cards, glowing emerald macro arcs, floating bottom dock, and custom `TandrustWidgetProvider` home-screen widget.
- **Personalized Nutrition Engine:** Computes daily calorie, protein, carb, fat, and hydration targets from sex, diet preference (`All`, `Vegetarian`, `Eggetarian`, `Vegan`), age, height, weight, and goal (`Fat Loss`, `Maintain`, `Lean Gain`).
- **4-Way Food Logging:**
  - Searchable catalog with **39** Indian &amp; global food entries (`FoodDatabase.kt`, supporting phulka, roti, paratha, dal, rajma, chole, paneer, and gram/katori scaling).
  - **Voice / Text natural parser** supporting English &amp; Hinglish phrases like `"2 phulkas, 1 katori dal and 150g paneer"`.
  - AI Photo &amp; Barcode tabs inside `FoodLoggerSheet`.
- **Workout &amp; Progress Tracking:**
  - **3** structured splits (`Upper Push / Pull`, `Lower & Core`, `Full Body Express`) and **28** exercise templates (`WorkoutCatalog.kt`) with inline weight/rep adjustment.
  - 7-day moving average weight trend, calorie adherence streak, and Health Connect integration (`READ_STEPS`, `READ_ACTIVE_CALORIES_BURNED`, `READ_WEIGHT`, `WRITE_WEIGHT`, `READ_EXERCISE`, `WRITE_NUTRITION`).

---

## Project Structure

```text
tandrust/
├── app/src/main/kotlin/com/tandrust/app/
│   ├── MainActivity.kt
│   ├── core/          # FoodDatabase, WorkoutCatalog, NutritionEngine, NetworkServices, Models
│   ├── data/          # TandrustRepository
│   ├── ui/glass/      # LiquidGlass rendering primitives
│   ├── ui/screens/    # Dashboard, FoodLoggerSheet, Workouts, Progress, Profile/Onboarding, Settings
│   ├── ui/theme/      # Color, Palette, Theme, Type
│   └── widget/        # TandrustWidgetProvider
└── docs/              # GitHub Pages showcase site & app screenshots
```

---

## Tech Stack

| Layer | Technology |
| --- | --- |
| Language &amp; Build | Kotlin `2.3.20`, Android Gradle Plugin `9.0.1`, JDK `17` |
| UI | Jetpack Compose (BOM `2026.03.01`), Material 3, Navigation 3 `1.0.1` |
| Serialization &amp; Async | `kotlinx-serialization-json` `1.8.0`, Coroutines `1.10.2` |
| Platform | `minSdk = 26`, `targetSdk = 36`, `compileSdk = 36`, `applicationId = com.tandrust.app` |

---

## Build &amp; Run

```bash
./gradlew test assembleDebug
```

Open in Android Studio (with Android SDK 36 and JDK 17) to run on an emulator or physical device.
