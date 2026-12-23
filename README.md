# 8ball-pool — Pool Aim Analyzer

Android companion app for studying billiards geometry from screenshots.

## Scope
- Import a screenshot using Android Photo Picker.
- Display the selected image for review.
- Keep analysis user-controlled and manual in the starter release.
- Planned: table calibration, manual ball markers, and educational trajectory overlays.

This project is independent of 8 Ball Pool. It does not modify the game, automate shots, read game memory, or interact with game servers.

## Build
Open this project in Android Studio (Giraffe or newer), allow Gradle sync, then run the `app` configuration on an Android device (minSdk 26).

## Current status
Initial Android Compose scaffold with screenshot import. Image recognition and geometry tools are not implemented yet.
