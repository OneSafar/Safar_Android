package com.safarparmar.app.ui.ekagra.focusshield

import android.content.Context
import android.content.Intent
import android.content.ComponentName
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.content.res.Configuration
import android.text.TextUtils
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.TextViewCompat
import com.safarparmar.app.ui.theme.RoyalPurple
import com.safarparmar.app.ui.theme.RoyalPurpleMid

/**
 * Draws a **bottom-sheet-style** overlay on top of any blocked app using
 * [WindowManager.addView] with [WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY].
 *
 * Uses Safar’s Royal Purple palette for the sheet and its controls.
 *
 * This completely bypasses Android's Background Activity Launch (BAL)
 * restrictions which prevent [KavachAlwaysOnService] from calling
 * `startActivity()` to bring MainActivity to the foreground when Safar hasn't
 * been in the foreground recently.
 *
 * Because the app already holds `SYSTEM_ALERT_WINDOW` ("Display over other
 * apps"), this overlay works reliably on every Android version (8+) and every
 * OEM skin (MIUI, One UI, ColorOS, etc.).
 *
 * ### Thread-safety
 * [show] and [dismiss] may be called from any thread. All
 * [WindowManager] mutations are posted to the main-thread [Handler].
 */
class KavachBlockOverlay(
    private val context: Context,
    /** Accessibility services can use their own overlay type without Draw Over Apps. */
    private val accessibilityOverlay: Boolean = false,
) {

    private val mainHandler = Handler(Looper.getMainLooper())
    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    /** Guards against double-add / double-remove from background poll threads. */
    @Volatile
    var isShowing: Boolean = false
        private set

    data class ClassificationOption(
        val label: String,
        val backgroundColor: Int,
        val strokeColor: Int,
        val textColor: Int = Color.WHITE,
        val onSelected: () -> Unit,
        val dismissOnSelect: Boolean = true,
    )

    private var overlayView: View? = null
    private val stateLock = Any()
    private var content = OverlayContent(
        context.getString(com.safarparmar.app.R.string.kavach_app_blocked_generic),
        context.getString(com.safarparmar.app.R.string.kavach_protecting_focus),
        context.getString(com.safarparmar.app.R.string.kavach_return_home),
        { goHome() },
        emptyList(),
    )
    private var currentBlockedPackage: String? = null
    private var currentQuickUnlockOrigin: String = FocusShieldRepository.ShieldPrefs.QUICK_UNLOCK_ORIGIN_KAVACH

    // ── Public API ─────────────────────────────────────────────────────

    /** Show the block bottom-sheet for [appName]. No-op if already showing. */
    fun show(
        appName: String,
        allowQuickUnlock: Boolean = false,
        blockedPackage: String? = null,
        expiredMinutes: Int = 0,
        studyMessage: String? = null,
    ) {
        currentBlockedPackage = blockedPackage
        val title = if (expiredMinutes > 0) {
            context.getString(com.safarparmar.app.R.string.kavach_quick_unlock_expired)
        } else {
            context.getString(com.safarparmar.app.R.string.kavach_app_blocked_named, appName)
        }
        val subtitle = when {
            expiredMinutes > 0 -> context.getString(com.safarparmar.app.R.string.kavach_quick_unlock_expired_body, expiredMinutes)
            studyMessage != null -> studyMessage
            allowQuickUnlock -> context.getString(com.safarparmar.app.R.string.kavach_need_quick_break)
            else -> context.getString(com.safarparmar.app.R.string.kavach_always_on_active_body)
        }
        showContent(
            title = title,
            subtitle = subtitle,
            buttonText = context.getString(com.safarparmar.app.R.string.kavach_return_home),
            onAction = ::goHome,
            quickUnlockMinutes = if (allowQuickUnlock) {
                if (studyMessage != null) listOf(5) else listOf(5, 10, 15, 20)
            } else emptyList(),
            opaqueBackground = studyMessage != null,
            centered = studyMessage != null,
            blockedPackage = blockedPackage,
            quickUnlockOrigin = FocusShieldRepository.ShieldPrefs.QUICK_UNLOCK_ORIGIN_KAVACH,
        )
    }

    fun showContent(
        title: String,
        subtitle: String,
        buttonText: String,
        onAction: () -> Unit,
        quickUnlockMinutes: List<Int> = emptyList(),
        blockedPackage: String? = null,
        quickUnlockOrigin: String = FocusShieldRepository.ShieldPrefs.QUICK_UNLOCK_ORIGIN_KAVACH,
        classificationOptions: List<ClassificationOption> = emptyList(),
        onQuickUnlock: ((Int) -> Unit)? = null,
        onDismiss: (() -> Unit)? = null,
        /** Fully hide what is behind the overlay (e.g. a playing Reel) instead of a see-through scrim. */
        opaqueBackground: Boolean = false,
        /** Show a spinner: the sheet is reporting work in progress, not a final verdict. */
        showProgress: Boolean = false,
        dismissOnOutsideTap: Boolean = false,
        dismissOnAction: Boolean = true,
        centered: Boolean = false,
    ) {
        val alreadyShowing: Boolean
        synchronized(stateLock) {
            alreadyShowing = isShowing
            if (!alreadyShowing && !accessibilityOverlay && !FocusShieldPermissionHelper.hasOverlayPermission(context)) return
            content = OverlayContent(
                title, subtitle, buttonText, onAction, quickUnlockMinutes, classificationOptions, onQuickUnlock,
                onDismiss, opaqueBackground, showProgress, dismissOnOutsideTap, dismissOnAction, centered,
            )
            currentBlockedPackage = blockedPackage
            currentQuickUnlockOrigin = quickUnlockOrigin
            isShowing = true
        }
        mainHandler.post {
            if (!isShowing) return@post
            if (alreadyShowing && overlayView != null) {
                updateInternal()
            } else {
                showInternal()
            }
        }
    }

    /** Remove the overlay. Safe to call even if not showing. */
    fun dismiss() {
        var dismissCb: (() -> Unit)? = null
        synchronized(stateLock) {
            if (!isShowing) return
            isShowing = false
            dismissCb = content.onDismiss
        }
        dismissCb?.invoke()
        mainHandler.post { dismissInternal() }
    }

    // ── Internals (main thread only) ───────────────────────────────────

    private fun showInternal() {
        if (overlayView != null) return          // guard against race

        val keepSystemNavigation = content.dismissOnOutsideTap
        val flags = if (keepSystemNavigation) {
            // The sheet still receives touches, while Android retains navigation focus.
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        } else {
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            if (accessibilityOverlay)
                WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY
            else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
            else
                @Suppress("DEPRECATION")
                WindowManager.LayoutParams.TYPE_PHONE,
            flags,
            PixelFormat.TRANSLUCENT,
        )
        params.gravity = Gravity.CENTER
        if (keepSystemNavigation && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            params.setFitInsetsTypes(WindowInsets.Type.systemBars() or WindowInsets.Type.mandatorySystemGestures())
            params.setFitInsetsIgnoringVisibility(true)
        }

        val view = buildBottomSheetView()
        runCatching { windowManager.addView(view, params) }
            .onSuccess { overlayView = view }
            .onFailure { isShowing = false }
    }

    private fun dismissInternal() {
        overlayView?.let { view ->
            runCatching { windowManager.removeView(view) }
            overlayView = null
        }
    }

    private fun updateInternal() {
        val root = overlayView as? FrameLayout ?: run {
            showInternal()
            return
        }
        root.removeAllViews()
        root.setBackgroundColor(scrimColor())
        val baseConfig = root.context.resources.configuration
        val uiContext = if (baseConfig.fontScale > 1.15f || baseConfig.fontScale < 0.85f) {
            val clampedConfig = Configuration(baseConfig).apply {
                fontScale = fontScale.coerceIn(0.85f, 1.15f)
            }
            root.context.createConfigurationContext(clampedConfig)
        } else {
            root.context
        }
        attachSheetToRoot(uiContext, root)
    }

    // ── View builder (bottom-sheet style) ──────────────────────────────

    private fun buildBottomSheetView(): View {
        val baseConfig = context.resources.configuration
        val uiContext = if (baseConfig.fontScale > 1.15f || baseConfig.fontScale < 0.85f) {
            val clampedConfig = Configuration(baseConfig).apply {
                fontScale = fontScale.coerceIn(0.85f, 1.15f)
            }
            context.createConfigurationContext(clampedConfig)
        } else {
            context
        }

        // ── Root: full-screen dark scrim ──
        val root = FrameLayout(uiContext).apply {
            setBackgroundColor(scrimColor())
            isClickable = true      // swallow touches on the scrim
            isFocusable = true
        }

        attachSheetToRoot(uiContext, root)
        return root
    }

    private fun attachSheetToRoot(uiContext: Context, root: FrameLayout) {
        root.setOnClickListener {
            if (content.dismissOnOutsideTap) runPrimaryAction()
        }
        val density = uiContext.resources.displayMetrics.density
        val dp = { value: Int -> (value * density + 0.5f).toInt() }


        // ── Bottom sheet card ──
        val sheet = LinearLayout(uiContext).apply {
            isClickable = content.dismissOnOutsideTap
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = GradientDrawable().apply {
                setColor(RoyalPurple.toArgb())
                cornerRadii = floatArrayOf(
                    dp(24).toFloat(), dp(24).toFloat(),   // top-left
                    dp(24).toFloat(), dp(24).toFloat(),   // top-right
                    if (content.centered) dp(24).toFloat() else 0f, if (content.centered) dp(24).toFloat() else 0f,
                    if (content.centered) dp(24).toFloat() else 0f, if (content.centered) dp(24).toFloat() else 0f,
                )
            }
            setPadding(dp(24), dp(10), dp(24), dp(28))
        }

        // ── Drag handle ──
        val handle = View(uiContext).apply {
            background = GradientDrawable().apply {
                setColor(Color.argb(184, 255, 255, 255))   // ~72 % white
                cornerRadius = dp(999).toFloat()
            }
        }
        sheet.addView(
            handle,
            LinearLayout.LayoutParams(dp(44), dp(4)).also {
                it.gravity = Gravity.CENTER_HORIZONTAL
                it.topMargin = dp(0)
                it.bottomMargin = dp(18)
            },
        )

        // ── Shield circle ──
        val shieldCircle = FrameLayout(uiContext).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(41, 255, 255, 255))   // 16 % white
            }
        }
        val shieldEmoji = TextView(uiContext).apply {
            text = "🛡️"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 36f)
            gravity = Gravity.CENTER
        }
        shieldCircle.addView(
            shieldEmoji,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT,
                Gravity.CENTER,
            ),
        )
        sheet.addView(
            shieldCircle,
            LinearLayout.LayoutParams(dp(76), dp(76)).also {
                it.gravity = Gravity.CENTER_HORIZONTAL
            },
        )

        // ── Title ──
        val title = TextView(uiContext).apply {
            text = content.title
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 22f)
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(8))
        }
        sheet.addView(title)

        // ── Subtitle ──
        val subtitle = TextView(uiContext).apply {
            text = content.subtitle
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(Color.argb(209, 255, 255, 255))  // ~82 % white
            gravity = Gravity.CENTER
            setPadding(dp(8), 0, dp(8), if (content.classificationOptions.isNotEmpty()) dp(14) else dp(22))
        }
        sheet.addView(subtitle)

        // ── Indeterminate spinner while a decision is still being made ──
        if (content.showProgress) {
            val spinner = android.widget.ProgressBar(uiContext).apply {
                isIndeterminate = true
                indeterminateTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
            }
            sheet.addView(
                spinner,
                LinearLayout.LayoutParams(dp(28), dp(28)).also {
                    it.gravity = Gravity.CENTER_HORIZONTAL
                    it.bottomMargin = dp(20)
                },
            )
        }

        // ── Classification Chips (if present) ──
        if (content.classificationOptions.isNotEmpty()) {
            val chipsRow = LinearLayout(uiContext).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            content.classificationOptions.forEach { option ->
                val chip = TextView(uiContext).apply {
                    text = option.label
                    setTextColor(option.textColor)
                    typeface = Typeface.DEFAULT_BOLD
                    gravity = Gravity.CENTER
                    maxLines = 1
                    setSingleLine(true)
                    ellipsize = TextUtils.TruncateAt.END
                    setPadding(dp(4), 0, dp(4), 0)
                    TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                        this,
                        9,   // min 9sp
                        13,  // max 13sp
                        1,   // 1sp steps
                        TypedValue.COMPLEX_UNIT_SP,
                    )
                    background = GradientDrawable().apply {
                        setColor(option.backgroundColor)
                        setStroke(dp(1), option.strokeColor)
                        cornerRadius = dp(999).toFloat()
                    }
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        if (option.dismissOnSelect) dismiss()
                        option.onSelected()
                    }
                }
                val weight = when {
                    option.label.length <= 6 -> 0.85f
                    option.label.length >= 10 -> 1.15f
                    else -> 1.0f
                }
                chipsRow.addView(
                    chip,
                    LinearLayout.LayoutParams(
                        0,
                        dp(42),
                        weight,
                    ).apply {
                        setMargins(dp(3), 0, dp(3), 0)
                    },
                )
            }
            sheet.addView(
                chipsRow,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ).apply {
                    bottomMargin = dp(16)
                },
            )
        }

        // ── "I'll Control Myself." button ──
        val button = TextView(uiContext).apply {
            text = content.buttonText
            maxLines = 1
            setSingleLine(true)
            ellipsize = TextUtils.TruncateAt.END
            TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                this,
                12,
                16,
                1,
                TypedValue.COMPLEX_UNIT_SP,
            )
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setPadding(dp(24), 0, dp(24), 0)
            background = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                setStroke(dp(1), Color.argb(140, 255, 255, 255))  // ~55 % white border
                cornerRadius = dp(999).toFloat()
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { runPrimaryAction() }
        }
        sheet.addView(
            button,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(48),
            ),
        )

        // ── Quick Unlock ──
        if (content.quickUnlockMinutes.isNotEmpty()) {
            val quickUnlockLabel = TextView(uiContext).apply {
                text = uiContext.getString(com.safarparmar.app.R.string.kavach_quick_unlock)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(0, dp(16), 0, dp(8))
            }
            sheet.addView(quickUnlockLabel)

            val quickUnlockRow = LinearLayout(uiContext).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
            }
            content.quickUnlockMinutes.forEach { minutes ->
                val minButton = TextView(uiContext).apply {
                    text = uiContext.getString(com.safarparmar.app.R.string.common_minutes_short, minutes)
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                    maxLines = 2
                    setLineSpacing(0f, 0.85f)
                    TextViewCompat.setAutoSizeTextTypeUniformWithConfiguration(
                        this,
                        9,
                        13,
                        1,
                        TypedValue.COMPLEX_UNIT_SP,
                    )
                    setPadding(dp(4), dp(4), dp(4), dp(4))
                    background = GradientDrawable().apply {
                        setColor(RoyalPurpleMid.toArgb())
                        cornerRadius = dp(999).toFloat()
                    }
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        val graceUntilMs = System.currentTimeMillis() + (minutes * 60 * 1000L)
                        FocusShieldRepository.ShieldPrefs.applyEmergencyUnlock(
                            context,
                            graceUntilMs,
                            minutes,
                            packageName = currentBlockedPackage,
                            origin = currentQuickUnlockOrigin,
                        )
                        runCatching {
                            val entryPoint = dagger.hilt.android.EntryPointAccessors.fromApplication(
                                context.applicationContext, FocusShieldEntryPoint::class.java)
                            currentBlockedPackage?.let { pkg ->
                                entryPoint.focusShieldRepository().recordQuickUnlock(pkg, minutes)
                            }
                        }
                        val quickUnlockCb = content.onQuickUnlock
                        dismiss()
                        quickUnlockCb?.invoke(minutes)
                    }
                }
                quickUnlockRow.addView(
                    minButton,
                    LinearLayout.LayoutParams(
                        0,
                        dp(54),
                        1f
                    ).apply {
                        setMargins(dp(4), 0, dp(4), 0)
                    }
                )
            }
            sheet.addView(
                quickUnlockRow,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                ),
            )
        }

        // ── Anchor sheet to bottom with dynamic 3-button vs gesture nav padding ──
        val baseBottomPadding = dp(28)
        val navigationFitted = content.dismissOnOutsideTap
        val fallbackNavHeight = if (!navigationFitted && !isGestureNavigation(context)) getNavigationBarHeight(context) else 0
        sheet.setPadding(dp(24), dp(10), dp(24), baseBottomPadding + fallbackNavHeight)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val navBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
            val bottomInset = if (navigationFitted) 0 else navBars.bottom.takeIf { it > 0 } ?: fallbackNavHeight
            sheet.setPadding(dp(24), dp(10), dp(24), baseBottomPadding + bottomInset)
            insets
        }

        root.addView(
            sheet,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                if (content.centered) Gravity.CENTER else Gravity.BOTTOM,
            ).apply {
                if (content.centered) setMargins(dp(20), 0, dp(20), 0)
            },
        )
    }

    /** Opaque blocks hide the content behind them completely; otherwise a 60% black scrim. */
    private fun scrimColor(): Int =
        if (content.opaqueBackground) Color.BLACK else Color.argb(153, 0, 0, 0)

    private fun isGestureNavigation(ctx: Context): Boolean = runCatching {
        Settings.Secure.getInt(ctx.contentResolver, "navigation_mode", 0) == 2
    }.getOrDefault(false)

    private fun getNavigationBarHeight(ctx: Context): Int {
        val resId = ctx.resources.getIdentifier("navigation_bar_height", "dimen", "android")
        return if (resId > 0) ctx.resources.getDimensionPixelSize(resId) else 0
    }

    private fun goHome() {
        val homeIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.packageManager.resolveActivity(homeIntent, 0)?.activityInfo?.let { info ->
            homeIntent.component = ComponentName(info.packageName, info.name)
        }
        runCatching { context.startActivity(homeIntent) }
    }

    private fun runPrimaryAction() {
        if (!isShowing) return
        val action = content.onAction
        if (content.dismissOnAction) dismiss()
        action()
    }

    private data class OverlayContent(
        val title: String,
        val subtitle: String,
        val buttonText: String,
        val onAction: () -> Unit,
        val quickUnlockMinutes: List<Int> = emptyList(),
        val classificationOptions: List<ClassificationOption> = emptyList(),
        val onQuickUnlock: ((Int) -> Unit)? = null,
        val onDismiss: (() -> Unit)? = null,
        val opaqueBackground: Boolean = false,
        val showProgress: Boolean = false,
        val dismissOnOutsideTap: Boolean = false,
        val dismissOnAction: Boolean = true,
        val centered: Boolean = false,
    )
}
