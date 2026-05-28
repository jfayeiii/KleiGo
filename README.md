# KleiGo — Offline Diary & Productivity App

A free, fully offline Android app combining a password-protected diary, a
to-do list, and a calendar/scheduler with reminder notifications.

## Tech Stack
- **Language:** Java
- **UI:** XML layouts
- **Database:** SQLite (`SQLiteOpenHelper`)
- **Min SDK:** 24 (Android 7.0) · **Target SDK:** 34

## Features
- Offline registration & login (passwords hashed with SHA-256, salted by username)
- Diary & notes: create, edit, delete; lock individual notes with a password
- To-do list: add, edit, complete (strike-through), delete tasks
- Scheduler: set a due date + time on any task via native pickers
- Calendar day-view: see everything scheduled for a chosen day
- Reminders: offline notifications via AlarmManager + BroadcastReceiver
- Reminders survive reboot (BootReceiver re-registers pending alarms)

## How to open & run
1. Open **Android Studio** → *Open* → select the `KleiGo` folder.
2. Let Gradle sync (it downloads the Android Gradle Plugin & dependencies —
   this needs internet the first time only).
3. Pick an emulator or a connected device and press **Run** ▶.

> Note: this folder is the source project, not a compiled APK. Android Studio
> builds the APK for you on first run.

## Project layout
```
app/src/main/
├── java/com/kleigo/app/
│   ├── SplashActivity, LoginActivity, RegisterActivity
│   ├── MainActivity            (Notes / Tasks / Calendar in one screen)
│   ├── NoteEditorActivity      (write + lock notes)
│   ├── TaskEditorActivity      (schedule + reminder)
│   ├── db/DbHelper             (all SQLite CRUD)
│   ├── model/  (User, Note, Task)
│   ├── adapter/ (NoteAdapter, TaskAdapter)
│   └── util/   (PasswordUtil, Session, ReminderScheduler,
│               ReminderReceiver, BootReceiver)
└── res/  (layout, values, drawable, menu, mipmap, xml)
```

## Notes on data & privacy
All data is stored locally in `kleigo.db` on the device. Nothing is uploaded.
Locked notes store only a salted hash of the note password — the password
itself is never saved.
