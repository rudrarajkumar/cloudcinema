package com.lagradost.cloudstream3.ui.player

import android.app.AlertDialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.view.isVisible
import com.google.android.material.button.MaterialButton
import com.google.android.material.switchmaterial.SwitchMaterial
import com.lagradost.cloudstream3.databinding.PlayerCustomLayoutBinding
import kotlin.math.abs
import kotlin.math.roundToInt

enum class CinemaGlassMode(val id: String, val label: String) {
    PURE_CLEAR("pure_clear", "Pure Clear"),
    WHITE_FROST("white_frost", "White Frost"),
    DARK_GLASS("dark_glass", "Dark Glass");

    companion object {
        fun fromId(id: String?): CinemaGlassMode = entries.firstOrNull { it.id == id } ?: PURE_CLEAR
    }
}

data class CinemaPlayerPrefs(
    val glassMode: CinemaGlassMode = CinemaGlassMode.PURE_CLEAR,
    val frostPercent: Int = 35,
    val doubleTapCenterPause: Boolean = false,
    val keySeekSec: Int = 5,
    val mouseHoverHud: Boolean = true,
    val mouseWheelVolume: Boolean = true
)

object CloudCinemaPrefs {
    private const val PREF_FILE = "cloudcinema_player_prefs"

    fun load(context: Context): CinemaPlayerPrefs {
        val sp = context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE)
        return CinemaPlayerPrefs(
            glassMode = CinemaGlassMode.fromId(sp.getString("glass_mode", CinemaGlassMode.PURE_CLEAR.id)),
            frostPercent = sp.getInt("frost_pct", 35).coerceIn(0, 100),
            doubleTapCenterPause = sp.getBoolean("double_tap_pause", false),
            keySeekSec = sp.getInt("key_seek_sec", 5).coerceIn(5, 30),
            mouseHoverHud = sp.getBoolean("mouse_hover_hud", true),
            mouseWheelVolume = sp.getBoolean("mouse_wheel_vol", true)
        )
    }

    fun save(context: Context, prefs: CinemaPlayerPrefs) {
        context.getSharedPreferences(PREF_FILE, Context.MODE_PRIVATE).edit()
            .putString("glass_mode", prefs.glassMode.id)
            .putInt("frost_pct", prefs.frostPercent.coerceIn(0, 100))
            .putBoolean("double_tap_pause", prefs.doubleTapCenterPause)
            .putInt("key_seek_sec", prefs.keySeekSec.coerceIn(5, 30))
            .putBoolean("mouse_hover_hud", prefs.mouseHoverHud)
            .putBoolean("mouse_wheel_vol", prefs.mouseWheelVolume)
            .apply()
    }

    fun isDoubleTapPauseEnabled(context: Context): Boolean = load(context).doubleTapCenterPause
}

object CloudCinemaPlayerEnhancer {
    private val SPEEDS = listOf(0.5f, 0.75f, 1.0f, 1.25f, 1.5f, 1.75f, 2.0f, 2.5f, 3.0f)
    private const val TOAST_TAG = "cloudcinema_hud_toast"
    private val mainHandler = Handler(Looper.getMainLooper())
    private var hideToastRunnable: Runnable? = null
    private var lastHoverMs = 0L

    private fun dp(context: Context, v: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, context.resources.displayMetrics).roundToInt()

