"""On-device Telegram client bridge.

Session strings are credentials. This module never logs or persists them.
Only use sessions belonging to the device owner or accounts they are authorized to manage.
"""
import asyncio
import json
from datetime import datetime, timezone


def _safe_error(exc):
    name = type(exc).__name__
    known = {
        "AuthKeyUnregisteredError": "This session is no longer authorized.",
        "SessionRevokedError": "Telegram has revoked this session.",
        "UserDeactivatedBanError": "This Telegram account is deactivated.",
        "PhoneNumberBannedError": "Telegram rejected this account.",
        "ApiIdInvalidError": "The API ID/API hash pair was rejected.",
        "FloodWait": "Telegram requested a temporary wait. Try again later.",
        "ValueError": "The supplied session or input is invalid.",
    }
    return known.get(name, "Telegram request failed. Check connectivity and try again.")


def _clean(value):
    return str(value or "").replace("\\x00", "").strip()


def _message_text(message):
    text = getattr(message, "message", None)
    if text is None:
        text = getattr(message, "text", None) or getattr(message, "caption", None)
    if text:
        return str(text)
    if getattr(message, "media", None) is not None or getattr(message, "photo", None) is not None:
        return "[Media]"
    if getattr(message, "document", None) is not None:
        return "[Document]"
    return ""


async def _telethon_client(api_id, api_hash, session_string):
    from telethon import TelegramClient
    from telethon.sessions import StringSession
    client = TelegramClient(StringSession(session_string), api_id, api_hash)
    await client.connect()
    if not await client.is_user_authorized():
        await client.disconnect()
        raise ValueError("Session is not authorized")
    return client


async def _pyrogram_client(api_id, api_hash, session_string):
    from pyrogram import Client
    client = Client(
        "sessiongram-memory",
        api_id=api_id,
        api_hash=api_hash,
        session_string=session_string,
        in_memory=True,
        no_updates=True,
    )
    await client.start()
    return client


async def _connect(library, api_id, api_hash, session_string):
    if library == "Telethon":
        client = await _telethon_client(api_id, api_hash, session_string)
        try:
            me = await client.get_me()
            return {
                "ok": True, "library": "Telethon", "id": me.id,
                "name": " ".join(x for x in [me.first_name, me.last_name] if x) or "Telegram account",
                "username": me.username or "", "is_bot": bool(getattr(me, "bot", False)),
            }
        finally:
            await client.disconnect()
    if library == "Pyrogram":
        client = await _pyrogram_client(api_id, api_hash, session_string)
        try:
            me = await client.get_me()
            return {
                "ok": True, "library": "Pyrogram", "id": me.id,
                "name": " ".join(x for x in [me.first_name, me.last_name] if x) or "Telegram account",
                "username": me.username or "", "is_bot": bool(me.is_bot),
            }
        finally:
            await client.stop()
    raise ValueError("Unsupported session type")


async def _dialogs(library, api_id, api_hash, session_string, limit):
    rows = []
    if library == "Telethon":
        from telethon import utils
        client = await _telethon_client(api_id, api_hash, session_string)
        try:
            async for dialog in client.iter_dialogs(limit=limit):
                entity = dialog.entity
                rows.append({
                    "peer": str(utils.get_peer_id(entity)),
                    "title": _clean(dialog.name) or "Unknown chat",
                    "username": _clean(getattr(entity, "username", "")),
                    "unread": int(dialog.unread_count or 0),
                    "kind": "channel" if getattr(entity, "broadcast", False) else ("group" if getattr(entity, "megagroup", False) or getattr(entity, "title", None) else "private"),
                    "muted": bool(getattr(dialog, "is_muted", False)),
                })
        finally:
            await client.disconnect()
        return rows

    if library == "Pyrogram":
        client = await _pyrogram_client(api_id, api_hash, session_string)
        try:
            async for dialog in client.get_dialogs(limit=limit):
                chat = dialog.chat
                kind = str(getattr(chat, "type", "private")).split(".")[-1].lower()
                rows.append({
                    "peer": str(chat.id),
                    "title": _clean(chat.title or " ".join(x for x in [chat.first_name, chat.last_name] if x) or chat.username) or "Unknown chat",
                    "username": _clean(chat.username or ""),
                    "unread": int(dialog.unread_messages_count or 0),
                    "kind": kind,
                    "muted": False,
                })
        finally:
            await client.stop()
        return rows
    raise ValueError("Unsupported session type")


