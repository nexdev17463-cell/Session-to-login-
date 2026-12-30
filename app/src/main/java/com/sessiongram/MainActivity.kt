package com.sessiongram

import android.app.Activity
import android.graphics.Typeface
import android.os.Bundle
import android.view.ViewGroup
import android.widget.*
import com.chaquo.python.Python
import com.chaquo.python.android.AndroidPlatform
import org.json.JSONObject

class MainActivity : Activity() {
    private lateinit var library: Spinner
    private lateinit var apiId: EditText
    private lateinit var apiHash: EditText
    private lateinit var session: EditText
    private lateinit var connectButton: Button
    private lateinit var status: TextView
    private lateinit var account: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Python.isStarted()) Python.start(AndroidPlatform(this))
        buildScreen()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 36, 28, 24)
            setBackgroundColor(0xFFF5F7FB.toInt())
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        scroll.addView(content)

        content.addView(TextView(this).apply {
            text = "SessionGram"
            textSize = 30f
            setTextColor(0xFF17243A.toInt())
            typeface = Typeface.DEFAULT_BOLD
        })
        content.addView(TextView(this).apply {
            text = "Import your own Telethon or Pyrogram session"
            textSize = 15f
            setTextColor(0xFF53627A.toInt())
            setPadding(0, 6, 0, 22)
        })

        content.addView(label("Session format"))
        library = Spinner(this).apply {
            adapter = ArrayAdapter(this@MainActivity, android.R.layout.simple_spinner_dropdown_item, listOf("Telethon", "Pyrogram"))
        }
        content.addView(library, matchWrap())

        content.addView(label("Telegram API ID"))
        apiId = field("Enter API ID", false)
        content.addView(apiId, matchWrap())

        content.addView(label("Telegram API Hash"))
        apiHash = field("Enter API Hash", true)
        content.addView(apiHash, matchWrap())

        content.addView(label("String Session"))
        session = field("Paste your own session string", true).apply {
            minLines = 4
            maxLines = 6
        }
        content.addView(session, matchWrap())

        content.addView(TextView(this).apply {
            text = "Security: A session string can grant full access to its Telegram account. Use only your own session. This prototype keeps inputs in memory and does not upload or save them."
            textSize = 12f
            setTextColor(0xFF8B4A16.toInt())
            setPadding(0, 14, 0, 18)
        })

        connectButton = Button(this).apply {
            text = "Connect and verify session"
            setOnClickListener { connect() }
        }
        content.addView(connectButton, matchWrap())

        status = TextView(this).apply {
            textSize = 14f
            setTextColor(0xFF34445C.toInt())
            setPadding(0, 16, 0, 8)
        }
        content.addView(status)

        account = TextView(this).apply {
            textSize = 16f
            setTextColor(0xFF17243A.toInt())
            setPadding(0, 8, 0, 12)
        }
        content.addView(account)

        root.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
    }

    private fun label(value: String) = TextView(this).apply {
        text = value
        textSize = 14f
        typeface = Typeface.DEFAULT_BOLD
        setTextColor(0xFF24344D.toInt())
        setPadding(0, 12, 0, 5)
    }

    private fun field(hintText: String, secret: Boolean) = EditText(this).apply {
        hint = hintText
        textSize = 14f
        setSingleLine(!hintText.contains("Paste"))
        inputType = if (secret) 0x00000081 else 0x00000002
        setTextColor(0xFF17243A.toInt())
        setPadding(14, 10, 14, 10)
        setBackgroundColor(0xFFFFFFFF.toInt())
    }

    private fun matchWrap() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
        bottomMargin = 8
    }

    private fun connect() {
        val selectedLibrary = library.selectedItem.toString()
        val id = apiId.text.toString().trim()
        val hash = apiHash.text.toString()
        val sessionValue = session.text.toString()

        if (id.isBlank() || hash.isBlank() || sessionValue.isBlank()) {
            status.text = "Enter API ID, API Hash, and String Session."
            return
        }

        connectButton.isEnabled = false
        status.text = "Connecting securely…"
        account.text = ""

        Thread {
            val response = try {
                Python.getInstance().getModule("session_bridge")
                    .callAttr("connect_session", selectedLibrary, id, hash, sessionValue).toString()
            } catch (_: Exception) {
                """{"ok":false,"error":"The embedded Python runtime could not start the session check."}"""
            }

            runOnUiThread {
                connectButton.isEnabled = true
                val result = JSONObject(response)
                if (result.optBoolean("ok")) {
                    status.text = "Session verified successfully."
                    val username = result.optString("username").takeIf { it.isNotBlank() }?.let { "@$it" } ?: "No username"
                    account.text = "${result.optString("name")}\n$username\nID: ${result.optLong("id")}\n${result.optString("library")}"
                    session.text.clear()
                } else {
                    status.text = result.optString("error", "Connection failed.")
                }
            }
        }.start()
    }
}
