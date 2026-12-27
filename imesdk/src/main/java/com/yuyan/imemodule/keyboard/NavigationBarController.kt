package com.yuyan.imemodule.keyboard

import android.content.Context
import android.graphics.Color
import android.os.Build
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.LinearLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.yuyan.imemodule.data.theme.ThemeManager
import com.yuyan.imemodule.prefs.AppPrefs
import com.yuyan.imemodule.service.ImeService
import com.yuyan.imemodule.singleton.EnvironmentSingleton

/**
 * 输入法窗口的沉浸式导航栏控制：窗口边到边属性、导航栏 insets、底部占位高度与系统栏外观。
 */
class NavigationBarController(
    private val service: ImeService,
    private val inputView: View
) {
    private val appPrefs = AppPrefs.getInstance()
    private var bottomHolder: LinearLayout? = null
    private var receivedInsets = false

    init {
        applyWindowEdgeToEdge()
        ViewCompat.setOnApplyWindowInsetsListener(inputView) { _, insets ->
            updateFromInsets(insets)
            insets
        }
    }

    fun bindBottomHolder(holder: LinearLayout) {
        bottomHolder = holder
        applyBottomHolderHeight()
    }

    /** 窗口每次显示时系统可能重置窗口属性，需要重新应用。 */
    fun onWindowShown() {
        applyWindowEdgeToEdge()
        applyAppearance()
        refresh()
    }

    /** 导航栏图标明暗跟随键盘主题。 */
    fun applyAppearance() {
        service.window.window?.let { win ->
            WindowCompat.getInsetsController(win, inputView).isAppearanceLightNavigationBars =
                !ThemeManager.activeTheme.isDark
        }
    }

    fun refresh() {
        applyBottomHolderHeight()
        val insets = ViewCompat.getRootWindowInsets(inputView)
        if (insets != null) {
            updateFromInsets(insets)
        } else if (!receivedInsets) {
            setNavbarBottom(navbarBottomFromWindowMetrics())
        }
        ViewCompat.requestApplyInsets(inputView)
        inputView.post {
            ViewCompat.getRootWindowInsets(inputView)?.let(::updateFromInsets)
        }
    }

    fun onKeyboardGeometryChanged() {
        applyBottomHolderHeight()
    }

    private fun applyWindowEdgeToEdge() {
        val win = service.window.window ?: return
        WindowCompat.setDecorFitsSystemWindows(win, false)
        @Suppress("DEPRECATION")
        win.navigationBarColor = Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) win.isNavigationBarContrastEnforced = false
    }

    private fun updateFromInsets(insets: WindowInsetsCompat?) {
        insets ?: return
        receivedInsets = true
        val fromInsets = if (insets.isVisible(WindowInsetsCompat.Type.navigationBars())) {
            maxOf(insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom, insets.getInsets(WindowInsetsCompat.Type.tappableElement()).bottom)
        } else 0
        setNavbarBottom(fromInsets)
    }

    private fun navbarBottomFromWindowMetrics(): Int {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return 0
        val wm = inputView.context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return 0
        val insets = wm.currentWindowMetrics.windowInsets
        if (!insets.isVisible(WindowInsets.Type.navigationBars())) return 0
        val types = WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
        return insets.getInsets(types).bottom
    }

    private fun setNavbarBottom(bottom: Int) {
        val resolved = bottom.coerceAtLeast(0)
        if (resolved == EnvironmentSingleton.instance.systemNavbarWindowsBottom) return
        EnvironmentSingleton.instance.systemNavbarWindowsBottom = resolved
        applyBottomHolderHeight()
    }

    private fun applyBottomHolderHeight() {
        val holder = bottomHolder ?: return
        val env = EnvironmentSingleton.instance
        holder.minimumHeight = when {
            env.keyboardModeFloat -> 0
            !env.isLandscape && appPrefs.internal.fullDisplayKeyboardEnable.getValue() ->
                env.heightForFullDisplayBar + env.systemNavbarWindowsBottom
            else -> env.systemNavbarWindowsBottom
        }
    }
}
