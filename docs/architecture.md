# SessionGram architecture

## Decision

Use a native Android UI (Kotlin) with an embedded Python runtime (Chaquopy) for the first compatibility proof-of-concept. Each library receives only its own session-string format:

- Telethon: `TelegramClient(StringSession(value), api_id, api_hash)`
- Pyrogram: `Client(..., session_string=value, in_memory=True)`

The app does not convert one format into the other. They are library-specific serialized authorization state.

## Why not import directly into TDLib?

A Telethon/Pyrogram string is not a generic Telegram login credential format. TDLib has its own authorization/session storage. A conversion would require a separately proven, supported migration path; this project will not pretend a string can be pasted into TDLib unchanged.

## Proof-of-concept scope

The first milestone connects using the selected library and retrieves only the current account profile. It does not yet implement dialogs, message history, sending, media, notifications, or a complete Telegram UI.

## Credential handling

- Session string and API hash are accepted in-memory only.
- No network relay or backend receives credentials.
- Never print credentials or include them in exception text.
- No SharedPreferences, files, analytics, crash-report payloads, or GitHub Actions secrets are used for user sessions.
- The session field is cleared after a successful profile lookup.
- A future persistent-session feature must use Android Keystore-backed encryption and provide explicit logout / revoke guidance.

## Build constraints

Chaquopy 17.2 supports Android Gradle Plugin 7.3–9.5 and requires minSdk 24. The initial target is arm64-v8a plus x86_64, with Python 3.12. Package-wheel availability and runtime compatibility must be confirmed by CI and device testing before claiming support.

## Known risks

- Pyrogram is an older project; its current compatibility with the selected Python/Android runtime must be tested.
- Optional native accelerators such as TgCrypto/cryptg are deliberately not included in this first build.
- A successful APK build does not prove Telegram authentication works on a physical device.
- Telegram may revoke a session or reject connections for account/security reasons.
