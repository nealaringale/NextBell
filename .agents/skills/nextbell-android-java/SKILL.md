---
name: nextbell-android-java
description: Implements and debugs NextBell's native Java Android student app, including screens, lifecycle, permissions, alarms, notifications, home-screen widget, and background behaviour. Use for changes under android/app or Android-specific features.
---

# NextBell Native Android Engineering

## Stack constraints

- Primary student app: native Java in `android/app/`.
- Java source/target compatibility: Java 17.
- Compile SDK 36, target SDK 36, minimum SDK 26.
- Gradle wrapper/project configuration is authoritative; inspect `android/settings.gradle`, `android/build.gradle`, and `android/app/build.gradle` before changing versions.
- UI is currently implemented with native Android Views hosted by `MainActivity`; do not introduce Kotlin, Jetpack Compose, Flutter, React Native, or a new UI framework unless the user explicitly requests an architectural migration.

## Engineering workflow

1. Trace the screen/event from `MainActivity` through its store, scheduler/receiver, and persistence layer.
2. Preserve existing SharedPreferences keys and migration behaviour. Search for all readers/writers before renaming a key.
3. Keep UI rendering separate from data transformation and scheduling logic where the current architecture allows.
4. Use lifecycle-safe registration/unregistration for receivers, listeners, observers, and callbacks.
5. Handle process death, reboot, app update, time/date changes, permission revocation, and duplicate scheduling where relevant.
6. Use Android APIs compatible with minSdk 26 and verify behaviour changes introduced by target SDK 36.
7. Keep the student and Admin app modules separate.

## Notifications, alarms, widgets and background work

- Inspect `NotificationScheduler.java`, `ClassReminderReceiver.java`, `BootReceiver.java`, `LiveStatusReceiver.java`, and `NextClassWidgetProvider.java` before changing timetable alerts or widget refresh.
- Make scheduling idempotent: repeated refreshes must not create duplicate alarms or notifications.
- Use stable PendingIntent identity/request codes and explicit intents where appropriate.
- Respect exact-alarm and notification runtime permission requirements for the active Android API level. Do not assume permissions are granted.
- Re-schedule after reboot or relevant timetable/profile changes where the existing design expects it.
- Do not promise guaranteed background execution on all OEM devices. Explain battery optimisation and vendor-specific restrictions truthfully.
- Test daylight/time-zone/date boundaries and transitions between class, break, and no-class states.

## SMS and notification access

- SMS and notification content are sensitive. Follow `nextbell-firebase-privacy-sync` before touching ingestion, disclosures, persistence, or upload paths.
- Keep raw SMS text out of logs, analytics, backups, and cloud documents.
- Keep permission requests tied to a clear user-initiated feature and existing disclosure/consent flow.
- Do not broaden permissions or add a second collection path as a convenience.

## Verification

Run relevant Java unit tests and Android lint/build. At minimum, for Android logic changes, from `android/` run:

```sh
gradle --no-daemon :app:testDebugUnitTest :app:lintDebug assembleDebug
```

Use focused test classes first during iteration, then the full command. Never state that a build or test passed unless its actual command result was observed.
