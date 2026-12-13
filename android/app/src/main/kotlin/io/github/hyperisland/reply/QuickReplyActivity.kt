package io.github.hyperisland.reply

import android.app.Activity
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Small reply box opened by a notification's Reply button inside the island. The island window
 * can't take keyboard focus, so it hands the reply action here: a replyField at the top of the screen
 * with the keyboard already open. Sending fills the app's RemoteInput and fires its reply intent,
 * exactly like replying from the notification shade.
 */
class QuickReplyActivity : Activity() {

    private lateinit var replyField: EditText
    private var replyIntent: PendingIntent? = null
    private var remoteInputs: Array<RemoteInput> = emptyArray()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        replyIntent = parcelable(EXTRA_REPLY_INTENT)
        remoteInputs = parcelableArray(EXTRA_REMOTE_INPUTS)
        val input = remoteInputs.firstOrNull { it.allowFreeFormInput }
        if (replyIntent == null || input == null) {
            finish()
            return
        }
        window.setGravity(Gravity.TOP)
        window.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        window.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE,
        )
        setContentView(buildContent(input))
        replyField.requestFocus()
    }

    private fun buildContent(input: RemoteInput): LinearLayout {
        fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)
        val title = intent.getCharSequenceExtra(EXTRA_TITLE)
        replyField = EditText(this).apply {
            hint = input.label ?: "Reply"
            setTextColor(Color.WHITE)
            setHintTextColor(0x99FFFFFF.toInt())
            background = null
            maxLines = 4
            imeOptions = EditorInfo.IME_ACTION_SEND
            inputType = EditorInfo.TYPE_CLASS_TEXT or EditorInfo.TYPE_TEXT_FLAG_CAP_SENTENCES or
                EditorInfo.TYPE_TEXT_FLAG_MULTI_LINE
            setOnEditorActionListener { _, actionId, event ->
                if (actionId == EditorInfo.IME_ACTION_SEND ||
                    (event?.keyCode == KeyEvent.KEYCODE_ENTER && event.action == KeyEvent.ACTION_DOWN)
                ) { send(); true } else false
            }
        }
        val sendButton = TextView(this).apply {
            text = "Send"
            setTextColor(0xFF0A84FF.toInt())
            textSize = 16f
            setPadding(dp(12f).toInt(), dp(8f).toInt(), dp(4f).toInt(), dp(8f).toInt())
            setOnClickListener { send() }
        }
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(replyField, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            addView(sendButton)
        }
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dp(16f).toInt()
            setPadding(pad, dp(12f).toInt(), pad, dp(8f).toInt())
            background = GradientDrawable().apply {
                setColor(Color.BLACK)
                cornerRadius = dp(28f)
            }
            if (!title.isNullOrBlank()) {
                addView(TextView(this@QuickReplyActivity).apply {
                    text = title
                    setTextColor(0xCCFFFFFF.toInt())
                    textSize = 13f
                    maxLines = 1
                })
            }
            addView(row)
            layoutParams = ViewGroup.MarginLayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT,
            )
        }.also { card ->
            val margin = dp(10f).toInt()
            card.post {
                (card.layoutParams as? ViewGroup.MarginLayoutParams)?.let {
                    it.setMargins(margin, dp(36f).toInt(), margin, 0)
                    card.layoutParams = it
                }
            }
        }
    }

    private fun send() {
        val text = replyField.text?.toString()?.trim().orEmpty()
        val pending = replyIntent
        if (text.isEmpty() || pending == null) return
        val results = Bundle()
        remoteInputs.forEach { if (it.allowFreeFormInput) results.putCharSequence(it.resultKey, text) }
        val fill = Intent().addFlags(Intent.FLAG_RECEIVER_FOREGROUND)
        RemoteInput.addResultsToIntent(remoteInputs, fill, results)
        runCatching { pending.send(this, 0, fill) }
        (getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager)
            ?.hideSoftInputFromWindow(replyField.windowToken, 0)
        finish()
    }

    @Suppress("DEPRECATION")
    private inline fun <reified T : android.os.Parcelable> parcelable(key: String): T? =
        if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(key, T::class.java)
        else intent.getParcelableExtra(key)

    @Suppress("DEPRECATION")
    private fun parcelableArray(key: String): Array<RemoteInput> {
        val raw = if (Build.VERSION.SDK_INT >= 33) {
            intent.getParcelableArrayExtra(key, RemoteInput::class.java)
        } else intent.getParcelableArrayExtra(key)
        return raw?.filterIsInstance<RemoteInput>()?.toTypedArray() ?: emptyArray()
    }

    companion object {
        const val EXTRA_REPLY_INTENT = "io.github.hyperisland.reply.INTENT"
        const val EXTRA_REMOTE_INPUTS = "io.github.hyperisland.reply.INPUTS"
        const val EXTRA_TITLE = "io.github.hyperisland.reply.TITLE"
        const val COMPONENT = "io.github.hyperisland.reply.QuickReplyActivity"
    }
}
