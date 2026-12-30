# SessionGram

An Android Telegram-client experiment focused on importing **the user's own** Telethon and Pyrogram session strings.

> Current status: first Android proof-of-concept scaffold. This is not yet a complete Telegram chat client.

## What is in this repository

- Kotlin Android app shell with Telethon/Pyrogram format selection.
- Embedded Python bridge using Chaquopy.
- Local connection/profile probe using the matching source library.
- GitHub Actions debug-APK workflow.
- No backend: session strings and API hashes are passed directly to the on-device Python runtime and are not intentionally persisted or logged.

## Compatibility facts

Telethon and Pyrogram use distinct library-specific session-string formats. Each string must be loaded by its originating library; this project does not convert between them or claim that either can be pasted directly into TDLib. The first milestone verifies a session and fetches the current account profile. Chats, message history, sending, media, and notifications are not implemented yet.

## Security

A session string is equivalent to a password for the Telegram account. Use only your own session or one you are explicitly authorized to manage. Never put real session strings or API hashes in GitHub, issues, Actions logs, screenshots, or chat. The current prototype keeps entered values in memory only and clears the session field after successful verification.

## Build

Pushes to `main` and manual workflow dispatch run the Android debug build. The resulting `app-debug.apk` is uploaded as the `SessionGram-debug-apk` workflow artifact.

## Source reuse note

The candidate project `Vinddictive/TgLiszt` was inspected for feasibility. Its GitHub repository currently declares no license, so its source code is not copied into this project. SessionGram uses the public Telethon and Pyrogram APIs documented by their maintainers instead.

## Next milestones

1. Get a clean Android build in CI.
2. Test Telethon and Pyrogram separately on a physical Android device with test-owned sessions.
3. Add safe dialog listing and message display.
4. Add normal messaging and media features.
5. Add encrypted local session persistence only if explicitly needed, with logout/delete controls.
