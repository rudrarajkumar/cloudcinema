package com.lagradost.cloudstream3.ui

import android.app.Activity
import android.app.AlertDialog
import android.app.Application
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.lang.ref.WeakReference
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

object NovaFlixStudyGuard {
    private const val PREFS = "novaflix_study_guard_v2_hardlock"
    private const val KEY_ACTIVE = "session_active"
    private const val KEY_LIMIT_SEC = "limit_sec"
    private const val KEY_USED_SEC = "used_sec"
    private const val KEY_LOCKED = "is_locked"
    private const val KEY_LOCK_END_WALL = "lock_end_wall"
    private const val KEY_LOCK_END_ELAPSED = "lock_end_elapsed"
    private const val KEY_BOOT_COUNT = "boot_count"
    private const val KEY_MAX_WALL = "max_seen_wall"
    private const val KEY_LOCK_DURATION_MIN = "lock_duration_min" // 0 = until midnight

    private const val LOCK_TAG = "novaflix_study_lock_overlay"
    private const val PILL_TAG = "novaflix_study_timer_pill"

    private val registered = AtomicBoolean(false)
    private val handler = Handler(Looper.getMainLooper())
    private var currentActivityRef: WeakReference<Activity>? = null
    private var pickerOpen = false
    private var warned5m = false
    private var warned1m = false

    @Volatile
    var showFloatingPill: Boolean = false

    private val _remainingSecFlow = MutableStateFlow(-1)
    val remainingSecFlow: StateFlow<Int> = _remainingSecFlow

    private val _isLockedFlow = MutableStateFlow(false)
    val isLockedFlow: StateFlow<Boolean> = _isLockedFlow

    private fun bootCount(context: Context): Int =
        runCatching { Settings.Global.getInt(context.contentResolver, Settings.Global.BOOT_COUNT) }
            .getOrDefault(-1)

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun nextMidnightWallMs(): Long {
        val next = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return next.timeInMillis
    }

    /** Remaining lock milliseconds using monotonic uptime on same boot (immune to clock changes) */
    fun lockRemainingMs(context: Context): Long {
        val sp = prefs(context)
        if (!sp.getBoolean(KEY_LOCKED, false)) return 0L

        val nowWall = System.currentTimeMillis()
        val maxWall = sp.getLong(KEY_MAX_WALL, 0L)
        if (nowWall > maxWall) {
            sp.edit().putLong(KEY_MAX_WALL, nowWall).apply()
        }

        val savedBoot = sp.getInt(KEY_BOOT_COUNT, -2)
        val sameBoot = savedBoot != -1 && savedBoot == bootCount(context)

        val rem = if (sameBoot) {
            sp.getLong(KEY_LOCK_END_ELAPSED, 0L) - SystemClock.elapsedRealtime()
        } else {
            // Across reboot: block if wall clock hasn't passed lock end OR if clock was rolled backward
            val wallRem = sp.getLong(KEY_LOCK_END_WALL, 0L) - nowWall
            if (nowWall < maxWall - 60_000L) wallRem.coerceAtLeast(60_000L) else wallRem
        }

        if (rem <= 0L) {
            sp.edit().clear().commit()
            warned5m = false
            warned1m = false
            _isLockedFlow.value = false
            _remainingSecFlow.value = -1
            return 0L
        }
        return rem
    }

    private fun ensureStateFresh(context: Context) {
        val sp = prefs(context)
        if (sp.getBoolean(KEY_LOCKED, false)) {
            lockRemainingMs(context) // clears only if genuinely expired
        }
    }

    fun getLimitSec(context: Context): Int {
        ensureStateFresh(context)
        return prefs(context).getInt(KEY_LIMIT_SEC, 0)
    }

    fun getUsedSec(context: Context): Int {
        ensureStateFresh(context)
        return prefs(context).getInt(KEY_USED_SEC, 0)
    }

    fun getRemainingSec(context: Context): Int {
        val lim = getLimitSec(context)
        return if (lim <= 0) -1 else (lim - getUsedSec(context)).coerceAtLeast(0)
    }

    fun isLockedToday(context: Context): Boolean {
        ensureStateFresh(context)
        val sp = prefs(context)
        if (sp.getBoolean(KEY_LOCKED, false)) return lockRemainingMs(context) > 0L
        val lim = sp.getInt(KEY_LIMIT_SEC, 0)
        return lim > 0 && sp.getInt(KEY_USED_SEC, 0) >= lim
    }

