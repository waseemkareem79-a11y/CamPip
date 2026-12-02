package com.camp.pip

import android.app.Activity
import android.app.AlertDialog
import android.app.PictureInPictureParams
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.util.Rational
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.rtsp.RtspMediaSource
import androidx.media3.ui.PlayerView

/**
 * شبكة 2x2 لكاميرات Dahua عبر RTSP.
 * - زر Home: تتحول الكاميرا المختارة لنافذة PiP عائمة فوق اليوتيوب.
 * - أسهم الريموت: اختيار كاميرا. OK: تكبير/تصغير الكاميرا المختارة.
 * - زر القائمة (☰) أو أرقام 1-4: الإعدادات / اختيار مباشر.
 */
class MainActivity : Activity() {

    private val players = arrayOfNulls<ExoPlayer>(4)
    private val views = arrayOfNulls<PlayerView>(4)
    private val cells = arrayOfNulls<FrameLayout>(4)
    private val labels = arrayOfNulls<TextView>(4)
    private lateinit var rows: Array<LinearLayout>

    private var selected = 0
    private var single = false      // عرض كاميرا وحدة بالشاشة الكاملة
    private var inPip = false

    private val prefs by lazy { getSharedPreferences("cfg", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        buildUi()
        if (prefs.getString("pass", null) == null) showSettings()
    }

    // ---------- واجهة ----------
    private fun buildUi() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.BLACK)
        }
        rows = Array(2) {
            LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
                )
            }
        }
        for (i in 0..3) {
            val pv = PlayerView(this).apply {
                useController = false
                setKeepContentOnPlayerReset(true)
                isFocusable = false
            }
            val label = TextView(this).apply {
                text = "كاميرا ${i + 1}"
                setTextColor(Color.WHITE)
                setBackgroundColor(0x88000000.toInt())
                setPadding(16, 4, 16, 4)
                textSize = 16f
            }
            val cell = FrameLayout(this).apply {
                setPadding(4, 4, 4, 4)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                addView(pv, FrameLayout.LayoutParams(-1, -1))
                addView(label, FrameLayout.LayoutParams(-2, -2, Gravity.TOP or Gravity.START))
            }
            views[i] = pv
            labels[i] = label
            cells[i] = cell
            rows[i / 2].addView(cell)
        }
        rows.forEach { root.addView(it) }
        setContentView(root)
        refreshLayout()
    }

    private fun refreshLayout() {
        val showOnly = inPip || single
        for (i in 0..3) {
            cells[i]!!.visibility = if (!showOnly || i == selected) View.VISIBLE else View.GONE
            cells[i]!!.setBackgroundColor(
                if (!showOnly && i == selected) Color.parseColor("#2196F3") else Color.BLACK
            )
        }
        for (r in 0..1) {
            val any = (0..1).any { cells[r * 2 + it]!!.visibility == View.VISIBLE }
            rows[r].visibility = if (any) View.VISIBLE else View.GONE
        }
        // وفّر البث: وقّف الكاميرات المخفية
        for (i in 0..3) {
            players[i]?.playWhenReady = cells[i]!!.visibility == View.VISIBLE
        }
    }

    // ---------- تشغيل ----------
    private fun rtspUrl(channel: Int, subtype: Int): String {
        val ip = prefs.getString("ip", "192.168.0.129")!!
        val user = Uri.encode(prefs.getString("user", "viewer")!!)
        val pass = Uri.encode(prefs.getString("pass", "")!!)
        return "rtsp://$user:$pass@$ip:554/cam/realmonitor?channel=$channel&subtype=$subtype"
    }

    private fun startPlayers() {
        for (i in 0..3) {
            players[i]?.release()
            val p = ExoPlayer.Builder(this).build()
            p.volume = 0f
            // subtype=1 (جودة خفيفة) بالشبكة والـPiP، 0 (جودة عالية) إذا الكاميرا لحالها
            val sub = if (single && !inPip && i == selected) 0 else 1
            val src = RtspMediaSource.Factory()
                .setForceUseRtpTcp(true)
                .createMediaSource(MediaItem.fromUri(rtspUrl(i + 1, sub)))
            p.addListener(object : androidx.media3.common.Player.Listener {
                override fun onPlayerError(e: androidx.media3.common.PlaybackException) {
                    labels[i]?.text = "كاميرا ${i + 1}: ${e.cause?.message ?: e.message}\n" + rtspUrl(i + 1, sub).replace(Regex(":[^:@/]*@"), ":***@") + "\nشكل الباسورد: " + prefs.getString("pass","")!!.map { if (it.isLetter()) 'a' else if (it.isDigit()) '9' else it }.joinToString("") + " (" + prefs.getString("pass","")!!.length + ")"
                    labels[i]?.textSize = 12f
                }
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == androidx.media3.common.Player.STATE_READY) labels[i]?.text = "كاميرا ${i + 1} ✔"
                    if (state == androidx.media3.common.Player.STATE_BUFFERING) labels[i]?.text = "كاميرا ${i + 1}: جاري الاتصال..."
                }
            })
            p.setMediaSource(src)
            p.prepare()
            views[i]!!.player = p
            players[i] = p
        }
        refreshLayout()
    }

    private fun stopPlayers() {
        for (i in 0..3) {
            views[i]?.player = null
            players[i]?.release()
            players[i] = null
        }
    }

    override fun onStart() { super.onStart(); startPlayers() }
    override fun onStop() { super.onStop(); stopPlayers() }

    // ---------- PiP ----------
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!isInPictureInPictureMode) {
            try {
                enterPictureInPictureMode(
                    PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
                )
            } catch (_: Exception) { /* الشاشة ما تدعم PiP */ }
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
        refreshLayout()
    }

    // ---------- ريموت ----------
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_DPAD_LEFT -> if (!single) selected = if (selected % 2 == 1) selected - 1 else selected
            KeyEvent.KEYCODE_DPAD_RIGHT -> if (!single) selected = if (selected % 2 == 0) selected + 1 else selected
            KeyEvent.KEYCODE_DPAD_UP -> if (!single) selected = if (selected >= 2) selected - 2 else selected
            KeyEvent.KEYCODE_DPAD_DOWN -> if (!single) selected = if (selected < 2) selected + 2 else selected
            KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> { event.startTracking(); return true }
            KeyEvent.KEYCODE_BACK -> { enterPip(); return true }
            KeyEvent.KEYCODE_PROG_RED, KeyEvent.KEYCODE_PROG_GREEN -> { enterPip(); return true }
            KeyEvent.KEYCODE_PROG_YELLOW, KeyEvent.KEYCODE_PROG_BLUE -> { showSettings(); return true }
            KeyEvent.KEYCODE_1 -> selected = 0
            KeyEvent.KEYCODE_2 -> selected = 1
            KeyEvent.KEYCODE_3 -> selected = 2
            KeyEvent.KEYCODE_4 -> selected = 3
            KeyEvent.KEYCODE_MENU, KeyEvent.KEYCODE_BOOKMARK, KeyEvent.KEYCODE_INFO -> { showSettings(); return true }
            else -> return super.onKeyDown(keyCode, event)
        }
        refreshLayout()
        return true
    }

    override fun onKeyLongPress(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            showSettings(); return true
        }
        return super.onKeyLongPress(keyCode, event)
    }

    override fun onKeyUp(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            if (event.isTracking && !event.isCanceled) { single = !single; startPlayers() }
            return true
        }
        return super.onKeyUp(keyCode, event)
    }

    private fun enterPip() {
        try {
            enterPictureInPictureMode(
                PictureInPictureParams.Builder().setAspectRatio(Rational(16, 9)).build()
            )
        } catch (_: Exception) {
            finish() // الشاشة ما تدعم PiP: اطلع من التطبيق
        }
    }

    // ---------- إعدادات ----------
    private fun showSettings() {
        fun field(hint: String, value: String, pw: Boolean = false) = EditText(this).apply {
            this.hint = hint
            setText(value)
            inputType = if (pw) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            else InputType.TYPE_CLASS_TEXT
        }
        val ip = field("عنوان الـ DVR", prefs.getString("ip", "192.168.0.129")!!)
        val user = field("اسم المستخدم", prefs.getString("user", "viewer")!!)
        val pass = field("الباسورد", prefs.getString("pass", "")!!, true)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 0)
            addView(ip); addView(user); addView(pass)
        }
        AlertDialog.Builder(this)
            .setTitle("إعدادات الكاميرات")
            .setView(box)
            .setPositiveButton("حفظ") { _, _ ->
                prefs.edit()
                    .putString("ip", ip.text.toString().trim())
                    .putString("user", user.text.toString().trim())
                    .putString("pass", pass.text.toString())
                    .apply()
                startPlayers()
            }
            .setNegativeButton("إلغاء", null)
            .show()
    }
}
