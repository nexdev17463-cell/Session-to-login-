"""Local-only Telegram session compatibility proof of concept.

Never print or persist session strings, API hashes, or authorization keys.
"""
import asyncio
import json


def _safe_error(exc):
    name = type(exc).__name__
    known = {
        "AuthKeyUnregisteredError": "This session is no longer authorized.",
        "SessionRevokedError": "Telegram has revoked this session.",
        "UserDeactivatedBanError": "This Telegram account is deactivated.",
        "PhoneNumberBannedError": "Telegram rejected this account.",
        "ApiIdInvalidError": "The API ID/API hash pair was rejected.",
        "FloodWait": "Telegram requested a temporary wait. Try again later.",
    }
    return known.get(name, "Could not connect. Check the session format, API credentials, network, and library compatibility.")


async def _telethon_connect(api_id, api_hash, session_string):
    from telethon import TelegramClient
    from telethon.sessions import StringSession

    client = TelegramClient(StringSession(session_string), api_id, api_hash)
    try:
        await client.connect()
        if not await client.is_user_authorized():
            raise ValueError("Session is not authorized")
        me = await client.get_me()
        return {
            "ok": True,
            "library": "Telethon",
            "id": me.id,
            "name": " ".join(x for x in [me.first_name, me.last_name] if x) or "Telegram account",
            "username": me.username or "",
            "is_bot": bool(getattr(me, "bot", False)),
        }
    finally:
        if client.is_connected():
            await client.disconnect()


async def _pyrogram_connect(api_id, api_hash, session_string):
    from pyrogram import Client

    client = Client(
        "sessiongram-memory",
        api_id=api_id,
        api_hash=api_hash,
        session_string=session_string,
        in_memory=True,
        no_updates=True,
    )
    try:
        await client.start()
        me = await client.get_me()
        return {
            "ok": True,
            "library": "Pyrogram",
            "id": me.id,
            "name": " ".join(x for x in [me.first_name, me.last_name] if x) or "Telegram account",
            "username": me.username or "",
            "is_bot": bool(me.is_bot),
        }
    finally:
        if client.is_connected:
            await client.stop()


def connect_session(library, api_id_text, api_hash, session_string):
    """Called from Kotlin on a worker thread. Returns a JSON string."""
    try:
        api_id = int(api_id_text.strip())
        if api_id <= 0 or not api_hash.strip() or not session_string.strip():
            raise ValueError("Missing or invalid input")
        if library == "Telethon":
            result = asyncio.run(_telethon_connect(api_id, api_hash.strip(), session_string.strip()))
        elif library == "Pyrogram":
            result = asyncio.run(_pyrogram_connect(api_id, api_hash.strip(), session_string.strip()))
        else:
            raise ValueError("Unsupported session type")
        return json.dumps(result)
    except Exception as exc:
        return json.dumps({"ok": False, "error": _safe_error(exc)})
