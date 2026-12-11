package com.example.sunnyrun.gl

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.view.MotionEvent
import kotlin.math.abs

/**
 * Custom OpenGL ES 3.0 GLSurfaceView with ultra-low-latency swipe detection
 * directly during finger movement for instant lane swaps, jumps, and slides.
 */
@SuppressLint("ViewConstructor")
class SunnyGlSurfaceView(
    context: Context,
    val sunnyRenderer: SunnyRenderer
) : GLSurfaceView(context) {

    private val swipeThresholdPx: Float = 26f * resources.displayMetrics.density
    private var downX: Float = 0f
    private var downY: Float = 0f
    private var gestureConsumed: Boolean = false

    init {
        setEGLContextClientVersion(3)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        preserveEGLContextOnPause = true
        setRenderer(sunnyRenderer)
        renderMode = RENDERMODE_CONTINUOUSLY
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                gestureConsumed = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!gestureConsumed) {
                    val dx = event.x - downX
                    val dy = event.y - downY
                    if (abs(dx) >= swipeThresholdPx || abs(dy) >= swipeThresholdPx) {
                        gestureConsumed = true
                        if (abs(dx) > abs(dy)) {
                            if (dx > 0f) {
                                queueEvent { sunnyRenderer.engine.swipeRight() }
                            } else {
                                queueEvent { sunnyRenderer.engine.swipeLeft() }
                            }
                        } else {
                            if (dy < 0f) {
                                queueEvent { sunnyRenderer.engine.swipeUp() }
                            } else {
                                queueEvent { sunnyRenderer.engine.swipeDown() }
                            }
                        }
                    }
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                gestureConsumed = false
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    fun startRun() {
        queueEvent { sunnyRenderer.engine.startNewRun() }
    }

    fun pauseRun() {
        queueEvent { sunnyRenderer.engine.pauseGame() }
    }

    fun resumeRun() {
        queueEvent { sunnyRenderer.engine.resumeGame() }
    }

    fun returnToTitle() {
        queueEvent { sunnyRenderer.engine.returnToTitle() }
    }
}
