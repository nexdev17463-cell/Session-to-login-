# SessionGram

An Android Telegram client prototype for importing **the device owner's own** Telethon or Pyrogram String Session.

## Current implementation

- Kotlin Android interface with Telethon/Pyrogram session selector.
- Embedded Python runtime using Chaquopy.
- On-device authentication with the matching source library.
- Chat/dialog list (up to 60 conversations).
- Message history (up to 50 messages per conversation).
- Send text messages.
- Logout clears the in-memory session reference.
- GitHub Actions debug APK build.

## Important compatibility details

Telethon and Pyrogram sessions are library-specific. The app loads each session with its originating library; it does not convert these session formats into TDLib or official Telegram Android sessions. This is a custom client UI backed by the selected library, not the official Telegram app.

## Current limitations

This is an early messaging MVP, not full Telegram feature parity. Media upload/download, voice messages, contacts, global search, notifications, live update streaming, folders, topics, calls, and full account settings are not implemented yet. Chat history and dialogs are fetched on demand; refresh is manual by reopening the list or conversation.

## Security

A String Session is equivalent to a password for the Telegram account. Use only your own session or one you are explicitly authorized to manage. Never place real session strings or API hashes in GitHub, issues, Actions logs, screenshots, or chat.

SessionGram has no backend. Session values are passed to the on-device Python runtime and kept in Activity memory only; they are not intentionally written to disk or logged. Force-stopping the app clears the in-memory session and requires re-import. Logout clears the session reference.

## Build

Pushes to `main` and manual workflow dispatch run the Android debug build. The resulting `app-debug.apk` is uploaded as the `SessionGram-debug-apk` workflow artifact for 14 days.

## Next milestones

1. Verify CI build and fix any Android/Python packaging issues.
2. Test Telethon and Pyrogram separately on a physical Android device with test-owned sessions.
3. Add media transfer, message pagination, and refresh/update handling.
4. Add contacts, search, profile, and multi-account support.
5. Add optional encrypted local session storage only with explicit user-controlled enablement and delete/logout controls.