    private fun enterHardLock(act: Activity) {
        val sp = prefs(act)
        if (!sp.getBoolean(KEY_LOCKED, false)) {
            val lockMins = sp.getInt(KEY_LOCK_DURATION_MIN, 0)
            val nowWall = System.currentTimeMillis()
            val nowElapsed = SystemClock.elapsedRealtime()
            val durationMs = if (lockMins > 0) {
                lockMins * 60_000L
            } else {
                (nextMidnightWallMs() - nowWall).coerceAtLeast(60_000L)
            }
            sp.edit()
                .putBoolean(KEY_LOCKED, true)
                .putInt(KEY_BOOT_COUNT, bootCount(act))
                .putLong(KEY_MAX_WALL, nowWall)
                .putLong(KEY_LOCK_END_WALL, nowWall + durationMs)
                .putLong(KEY_LOCK_END_ELAPSED, nowElapsed + durationMs)
                .commit()
        }
        _isLockedFlow.value = true
        _remainingSecFlow.value = 0
        showLockOverlay(act)
        Toast.makeText(act, "Time is up! NovaFlix is locked until your study timer finishes.", Toast.LENGTH_LONG).show()
    }

    private val tickRunnable = object : Runnable {
        override fun run() {
            val act = currentActivityRef?.get()
            if (act == null || act.isFinishing || act.isDestroyed) return
            ensureStateFresh(act)

            if (isLockedToday(act)) {
                _isLockedFlow.value = true
                _remainingSecFlow.value = 0
                showLockOverlay(act)
                handler.postDelayed(this, 1000L)
                return
            }

            val lim = getLimitSec(act)
            if (lim > 0) {
                val used = getUsedSec(act) + 1
                prefs(act).edit()
                    .putInt(KEY_USED_SEC, used)
                    .putLong(KEY_MAX_WALL, maxOf(System.currentTimeMillis(), prefs(act).getLong(KEY_MAX_WALL, 0L)))
                    .apply()

                val rem = (lim - used).coerceAtLeast(0)
                _remainingSecFlow.value = rem
                _isLockedFlow.value = false
                updatePill(act, rem)

                if (rem == 300 && !warned5m) {
                    warned5m = true
                    Toast.makeText(act, "Study Guard: 5 minutes left", Toast.LENGTH_LONG).show()
                } else if (rem == 60 && !warned1m) {
                    warned1m = true
                    Toast.makeText(act, "Study Guard: 1 minute left before hard lock!", Toast.LENGTH_LONG).show()
                }
                if (rem <= 0) {
                    enterHardLock(act)
                    handler.postDelayed(this, 1000L)
                    return
                }
            }
            handler.postDelayed(this, 1000L)
        }
    }

