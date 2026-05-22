package com.intent.app.platform

import android.content.Context
import android.graphics.PixelFormat
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.intent.app.ui.grounding.BreathingExercise
import com.intent.app.ui.grounding.SentenceReconstructionExercise

private const val TAG = "OverlayWindowManager"

enum class GroundingExerciseType { BREATHING, SENTENCE_RECONSTRUCTION }

class OverlayWindowManager(private val context: Context) {

    private val windowManager =
        context.getSystemService(Context.WINDOW_SERVICE) as WindowManager

    // rootView is the FrameLayout added to the WindowManager. Using it as the
    // visibility flag avoids keeping a separate boolean field.
    private var rootView: View? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null

    /**
     * Inflates the grounding overlay and attaches it to the system window layer.
     * The window blocks all touch input to the app behind it and swallows the
     * system back key — the user must complete the exercise or tap "Never Mind".
     * No-ops silently if an overlay is already visible.
     */
    fun showOverlay(
        intentionText: String,
        exerciseType: GroundingExerciseType,
        onNeverMind: () -> Unit,
        onContinue: () -> Unit
    ) {
        if (rootView != null) {
            Log.d(TAG, "showOverlay called while overlay already visible — ignoring")
            return
        }

        val owner = OverlayLifecycleOwner().also { lifecycleOwner = it }
        owner.performCreate()

        val composeView = ComposeView(context).apply {
            setViewCompositionStrategy(
                ViewCompositionStrategy.DisposeOnDetachedFromWindowOrReleasedFromPool
            )
            // Compose requires lifecycle/saved-state/ViewModel owners wired into the
            // view tree before setContent is called; without them it throws at runtime.
            setViewTreeLifecycleOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            setViewTreeViewModelStoreOwner(object : ViewModelStoreOwner {
                override val viewModelStore = ViewModelStore()
            })

            setContent {
                InterventionOverlay(
                    intentionText = intentionText,
                    exerciseType = exerciseType,
                    onNeverMind = {
                        dismissOverlay()
                        onNeverMind()
                    },
                    onContinue = {
                        dismissOverlay()
                        onContinue()
                    }
                )
            }
        }

        // KeyBlockingFrameLayout swallows KEYCODE_BACK at the View level so the
        // physical back button (and gesture-based equivalents on older APIs) cannot
        // dismiss the overlay. ComposeView cannot be subclassed (it is final), so the
        // blocker wraps it as a parent container.
        val root = KeyBlockingFrameLayout(context).also { frame ->
            frame.addView(
                composeView,
                FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT,
                    FrameLayout.LayoutParams.MATCH_PARENT
                )
            )
        }

        // FLAG_NOT_TOUCH_MODAL is intentionally absent: without it the window consumes
        // every touch on screen, blocking the restricted app behind from being tapped.
        // FLAG_HARDWARE_ACCELERATED enables smooth gradient and scale animations.
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                    WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED,
            PixelFormat.TRANSLUCENT
        )

        windowManager.addView(root, params)
        rootView = root

        owner.performStart()
        owner.performResume()

        Log.d(TAG, "Overlay attached (exercise=$exerciseType)")
    }

    /**
     * Tears down the overlay and destroys the ephemeral lifecycle owner.
     * Safe to call even if no overlay is currently showing.
     */
    fun dismissOverlay() {
        val view = rootView ?: return

        lifecycleOwner?.run {
            performPause()
            performStop()
            performDestroy()
        }

        try {
            windowManager.removeView(view)
        } catch (e: Exception) {
            Log.w(TAG, "removeView failed (already detached?): ${e.message}")
        }

        rootView = null
        lifecycleOwner = null

        Log.d(TAG, "Overlay removed from WindowManager")
    }

    // FrameLayout wrapper that swallows the back key so the user cannot bypass
    // the grounding exercise with a physical back press.
    private class KeyBlockingFrameLayout(context: Context) : FrameLayout(context) {
        override fun dispatchKeyEvent(event: KeyEvent): Boolean {
            if (event.keyCode == KeyEvent.KEYCODE_BACK) return true
            return super.dispatchKeyEvent(event)
        }
    }
}

// ---------------------------------------------------------------------------
// Compose UI
// ---------------------------------------------------------------------------

@Composable
private fun InterventionOverlay(
    intentionText: String,
    exerciseType: GroundingExerciseType,
    onNeverMind: () -> Unit,
    onContinue: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE6080810))
            // Absorb scrim taps so nothing passes through to the app behind.
            .clickable(
                indication = null,
                interactionSource = remember { MutableInteractionSource() }
            ) { },
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.88f)
                .fillMaxHeight(0.90f)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0x1AFFFFFF))
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 28.dp, vertical = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Text(
                text = "Pause.",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Light,
                letterSpacing = 5.sp
            )

            Text(
                text = "\"${intentionText}\"",
                color = Color(0xCCFFFFFF),
                fontSize = 15.sp,
                fontStyle = FontStyle.Italic,
                textAlign = TextAlign.Center,
                lineHeight = 23.sp
            )

            Spacer(modifier = Modifier.height(4.dp))

            when (exerciseType) {
                GroundingExerciseType.BREATHING ->
                    BreathingExercise(onComplete = onContinue)
                GroundingExerciseType.SENTENCE_RECONSTRUCTION ->
                    SentenceReconstructionExercise(
                        intentionText = intentionText,
                        onComplete = onContinue
                    )
            }

            Spacer(modifier = Modifier.height(8.dp))

            TextButton(
                onClick = onNeverMind,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Never Mind",
                    color = Color(0x80FFFFFF),
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.sp
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Ephemeral lifecycle owner — one instance per overlay presentation
// ---------------------------------------------------------------------------

private class OverlayLifecycleOwner : LifecycleOwner, SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle
        get() = lifecycleRegistry

    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    fun performCreate() {
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
    }

    fun performStart() = lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
    fun performResume() = lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
    fun performPause() = lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
    fun performStop() = lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
    fun performDestroy() = lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
}
