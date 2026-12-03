# EduTrack

> **Every chapter brings you closer.**

EduTrack is a native, offline-first Android academic journey, syllabus tracking, and study management application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **Room Database**, **DataStore**, and **WorkManager**.

## Core Features
- **Automatic Preloaded Syllabus System:** Bundled offline syllabus datasets aligned with NCERT, CBSE, ASSEB/AHSEC, NMC/NTA (NEET UG, JEE Main/Advanced, CUET UG), and UPSC CSE across Class 9–12 and competitive tracks.
- **Multi-Journey Isolation:** Track multiple exams simultaneously (e.g., Class 11/12 Boards + NEET UG) without mixing syllabus progress.
- **4-State Topic & Subtopic Tracking:** Mark topics as *Not Started*, *In Progress*, *Completed*, or *Revision Required* with instant search, filters, and custom missing-content support.
- **Home Dashboard & Academic Roadmap:** Live completion hero card, subject progress bars, animated milestone timeline, and automatic achievement badges.
- **Study Planner & Revision Centre:** Daily missions, weekly goals, spaced-repetition cycles (`1, 3, 7, 14, 30` days or custom), multi-exam countdowns, and offline WorkManager reminders.
- **Analytics, Backup & PDF Reports:** Donut/bar/heatmap charts built strictly from local data, SAF JSON Backup & Restore with validation, and multi-page PDF Academic Progress Reports.
- **Privacy-First:** 100% offline. No login, no ads, no tracking SDKs, and no cloud account required.

## Installation (Android)
1. Open the **Releases** section of this repository.
2. Download the latest `EduTrack-v1.0.0-build.x.apk` asset.
3. Tap the APK on your Android device (Android 8.0 / API 26+) to install.

## Automated Cloud Build (GitHub Actions)
Every push to `main` automatically:
1. Executes all unit tests (`gradle testDebugUnitTest`).
2. Compiles and optimizes the R8-shrunk release APK (`gradle assembleRelease`).
3. Publishes the signed APK directly to **GitHub Releases**.

## Developer
**Shahalam Laskar**  
Email: `shahalamlaskar.official@gmail.com`  
Website: [shahalamlaskar.click](https://shahalamlaskar.click)