async def _history(library, api_id, api_hash, session_string, peer, limit):
    rows = []
    if library == "Telethon":
        client = await _telethon_client(api_id, api_hash, session_string)
        try:
            messages = await client.get_messages(int(peer), limit=limit)
            for msg in reversed(messages):
                sender = await msg.get_sender() if msg.sender_id else None
                sender_name = "You" if msg.out else _clean(
                    " ".join(x for x in [getattr(sender, "first_name", None), getattr(sender, "last_name", None)] if x)
                    or getattr(sender, "title", None) or "Telegram user"
                )
                rows.append({
                    "id": int(msg.id), "text": _message_text(msg),
                    "out": bool(msg.out), "sender": sender_name,
                    "date": msg.date.astimezone(timezone.utc).isoformat() if msg.date else "",
                })
        finally:
            await client.disconnect()
        return rows

    if library == "Pyrogram":
        client = await _pyrogram_client(api_id, api_hash, session_string)
        try:
            async for msg in client.get_chat_history(int(peer), limit=limit):
                sender = msg.from_user
                sender_name = "You" if msg.outgoing else _clean(
                    " ".join(x for x in [getattr(sender, "first_name", None), getattr(sender, "last_name", None)] if x)
                    or getattr(getattr(msg, "sender_chat", None), "title", None) or "Telegram user"
                )
                rows.append({
                    "id": int(msg.id), "text": _message_text(msg),
                    "out": bool(msg.outgoing), "sender": sender_name,
                    "date": msg.date.astimezone(timezone.utc).isoformat() if msg.date else "",
                })
        finally:
            await client.stop()
        return list(reversed(rows))
    raise ValueError("Unsupported session type")


async def _send(library, api_id, api_hash, session_string, peer, text):
    if not text.strip():
        raise ValueError("Message cannot be empty")
    if library == "Telethon":
        client = await _telethon_client(api_id, api_hash, session_string)
        try:
            msg = await client.send_message(int(peer), text)
            return {"ok": True, "id": int(msg.id)}
        finally:
            await client.disconnect()
    if library == "Pyrogram":
        client = await _pyrogram_client(api_id, api_hash, session_string)
        try:
            msg = await client.send_message(int(peer), text)
            return {"ok": True, "id": int(msg.id)}
        finally:
            await client.stop()
    raise ValueError("Unsupported session type")


def _run(operation, library, api_id_text, api_hash, session_string, *args):
    try:
        api_id = int(_clean(api_id_text))
        api_hash = _clean(api_hash)
        session_string = _clean(session_string)
        if api_id <= 0 or not api_hash or not session_string:
            raise ValueError("Missing API ID, API hash, or session")
        if library not in ("Telethon", "Pyrogram"):
            raise ValueError("Unsupported session type")
        if operation == "connect":
            result = asyncio.run(_connect(library, api_id, api_hash, session_string))
        elif operation == "dialogs":
            result = {"ok": True, "items": asyncio.run(_dialogs(library, api_id, api_hash, session_string, int(args[0])))}
        elif operation == "history":
            result = {"ok": True, "items": asyncio.run(_history(library, api_id, api_hash, session_string, args[0], int(args[1])))}
        elif operation == "send":
            result = asyncio.run(_send(library, api_id, api_hash, session_string, args[0], args[1]))
        else:
            raise ValueError("Unknown operation")
        return json.dumps(result, ensure_ascii=False)
    except Exception as exc:
        return json.dumps({"ok": False, "error": _safe_error(exc)}, ensure_ascii=False)


def connect_session(library, api_id_text, api_hash, session_string):
    return _run("connect", library, api_id_text, api_hash, session_string)


def get_dialogs(library, api_id_text, api_hash, session_string, limit=60):
    return _run("dialogs", library, api_id_text, api_hash, session_string, limit)


def get_history(library, api_id_text, api_hash, session_string, peer, limit=40):
    return _run("history", library, api_id_text, api_hash, session_string, peer, limit)


def send_message(library, api_id_text, api_hash, session_string, peer, message):
    return _run("send", library, api_id_text, api_hash, session_string, peer, message)
