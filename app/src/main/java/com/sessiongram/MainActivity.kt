package com.sessiongram

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.*
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {
    private var libraryName = "Telethon"
    private var apiIdValue = ""
    private var apiHashValue = ""
    private var sessionSecret = ""
    private var currentPeer = ""
    private var currentTitle = ""
    private lateinit var root: LinearLayout
    private lateinit var status: TextView
    private lateinit var apiId: EditText
    private lateinit var apiHash: EditText
    private lateinit var session: EditText
    private lateinit var library: Spinner
    private lateinit var connectButton: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Python.isStarted()) Python.start(AndroidPlatform(this))
        buildLogin()
    }

    override fun onDestroy() {
        sessionSecret = ""
        super.onDestroy()
    }

    private fun newRoot() {
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(BG)
        }
    }

    private fun buildLogin() {
        newRoot()
        val scroll = ScrollView(this)
        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(34), dp(24), dp(24))
        }
        scroll.addView(form)
        form.addView(TextView(this).apply {
            text = "SessionGram"
            textSize = 32f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(INK)
        })
        form.addView(TextView(this).apply {
            text = "Your Telegram, in one place."
            textSize = 15f
            setTextColor(MUTED)
            setPadding(0, dp(4), 0, dp(24))
        })
        form.addView(label("SESSION TYPE"))
        library = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("Telethon", "Pyrogram"))
        }
        form.addView(library, matchWrap())
        form.addView(label("API ID"))
        apiId = field("Telegram API ID", false)
        form.addView(apiId, matchWrap())
        form.addView(label("API HASH"))
        apiHash = field("Telegram API Hash", true)
        form.addView(apiHash, matchWrap())
        form.addView(label("STRING SESSION"))
        session = field("Paste your own session string", true).apply {
            minLines = 4
            maxLines = 7
            gravity = Gravity.TOP
        }
        form.addView(session, matchWrap())
        form.addView(TextView(this).apply {
            text = "A session is a full account credential. It stays in app memory only and is never uploaded to a SessionGram server. Use only your own authorized account."
            textSize = 12f
            setTextColor(0xFF98601D.toInt())
            setPadding(0, dp(12), 0, dp(18))
        })
        connectButton = Button(this).apply {
            text = "Connect Telegram"
            isAllCaps = false
            setOnClickListener { connect() }
        }
        form.addView(connectButton, matchWrap())
        status = TextView(this).apply {
            textSize = 13f
            setTextColor(MUTED)
            setPadding(0, dp(12), 0, 0)
        }
        form.addView(status)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun shell(title: String, back: (() -> Unit)? = null) {
        newRoot()
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setBackgroundColor(WHITE)
        }
        if (back != null) bar.addView(Button(this).apply {
            text = "‹"
            textSize = 25f
            isAllCaps = false
            setOnClickListener { back() }
        }, LinearLayout.LayoutParams(dp(48), dp(48)))
        bar.addView(TextView(this).apply {
            text = title
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(INK)
            maxLines = 1
        }, LinearLayout.LayoutParams(0, -2, 1f))
        bar.addView(Button(this).apply {
            text = "Logout"
            isAllCaps = false
            setOnClickListener { logout() }
        })
        root.addView(bar)
        status = TextView(this).apply {
            textSize = 12f
            setTextColor(MUTED)
            setPadding(dp(16), dp(6), dp(16), dp(6))
        }
        root.addView(status)
    }

    private fun connect() {
        val selected = library.selectedItem.toString()
        val id = apiId.text.toString().trim()
        val hash = apiHash.text.toString().trim()
        val secret = session.text.toString().trim()
        if (id.isBlank() || hash.isBlank() || secret.isBlank()) {
            status.text = "Enter API ID, API Hash, and your String Session."
            return
        }
        connectButton.isEnabled = false
        status.text = "Connecting to Telegram…"
        worker({
            Python.getInstance().getModule("session_bridge")
                .callAttr("connect_session", selected, id, hash, secret).toString()
        }) { raw ->
            connectButton.isEnabled = true
            val result = parse(raw)
            if (result.optBoolean("ok")) {
                libraryName = selected
                apiIdValue = id
                apiHashValue = hash
                sessionSecret = secret
                session.setText("")
                showDialogs()
            } else status.text = result.optString("error", "Connection failed.")
        }
    }

    private fun showDialogs() {
        shell("Chats")
        status.text = "Loading conversations…"
        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(10), dp(4), dp(10), dp(16))
        }
        scroll.addView(list)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        worker({
            Python.getInstance().getModule("session_bridge")
                .callAttr("get_dialogs", libraryName, apiIdValue, apiHashValue, sessionSecret, 60).toString()
        }) { raw ->
            val result = parse(raw)
            if (!result.optBoolean("ok")) {
                status.text = result.optString("error", "Could not load chats.")
                return@worker
            }
            val rows = result.optJSONArray("items") ?: JSONArray()
            status.text = rows.length().toString() + " conversations"
            if (rows.length() == 0) list.addView(emptyText("No conversations found."))
            for (i in 0 until rows.length()) {
                val item = rows.getJSONObject(i)
                val peer = item.optString("peer")
                val title = item.optString("title", "Telegram chat")
                val username = item.optString("username")
                val unread = item.optInt("unread")
                val detail = item.optString("kind", "chat") +
                    (if (username.isNotBlank()) " · @$username" else "") +
                    (if (unread > 0) " · $unread unread" else "")
                list.addView(chatRow(title, detail) { openChat(peer, title) })
                list.addView(View(this).apply { setBackgroundColor(DIVIDER) }, LinearLayout.LayoutParams(-1, dp(1)))
            }
        }
    }

    private fun openChat(peer: String, title: String) {
        currentPeer = peer
        currentTitle = title
        shell(title) { showDialogs() }
        val scroll = ScrollView(this)
        val messages = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(8), dp(12), dp(12))
        }
        scroll.addView(messages)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(8))
            setBackgroundColor(WHITE)
        }
        val input = EditText(this).apply {
            hint = "Message"
            textSize = 15f
            minLines = 1
            maxLines = 4
            setPadding(dp(12), dp(8), dp(12), dp(8))
            setBackgroundColor(BG)
        }
        composer.addView(input, LinearLayout.LayoutParams(0, -2, 1f))
        val send = Button(this).apply { text = "Send"; isAllCaps = false }
        composer.addView(send)
        root.addView(composer)
        send.setOnClickListener {
            val body = input.text.toString().trim()
            if (body.isEmpty()) return@setOnClickListener
            send.isEnabled = false
            status.text = "Sending…"
            worker({
                Python.getInstance().getModule("session_bridge")
                    .callAttr("send_message", libraryName, apiIdValue, apiHashValue, sessionSecret, peer, body).toString()
            }) { raw ->
                send.isEnabled = true
                val result = parse(raw)
                if (result.optBoolean("ok")) {
                    input.setText("")
                    loadHistory(messages, scroll)
                } else status.text = result.optString("error", "Message could not be sent.")
            }
        }
        loadHistory(messages, scroll)
    }

    private fun loadHistory(messages: LinearLayout, scroll: ScrollView) {
        status.text = "Loading messages…"
        worker({
            Python.getInstance().getModule("session_bridge")
                .callAttr("get_history", libraryName, apiIdValue, apiHashValue, sessionSecret, currentPeer, 50).toString()
        }) { raw ->
            val result = parse(raw)
            if (!result.optBoolean("ok")) {
                status.text = result.optString("error", "Could not load messages.")
                return@worker
            }
            messages.removeAllViews()
            val rows = result.optJSONArray("items") ?: JSONArray()
            status.text = currentTitle + " · " + rows.length() + " messages"
            if (rows.length() == 0) messages.addView(emptyText("No messages in this conversation yet."))
            for (i in 0 until rows.length()) {
                val item = rows.getJSONObject(i)
                val outgoing = item.optBoolean("out")
                val bubble = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(12), dp(8), dp(12), dp(8))
                    setBackgroundColor(if (outgoing) 0xFFDCEFE4.toInt() else WHITE)
                }
                if (!outgoing) bubble.addView(TextView(this).apply {
                    text = item.optString("sender")
                    textSize = 11f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(ACCENT)
                })
                bubble.addView(TextView(this).apply {
                    text = item.optString("text").ifBlank { "[Unsupported message type]" }
                    textSize = 15f
                    setTextColor(INK)
                })
                messages.addView(bubble, LinearLayout.LayoutParams(
                    if (outgoing) dp(300) else dp(320), -2
                ).apply {
                    gravity = if (outgoing) Gravity.END else Gravity.START
                    bottomMargin = dp(7)
                })
            }
            scroll.post { scroll.fullScroll(View.FOCUS_DOWN) }
        }
    }

    private fun chatRow(title: String, subtitle: String, action: () -> Unit) =
        LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(13), dp(10), dp(13))
            setOnClickListener { action() }
            addView(TextView(this@MainActivity).apply {
                text = title.take(1).uppercase()
                textSize = 21f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(WHITE)
                setBackgroundColor(ACCENT)
            }, LinearLayout.LayoutParams(dp(48), dp(48)))
            val labels = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), 0, 0, 0)
                addView(TextView(this@MainActivity).apply {
                    text = title; textSize = 16f
                    typeface = Typeface.DEFAULT_BOLD; setTextColor(INK); maxLines = 1
                })
                addView(TextView(this@MainActivity).apply {
                    text = subtitle; textSize = 12f; setTextColor(MUTED); maxLines = 1
                })
            }
            addView(labels, LinearLayout.LayoutParams(0, -2, 1f))
        }

    private fun logout() {
        sessionSecret = ""
        apiIdValue = ""
        apiHashValue = ""
        currentPeer = ""
        buildLogin()
        status.text = "Logged out. Session cleared from app memory."
    }

    private fun worker(task: () -> String, done: (String) -> Unit) {
        Thread {
            val raw = try { task() } catch (_: Exception) {
                """{"ok":false,"error":"The on-device Telegram runtime failed. Reopen the app and try again."}"""
            }
            runOnUiThread { done(raw) }
        }.start()
    }

    private fun parse(raw: String) = try { JSONObject(raw) } catch (_: Exception) {
        JSONObject().put("ok", false).put("error", "Invalid response from Telegram runtime.")
    }

    private fun emptyText(value: String) = TextView(this).apply {
        text = value; textSize = 14f; setTextColor(MUTED)
        setPadding(dp(12), dp(24), dp(12), dp(24))
    }

    private fun label(value: String) = TextView(this).apply {
        text = value; textSize = 11f; typeface = Typeface.DEFAULT_BOLD
        setTextColor(MUTED); setPadding(0, dp(14), 0, dp(6))
    }

    private fun field(hintText: String, secret: Boolean) = EditText(this).apply {
        hint = hintText; textSize = 14f
        setSingleLine(!hintText.contains("Paste"))
        inputType = if (secret) 0x00000081 else 0x00000002
        setTextColor(INK); setPadding(dp(14), dp(11), dp(14), dp(11))
        setBackgroundColor(WHITE)
    }

    private fun matchWrap() = LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) }
    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    companion object {
        private const val BG = 0xFFF2F5F9.toInt()
        private const val WHITE = 0xFFFFFFFF.toInt()
        private const val INK = 0xFF17243A.toInt()
        private const val MUTED = 0xFF64748B.toInt()
        private const val ACCENT = 0xFF2878D0.toInt()
        private const val DIVIDER = 0xFFE3E9F0.toInt()
    }
}
