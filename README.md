# SessionGram

An Android Telegram client experiment focused on importing **the user's own** Telethon and Pyrogram session strings.

> Status: architecture validation / proof-of-concept. This repository does not yet provide a working Telegram client or promise cross-library session compatibility.

## Project goals

- Android-first client with a native Kotlin UI.
- Explicit session format selection: Telethon or Pyrogram.
- Keep session credentials local; never send them to a project backend or log them.
- Validate the chosen session with the corresponding supported library/runtime before adding chat UI.
- Build debug APKs with GitHub Actions and publish them as workflow artifacts.

## Important compatibility note

Telethon and Pyrogram sessions are library-specific authorization formats. A session string is not a generic Telegram login token and cannot be assumed to import into TDLib or another client. The proof-of-concept must test each format independently using its originating library. No session conversion or compatibility is claimed until verified.

## Security

Treat every session string as a password that can grant account access. Use only sessions belonging to you or accounts you are explicitly authorized to manage. Do not paste real session strings into GitHub issues, commits, Actions logs, screenshots, or chat. The app should use encrypted local storage and provide a logout / delete-session action.

## Initial milestones

1. Document and verify library/runtime compatibility on Android.
2. Build the native shell and session-format selector.
3. Add local secure credential entry and validation UX.
4. Add read-only account/dialog proof-of-concept.
5. Add chat UI and normal messaging features after compatibility tests.
6. Add release signing and distribution only after debug builds and tests pass.

## Build

The Android Gradle project and GitHub Actions workflow will be added after the runtime feasibility spike is selected.