package com.lagradost.cloudstream3.ui

import android.app.Activity
import android.app.AlertDialog
import android.app.Application
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.util.TypedValue
import android.view.Gravity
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.roundToInt

object NovaFlixStudyGuard {
    private const val PREFS = "novaflix_study_guard_v1"
    private const val KEY_DAY = "active_day"
    private const val KEY_LIMIT_SEC = "limit_sec"
    private const val KEY_USED_SEC = "used_sec"
    private const val KEY_LOCKED_TODAY = "locked_today"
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

    private val tickRunnable = object : Runnable {
        override fun run() {
            val act = currentActivityRef?.get()
            if (act == null || act.isFinishing || act.isDestroyed) return
            ensureDayFresh(act)
            if (isLockedToday(act)) {
                _isLockedFlow.value = true
                _remainingSecFlow.value = 0
                showLockOverlay(act)
                handler.postDelayed(this, 1000L)
                return
            }
            val limit = getLimitSec(act)
            if (limit > 0) {
                val used = getUsedSec(act) + 1
                saveUsedSec(act, used)
                val rem = (limit - used).coerceAtLeast(0)
                _remainingSecFlow.value = rem
                _isLockedFlow.value = false
                updatePill(act, rem)
                if (rem == 300 && !warned5m) {
                    warned5m = true
                    Toast.makeText(act, "NovaFlix Study Guard: 5 minutes left today", Toast.LENGTH_LONG).show()
                } else if (rem == 60 && !warned1m) {
                    warned1m = true
                    Toast.makeText(act, "NovaFlix Study Guard: 1 minute left - locking soon!", Toast.LENGTH_LONG).show()
                }
                if (rem <= 0) {
                    triggerHardLockAndClose(act)
                    return
                }
            }
            handler.postDelayed(this, 1000L)
        }
    }

    private fun triggerHardLockAndClose(act: Activity) {
        setLockedToday(act, true)
        _isLockedFlow.value = true
        _remainingSecFlow.value = 0
        showLockOverlay(act)
        Toast.makeText(act, "Time is up! NovaFlix is locked until tomorrow.", Toast.LENGTH_LONG).show()
        handler.postDelayed({ if (!act.isFinishing && !act.isDestroyed) act.finishAffinity() }, 1800L)
    }

    private fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun ensureDayFresh(context: Context) {
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val today = todayKey()
        if (sp.getString(KEY_DAY, "") != today) {
            sp.edit()
                .putString(KEY_DAY, today)
                .putInt(KEY_LIMIT_SEC, 0)
                .putInt(KEY_USED_SEC, 0)
                .putBoolean(KEY_LOCKED_TODAY, false)
                .apply()
            warned5m = false
            warned1m = false
            _isLockedFlow.value = false
            _remainingSecFlow.value = -1
        }
    }