    private fun dp(context: Context, v: Float): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, context.resources.displayMetrics).roundToInt()

    fun formatMmSs(totalSec: Int): String {
        val s = totalSec.coerceAtLeast(0)
        val h = s / 3600
        val m = (s % 3600) / 60
        val sec = s % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, sec)
        else String.format(Locale.US, "%02d:%02d", m, sec)
    }

    fun formatLockCountdown(context: Context): String {
        val diff = (lockRemainingMs(context) / 1000L).coerceAtLeast(0L)
        return String.format(Locale.US, "%02dh %02dm %02ds", diff / 3600L, (diff % 3600L) / 60L, diff % 60L)
    }

    fun install(activity: Activity) {
        if (registered.compareAndSet(false, true)) {
            activity.application.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
                override fun onActivityResumed(a: Activity) { onResumeActivity(a) }
                override fun onActivityPaused(a: Activity) {
                    if (currentActivityRef?.get() === a) {
                        handler.removeCallbacks(tickRunnable)
                        currentActivityRef = null
                    }
                }
                override fun onActivityCreated(a: Activity, b: Bundle?) {}
                override fun onActivityStarted(a: Activity) {}
                override fun onActivityStopped(a: Activity) {}
                override fun onActivitySaveInstanceState(a: Activity, out: Bundle) {}
                override fun onActivityDestroyed(a: Activity) {}
            })
        }
        onResumeActivity(activity)
    }

    private fun onResumeActivity(activity: Activity) {
        currentActivityRef = WeakReference(activity)
        ensureStateFresh(activity)
        handler.removeCallbacks(tickRunnable)

        if (isLockedToday(activity)) {
            _isLockedFlow.value = true
            _remainingSecFlow.value = 0
            showLockOverlay(activity)
            handler.postDelayed(tickRunnable, 1000L)
            return
        }

        removeLockOverlay(activity)
        val lim = getLimitSec(activity)
        if (lim <= 0) {
            _remainingSecFlow.value = -1
            activity.window.decorView.post { showDailyLimitPicker(activity, mandatory = true) }
        } else {
            val rem = (lim - getUsedSec(activity)).coerceAtLeast(0)
            _remainingSecFlow.value = rem
            updatePill(activity, rem)
            handler.postDelayed(tickRunnable, 1000L)
        }
    }

    /**
     * Strictly non-editable once set:
     * - If locked -> shows lock overlay.
     * - If already active -> refuses any change and shows remaining time toast.
     * - Only opens picker when no timer is active.
     */
    fun showDailyLimitPicker(activity: Activity, mandatory: Boolean = false) {
        if (pickerOpen || activity.isFinishing || activity.isDestroyed) return
        ensureStateFresh(activity)

        if (isLockedToday(activity)) {
            showLockOverlay(activity)
            return
        }

        val existingLimit = getLimitSec(activity)
        if (existingLimit > 0) {
            Toast.makeText(
                activity,
                "Timer is locked (${formatMmSs(getRemainingSec(activity))} left). Cannot be changed until lock ends.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        pickerOpen = true
        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = dp(activity, 20f)
            setPadding(p, dp(activity, 14f), p, dp(activity, 8f))
        }

        root.addView(TextView(activity).apply {
            text = "Set your watch time and lock duration.\nOnce locked in, you CANNOT edit or bypass it until the lock period finishes."
            textSize = 13f
            setPadding(0, 0, 0, dp(activity, 12f))
        })

        val watchInput = EditText(activity).apply {
            hint = "Watch time in minutes (e.g. 45)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText("45")
        }

        val watchPresets = listOf(15, 30, 45, 60, 90, 120)
        val row1 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        val row2 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        watchPresets.forEachIndexed { idx, mins ->
            val b = MaterialButton(activity).apply {
                text = "${mins}m"; isAllCaps = false
                backgroundTintList = ColorStateList.valueOf(Color.parseColor("#0B2E1C"))
                setTextColor(Color.parseColor("#69F0AE"))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(activity, 4f); bottomMargin = dp(activity, 4f)
                }
                setOnClickListener { watchInput.setText("$mins") }
            }
            (if (idx < 3) row1 else row2).addView(b)
        }
        root.addView(row1)
        root.addView(row2)
        root.addView(watchInput)

        root.addView(TextView(activity).apply {
            text = "Lock duration after watch time ends (minutes; 0 = until 12:00 AM):"
            textSize = 12.5f
            setPadding(0, dp(activity, 12f), 0, dp(activity, 4f))
        })

        val lockInput = EditText(activity).apply {
            hint = "Lock minutes (0 = Until Midnight)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText("0")
        }
        val lockRow = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("2h" to 120, "4h" to 240, "6h" to 360, "Midnight" to 0).forEach { (label, mins) ->
            lockRow.addView(MaterialButton(activity).apply {
                text = label; isAllCaps = false; textSize = 11f
                backgroundTintList = ColorStateList.valueOf(Color.parseColor("#0B2E1C"))
                setTextColor(Color.parseColor("#69F0AE"))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = dp(activity, 4f)
                }
                setOnClickListener { lockInput.setText("$mins") }
            })
        }
        root.addView(lockRow)
        root.addView(lockInput)

        val dlgBuilder = AlertDialog.Builder(activity)
            .setTitle("NovaFlix Study Guard")
            .setView(root)
            .setCancelable(!mandatory)
            .setPositiveButton("Lock Timer & Watch") { _, _ ->
                val watchMins = watchInput.text?.toString()?.trim()?.toIntOrNull()?.coerceIn(1, 360) ?: 45
                val lockMins = lockInput.text?.toString()?.trim()?.toIntOrNull()?.coerceIn(0, 1440) ?: 0
                val sec = watchMins * 60
                prefs(activity).edit()
                    .putBoolean(KEY_ACTIVE, true)
                    .putInt(KEY_LIMIT_SEC, sec)
                    .putInt(KEY_USED_SEC, 0)
                    .putBoolean(KEY_LOCKED, false)
                    .putInt(KEY_LOCK_DURATION_MIN, lockMins)
                    .putLong(KEY_MAX_WALL, System.currentTimeMillis())
                    .commit()
                _remainingSecFlow.value = sec
                updatePill(activity, sec)
                handler.removeCallbacks(tickRunnable)
                handler.postDelayed(tickRunnable, 1000L)
            }
        if (mandatory) {
            dlgBuilder.setNegativeButton("Exit App") { _, _ -> activity.finishAffinity() }
        }
        val dlg = dlgBuilder.create()
        dlg.setOnDismissListener { pickerOpen = false }
        dlg.show()
    }

    private fun updatePill(activity: Activity, remainingSec: Int) {
        val decor = activity.window?.decorView as? FrameLayout ?: return
        var pill = decor.findViewWithTag<TextView>(PILL_TAG)
        if (!showFloatingPill) {
            pill?.visibility = View.GONE
            return
        }
        if (pill == null) {
            pill = TextView(activity).apply {
                tag = PILL_TAG
                setTextColor(Color.WHITE)
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                setPadding(dp(activity, 10f), dp(activity, 4f), dp(activity, 10f), dp(activity, 4f))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(activity, 14f).toFloat()
                    setColor(0xB8061A10.toInt())
                    setStroke(dp(activity, 1f), 0xAA00E676.toInt())
                }
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                ).apply {
                    topMargin = dp(activity, 22f)
                    marginEnd = dp(activity, 16f)
                }
                // Non-editable once running
                setOnClickListener { showDailyLimitPicker(activity, mandatory = false) }
            }
            decor.addView(pill)
        }
        pill.text = "GUARD ${formatMmSs(remainingSec)}"
        pill.visibility = View.VISIBLE
    }

    private fun removeLockOverlay(activity: Activity) {
        val decor = activity.window?.decorView as? FrameLayout ?: return
        decor.findViewWithTag<View>(LOCK_TAG)?.let { decor.removeView(it) }
    }

    private fun showLockOverlay(activity: Activity) {
        val decor = activity.window?.decorView as? FrameLayout ?: return
        decor.findViewWithTag<View>(PILL_TAG)?.visibility = View.GONE
        val existing = decor.findViewWithTag<LinearLayout>(LOCK_TAG)
        if (existing != null) {
            existing.findViewWithTag<TextView>("lock_countdown")?.text = "Unlocks in ${formatLockCountdown(activity)}"
            existing.bringToFront()
            existing.requestFocus()
            return
        }

        val overlay = LinearLayout(activity).apply {
            tag = LOCK_TAG
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            isFocusableInTouchMode = true
            setBackgroundColor(Color.parseColor("#FC040806"))
            val pad = dp(activity, 32f)
            setPadding(pad, pad, pad, pad)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            // Swallow Back button completely while locked
            setOnKeyListener { _, keyCode, _ -> keyCode == KeyEvent.KEYCODE_BACK }
        }

        overlay.addView(TextView(activity).apply {
            text = "NOVAFLIX STUDY GUARD"
            setTextColor(Color.parseColor("#00E676"))
            textSize = 13f; letterSpacing = 0.24f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        })
        overlay.addView(TextView(activity).apply {
            text = "App Locked for Study"
            setTextColor(Color.WHITE); textSize = 26f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
            setPadding(0, dp(activity, 12f), 0, dp(activity, 10f))
        })
        overlay.addView(TextView(activity).apply {
            text = "Access is locked with zero bypasses until the timer finishes."
            setTextColor(Color.parseColor("#CCECFDF5")); textSize = 15f; gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(activity, 20f))
        })
        overlay.addView(TextView(activity).apply {
            tag = "lock_countdown"
            text = "Unlocks in ${formatLockCountdown(activity)}"
            setTextColor(Color.parseColor("#69F0AE")); textSize = 18f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
            setPadding(dp(activity, 20f), dp(activity, 12f), dp(activity, 20f), dp(activity, 12f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(activity, 14f).toFloat()
                setColor(0x3300E676); setStroke(dp(activity, 1f), 0x9900E676.toInt())
            }
        })
        overlay.addView(MaterialButton(activity).apply {
            text = "Close NovaFlix & Back to Study"
            isAllCaps = false; setTextColor(Color.BLACK)
            backgroundTintList = ColorStateList.valueOf(Color.parseColor("#00E676"))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(activity, 28f) }
            setOnClickListener { activity.finishAffinity() }
        })
        decor.addView(overlay)
        overlay.bringToFront()
        overlay.requestFocus()
    }
}