    fun attach(
        context: Context,
        binding: PlayerCustomLayoutBinding,
        isShowingProvider: () -> Boolean,
        isLockedProvider: () -> Boolean,
        onShowHud: () -> Unit,
        onAutoHide: () -> Unit,
        onVolumeKey: (Int) -> Boolean
    ) {
        applyGlassTheme(context, binding, CloudCinemaPrefs.load(context))

        binding.playerHolder.setOnGenericMotionListener { _, ev ->
            val prefs = CloudCinemaPrefs.load(context)
            when (ev.action) {
                MotionEvent.ACTION_SCROLL -> {
                    if (prefs.mouseWheelVolume && !isLockedProvider()) {
                        val dy = ev.getAxisValue(MotionEvent.AXIS_VSCROLL)
                        if (dy != 0f) {
                            val kc = if (dy > 0f) KeyEvent.KEYCODE_VOLUME_UP else KeyEvent.KEYCODE_VOLUME_DOWN
                            onVolumeKey(kc)
                            return@setOnGenericMotionListener true
                        }
                    }
                    false
                }
                MotionEvent.ACTION_HOVER_MOVE, MotionEvent.ACTION_HOVER_ENTER -> {
                    val isMouse = (ev.source and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE
                    if (isMouse && prefs.mouseHoverHud && !isLockedProvider()) {
                        val now = System.currentTimeMillis()
                        if (now - lastHoverMs > 450L) {
                            lastHoverMs = now
                            if (!isShowingProvider()) onShowHud() else onAutoHide()
                        }
                    }
                    false
                }
                else -> false
            }
        }
    }

    fun showHudToast(context: Context, binding: PlayerCustomLayoutBinding?, message: String) {
        val holder = binding?.playerHolder ?: return
        var tv = holder.findViewWithTag<TextView>(TOAST_TAG)
        if (tv == null) {
            tv = TextView(context).apply {
                tag = TOAST_TAG
                setTextColor(Color.WHITE)
                textSize = 14f
                setPadding(dp(context, 16f), dp(context, 8f), dp(context, 16f), dp(context, 8f))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(context, 18f).toFloat()
                    setColor(0xD60B0F19.toInt())
                    setStroke(dp(context, 1f), 0x55FFFFFF)
                }
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.CENTER_HORIZONTAL
                ).apply { topMargin = dp(context, 62f) }
            }
            holder.addView(tv)
        }
        tv.text = message
        tv.visibility = View.VISIBLE
        tv.alpha = 1f
        hideToastRunnable?.let { mainHandler.removeCallbacks(it) }
        val r = Runnable { tv.animate().alpha(0f).setDuration(180L).withEndAction { tv.visibility = View.GONE }.start() }
        hideToastRunnable = r
        mainHandler.postDelayed(r, 900L)
    }

    fun handleCinemaKeyEvent(
        context: Context,
        event: KeyEvent,
        isLocked: Boolean,
        binding: PlayerCustomLayoutBinding?,
        player: IPlayer,
        onVolumeKey: (Int) -> Boolean,
        onCycleAspect: () -> Unit,
        onSetSpeed: (Float) -> Unit,
        onToggleHud: () -> Unit,
        onOpenSettings: () -> Unit
    ): Boolean {
        val kc = event.keyCode
        val drawerOpen = binding?.playerEpisodeOverlay?.isVisible == true
        val handled = when (kc) {
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_K, KeyEvent.KEYCODE_J, KeyEvent.KEYCODE_L,
            KeyEvent.KEYCODE_F, KeyEvent.KEYCODE_G,
            KeyEvent.KEYCODE_LEFT_BRACKET, KeyEvent.KEYCODE_RIGHT_BRACKET,
            KeyEvent.KEYCODE_COMMA, KeyEvent.KEYCODE_PERIOD,
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT,
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> !drawerOpen
            else -> false
        }
        if (!handled) return false
        if (event.action == KeyEvent.ACTION_UP) return true
        if (event.action != KeyEvent.ACTION_DOWN) return false
        if (isLocked && kc != KeyEvent.KEYCODE_G) return true

        val prefs = CloudCinemaPrefs.load(context)
        val repeat = event.repeatCount > 0
        when (kc) {
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_K -> if (!repeat) {
                player.handleEvent(CSPlayerEvent.PlayPauseToggle)
                showHudToast(context, binding, if (player.getIsPlaying()) "Paused" else "Playing")
            }
            KeyEvent.KEYCODE_DPAD_LEFT -> {
                val sec = if (event.isShiftPressed) 30 else prefs.keySeekSec
                player.seekTime(-sec * 1000L)
                showHudToast(context, binding, "-${sec}s")
            }
            KeyEvent.KEYCODE_DPAD_RIGHT -> {
                val sec = if (event.isShiftPressed) 30 else prefs.keySeekSec
                player.seekTime(sec * 1000L)
                showHudToast(context, binding, "+${sec}s")
            }
            KeyEvent.KEYCODE_J -> {
                player.seekTime(-10_000L)
                showHudToast(context, binding, "-10s")
            }
            KeyEvent.KEYCODE_L -> {
                player.seekTime(10_000L)
                showHudToast(context, binding, "+10s")
            }
            KeyEvent.KEYCODE_DPAD_UP -> onVolumeKey(KeyEvent.KEYCODE_VOLUME_UP)
            KeyEvent.KEYCODE_DPAD_DOWN -> onVolumeKey(KeyEvent.KEYCODE_VOLUME_DOWN)
            KeyEvent.KEYCODE_LEFT_BRACKET, KeyEvent.KEYCODE_COMMA -> if (!repeat) {
                val cur = player.getPlaybackSpeed()
                val idx = (SPEEDS.indices.minByOrNull { abs(SPEEDS[it] - cur) } ?: 2) - 1
                val next = SPEEDS[idx.coerceAtLeast(0)]
                onSetSpeed(next)
                showHudToast(context, binding, "Speed ${next}x")
            }
            KeyEvent.KEYCODE_RIGHT_BRACKET, KeyEvent.KEYCODE_PERIOD -> if (!repeat) {
                val cur = player.getPlaybackSpeed()
                val idx = (SPEEDS.indices.minByOrNull { abs(SPEEDS[it] - cur) } ?: 2) + 1
                val next = SPEEDS[idx.coerceAtMost(SPEEDS.lastIndex)]
                onSetSpeed(next)
                showHudToast(context, binding, "Speed ${next}x")
            }
            KeyEvent.KEYCODE_F -> if (!repeat) onCycleAspect()
            KeyEvent.KEYCODE_G -> if (!repeat) onOpenSettings()
        }
        return true
    }

    fun applyGlassTheme(context: Context, binding: PlayerCustomLayoutBinding, prefs: CinemaPlayerPrefs) {
        val f = prefs.frostPercent.coerceIn(0, 100) / 100f
        val isLight = prefs.glassMode == CinemaGlassMode.WHITE_FROST
        val fgColor = if (isLight) Color.parseColor("#0F172A") else Color.WHITE
        val fgSub = if (isLight) Color.parseColor("#334155") else Color.parseColor("#D9FFFFFF")

        val dockFill: Int
        val pillFill: Int
        val strokeColor: Int
        when (prefs.glassMode) {
            CinemaGlassMode.PURE_CLEAR -> {
                dockFill = Color.argb(((0.04f + 0.16f * f) * 255f).roundToInt(), 255, 255, 255)
                pillFill = Color.argb(((0.06f + 0.16f * f) * 255f).roundToInt(), 255, 255, 255)
                strokeColor = Color.argb(120, 255, 255, 255)
            }
            CinemaGlassMode.WHITE_FROST -> {
                dockFill = Color.argb(((0.56f + 0.34f * f) * 255f).roundToInt(), 248, 250, 252)
                pillFill = Color.argb(((0.52f + 0.36f * f) * 255f).roundToInt(), 255, 255, 255)
                strokeColor = Color.argb(215, 255, 255, 255)
            }
            CinemaGlassMode.DARK_GLASS -> {
                dockFill = Color.argb(((0.44f + 0.44f * f) * 255f).roundToInt(), 11, 15, 25)
                pillFill = Color.argb(((0.40f + 0.42f * f) * 255f).roundToInt(), 14, 18, 28)
                strokeColor = Color.argb(72, 255, 255, 255)
            }
        }

        binding.bottomPlayerBar.background = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(context, 24f).toFloat()
            setColor(dockFill)
            setStroke(dp(context, 1f), strokeColor)
        }
        binding.playerPausePlay.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(pillFill)
            setStroke(dp(context, 1.2f), strokeColor)
        }
        binding.playerPausePlay.imageTintList = ColorStateList.valueOf(fgColor)
        binding.playerGoBack.background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(pillFill)
            setStroke(dp(context, 1f), strokeColor)
        }
        binding.playerGoBack.imageTintList = ColorStateList.valueOf(fgColor)

        binding.shadowOverlay.alpha = when (prefs.glassMode) {
            CinemaGlassMode.WHITE_FROST -> 0.15f
            CinemaGlassMode.PURE_CLEAR -> 0.42f
            CinemaGlassMode.DARK_GLASS -> 0.85f
        }

        val csl = ColorStateList.valueOf(fgColor)
        binding.exoPosition.setTextColor(fgColor)
        binding.exoDuration.setTextColor(fgSub)
        binding.timeLeft.setTextColor(fgSub)
        binding.timeLive.setTextColor(fgColor)
        tintButtonsRecursive(binding.bottomPlayerBar, fgColor, csl)
    }

    private fun tintButtonsRecursive(view: View, fg: Int, csl: ColorStateList) {
        if (view is MaterialButton) {
            view.setTextColor(fg)
            view.iconTint = csl
        } else if (view is ViewGroup) {
            for (i in 0 until view.childCount) tintButtonsRecursive(view.getChildAt(i), fg, csl)
        }
    }

    fun showSettingsDialog(context: Context, binding: PlayerCustomLayoutBinding) {
        var cur = CloudCinemaPrefs.load(context)
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            val pad = dp(context, 20f)
            setPadding(pad, dp(context, 16f), pad, dp(context, 12f))
        }

        fun addLabel(txt: String) = TextView(context).apply {
            text = txt; textSize = 13f; setPadding(0, dp(context, 10f), 0, dp(context, 6f))
        }.also { root.addView(it) }

        addLabel("Liquid Glass HUD Style")
        val modeRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val modeBtns = mutableListOf<Pair<CinemaGlassMode, MaterialButton>>()
        fun refreshModes() {
            modeBtns.forEach { (m, btn) ->
                val sel = cur.glassMode == m
                btn.alpha = if (sel) 1f else 0.55f
                btn.strokeWidth = if (sel) dp(context, 2f) else dp(context, 1f)
            }
        }
        CinemaGlassMode.entries.forEach { mode ->
            val b = MaterialButton(context).apply {
                text = mode.label; textSize = 11.5f; isAllCaps = false
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(context, 4f) }
                setOnClickListener {
                    cur = cur.copy(glassMode = mode)
                    CloudCinemaPrefs.save(context, cur)
                    applyGlassTheme(context, binding, cur)
                    refreshModes()
                }
            }
            modeBtns.add(mode to b); modeRow.addView(b)
        }
        refreshModes(); root.addView(modeRow)

        val frostLabel = addLabel("Glass Frost / Opacity: ${cur.frostPercent}%")
        root.addView(SeekBar(context).apply {
            max = 100; progress = cur.frostPercent
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    if (!fromUser) return
                    cur = cur.copy(frostPercent = p); frostLabel.text = "Glass Frost / Opacity: ${p}%"
                    CloudCinemaPrefs.save(context, cur); applyGlassTheme(context, binding, cur)
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        })

        fun addToggle(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
            root.addView(SwitchMaterial(context).apply {
                text = label; isChecked = checked; textSize = 13f
                setPadding(0, dp(context, 6f), 0, dp(context, 6f))
                setOnCheckedChangeListener { _, isCh -> onChange(isCh) }
            })
        }

        addToggle("Double-tap center screen to Pause/Play", cur.doubleTapCenterPause) { v ->
            cur = cur.copy(doubleTapCenterPause = v); CloudCinemaPrefs.save(context, cur)
        }
        addToggle("Mouse hover auto-shows controls", cur.mouseHoverHud) { v ->
            cur = cur.copy(mouseHoverHud = v); CloudCinemaPrefs.save(context, cur)
        }
        addToggle("Mouse wheel adjusts volume", cur.mouseWheelVolume) { v ->
            cur = cur.copy(mouseWheelVolume = v); CloudCinemaPrefs.save(context, cur)
        }

        addLabel("Keyboard Arrow Skip Step (5s / 10s / 15s)")
        val stepRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        val stepBtns = mutableListOf<Pair<Int, MaterialButton>>()
        fun refreshSteps() { stepBtns.forEach { (s, b) -> b.alpha = if (cur.keySeekSec == s) 1f else 0.55f } }
        listOf(5, 10, 15).forEach { sec ->
            val b = MaterialButton(context).apply {
                text = "${sec}s"; isAllCaps = false
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(context, 4f) }
                setOnClickListener { cur = cur.copy(keySeekSec = sec); CloudCinemaPrefs.save(context, cur); refreshSteps() }
            }
            stepBtns.add(sec to b); stepRow.addView(b)
        }
        refreshSteps(); root.addView(stepRow)

        AlertDialog.Builder(context).setTitle("NovaFlix Player Settings").setView(root).setNeutralButton("Study Guard Timer") { _, _ -> (context as? android.app.Activity)?.let { act -> com.lagradost.cloudstream3.ui.NovaFlixStudyGuard.showDailyLimitPicker(act, false) } }.setPositiveButton("Done", null).show()
    }
}