    fun getLimitSec(context: Context): Int {
        ensureDayFresh(context)
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_LIMIT_SEC, 0)
    }

    fun getUsedSec(context: Context): Int {
        ensureDayFresh(context)
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_USED_SEC, 0)
    }

    fun getRemainingSec(context: Context): Int {
        val lim = getLimitSec(context)
        return if (lim <= 0) -1 else (lim - getUsedSec(context)).coerceAtLeast(0)
    }

    fun isLockedToday(context: Context): Boolean {
        ensureDayFresh(context)
        val sp = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (sp.getBoolean(KEY_LOCKED_TODAY, false)) return true
        val lim = sp.getInt(KEY_LIMIT_SEC, 0)
        return lim > 0 && sp.getInt(KEY_USED_SEC, 0) >= lim
    }

    private fun saveUsedSec(context: Context, used: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_USED_SEC, used).apply()
    }

    private fun setLockedToday(context: Context, locked: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(KEY_LOCKED_TODAY, locked).apply()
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

    fun timeUntilMidnightText(): String {
        val now = Calendar.getInstance()
        val next = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val diff = ((next.timeInMillis - now.timeInMillis) / 1000L).coerceAtLeast(0L)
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
        ensureDayFresh(activity)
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

    fun showDailyLimitPicker(activity: Activity, mandatory: Boolean = false) {
        if (pickerOpen || activity.isFinishing || activity.isDestroyed) return
        ensureDayFresh(activity)
        if (isLockedToday(activity)) { showLockOverlay(activity); return }
        pickerOpen = true

        val existingLimit = getLimitSec(activity)
        val existingRem = getRemainingSec(activity)
        val isLoweringOnly = existingLimit > 0

        val root = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            val p = dp(activity, 20f)
            setPadding(p, dp(activity, 14f), p, dp(activity, 8f))
        }
        root.addView(TextView(activity).apply {
            text = if (isLoweringOnly) {
                "Remaining today: ${formatMmSs(existingRem)}\nOnce set, today's limit can only be shortened - never increased until 12:00 AM."
            } else {
                "Choose your NovaFlix watch limit for today.\nWhen time runs out, NovaFlix closes and stays locked until tomorrow (12:00 AM)."
            }
            textSize = 13f
            setPadding(0, 0, 0, dp(activity, 12f))
        })

        val customInput = EditText(activity).apply {
            hint = if (isLoweringOnly) "New lower total minutes (max ${existingLimit / 60}m)" else "Custom minutes (e.g. 45)"
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(if (isLoweringOnly) "${(existingLimit / 60).coerceAtLeast(1)}" else "45")
        }

        val presets = listOf(15, 30, 45, 60, 90, 120).filter { !isLoweringOnly || it * 60 <= existingLimit }
        if (presets.isNotEmpty()) {
            val row1 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            val row2 = LinearLayout(activity).apply { orientation = LinearLayout.HORIZONTAL }
            presets.forEachIndexed { idx, mins ->
                val b = MaterialButton(activity).apply {
                    text = "${mins}m"; isAllCaps = false
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        marginEnd = dp(activity, 4f); bottomMargin = dp(activity, 4f)
                    }
                    setOnClickListener { customInput.setText("$mins") }
                }
                (if (idx < 3) row1 else row2).addView(b)
            }
            root.addView(row1)
            if (row2.childCount > 0) root.addView(row2)
        }
        root.addView(customInput)

        val dlgBuilder = AlertDialog.Builder(activity)
            .setTitle(if (isLoweringOnly) "Study Guard - Active Timer" else "NovaFlix Study Guard")
            .setView(root)
            .setCancelable(!mandatory)
            .setPositiveButton(if (isLoweringOnly) "Apply Shorter Limit" else "Lock Limit & Watch") { _, _ ->
                val mins = customInput.text?.toString()?.trim()?.toIntOrNull()?.coerceIn(1, 360) ?: 45
                var sec = mins * 60
                if (isLoweringOnly && sec > existingLimit) sec = existingLimit
                activity.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                    .putString(KEY_DAY, todayKey()).putInt(KEY_LIMIT_SEC, sec).apply()
                val rem = (sec - getUsedSec(activity)).coerceAtLeast(0)
                _remainingSecFlow.value = rem
                if (rem <= 0) triggerHardLockAndClose(activity)
                else {
                    updatePill(activity, rem)
                    handler.removeCallbacks(tickRunnable)
                    handler.postDelayed(tickRunnable, 1000L)
                }
            }
        if (isLoweringOnly) {
            dlgBuilder.setNeutralButton("Lock App Now") { _, _ -> triggerHardLockAndClose(activity) }
            dlgBuilder.setNegativeButton("Keep Watching", null)
        } else if (mandatory) {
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
                    setColor(0xB8140609.toInt())
                    setStroke(dp(activity, 1f), 0x88E50914.toInt())
                }
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                ).apply {
                    topMargin = dp(activity, 22f)
                    marginEnd = dp(activity, 16f)
                }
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
            existing.findViewWithTag<TextView>("lock_countdown")?.text = "Unlocks tomorrow in ${timeUntilMidnightText()}"
            existing.bringToFront()
            return
        }
        val overlay = LinearLayout(activity).apply {
            tag = LOCK_TAG
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            setBackgroundColor(Color.parseColor("#FC08080B"))
            val pad = dp(activity, 32f)
            setPadding(pad, pad, pad, pad)
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        overlay.addView(TextView(activity).apply {
            text = "NOVAFLIX STUDY GUARD"
            setTextColor(Color.parseColor("#E50914"))
            textSize = 13f; letterSpacing = 0.24f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
        })
        overlay.addView(TextView(activity).apply {
            text = "Daily Watch Limit Reached"
            setTextColor(Color.WHITE); textSize = 26f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
            setPadding(0, dp(activity, 12f), 0, dp(activity, 10f))
        })
        overlay.addView(TextView(activity).apply {
            text = "NovaFlix is locked for the rest of today so you stay focused on your studies."
            setTextColor(Color.parseColor("#CCFFFFFF")); textSize = 15f; gravity = Gravity.CENTER
            setPadding(0, 0, 0, dp(activity, 20f))
        })
        overlay.addView(TextView(activity).apply {
            tag = "lock_countdown"
            text = "Unlocks tomorrow in ${timeUntilMidnightText()}"
            setTextColor(Color.parseColor("#FCA5A5")); textSize = 16f; typeface = Typeface.DEFAULT_BOLD; gravity = Gravity.CENTER
            setPadding(dp(activity, 18f), dp(activity, 10f), dp(activity, 18f), dp(activity, 10f))
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(activity, 14f).toFloat()
                setColor(0x33E50914); setStroke(dp(activity, 1f), 0x88E50914.toInt())
            }
        })
        overlay.addView(MaterialButton(activity).apply {
            text = "Close NovaFlix & Back to Study"
            isAllCaps = false; setTextColor(Color.WHITE)
            backgroundTintList = android.content.res.ColorStateList.valueOf(Color.parseColor("#E50914"))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(activity, 28f)
            }
            setOnClickListener { activity.finishAffinity() }
        })
        decor.addView(overlay)
        overlay.bringToFront()
    }
}
