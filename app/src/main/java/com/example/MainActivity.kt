package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.sunnyrun.audio.ProceduralSoundEngine
import com.example.sunnyrun.data.LocalPrefsRepository
import com.example.sunnyrun.game.GameEngine
import com.example.sunnyrun.gl.SunnyGlSurfaceView
import com.example.sunnyrun.gl.SunnyRenderer
import com.example.sunnyrun.ui.SunnyRunScreen
import com.example.sunnyrun.ui.SunnyRunViewModel
import com.example.ui.theme.SunnyRunTheme

class MainActivity : ComponentActivity() {

    private lateinit var soundEngine: ProceduralSoundEngine
    private lateinit var gameEngine: GameEngine
    private lateinit var renderer: SunnyRenderer
    private lateinit var glSurfaceView: SunnyGlSurfaceView

    private val viewModel: SunnyRunViewModel by viewModels {
        SunnyRunViewModel.Factory(LocalPrefsRepository(applicationContext))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Bright daytime transparent status/navigation bars over full-bleed 3D sky & meadow
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )

        soundEngine = ProceduralSoundEngine()
        gameEngine = GameEngine(
            onSound = { effect, pitch ->
                soundEngine.play(effect, pitch)
            },
            onSnapshot = { snapshot ->
                viewModel.onGameSnapshot(snapshot)
            },
            onRunFinished = { score, distanceMeters, runCoins ->
                viewModel.onRunFinished(score, distanceMeters, runCoins)
            }
        )
        renderer = SunnyRenderer(gameEngine)
        glSurfaceView = SunnyGlSurfaceView(this, renderer)

        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(uiState.soundEnabled) {
                soundEngine.setEnabled(uiState.soundEnabled)
            }

            SunnyRunTheme {
                SunnyRunScreen(
                    uiState = uiState,
                    glSurfaceView = glSurfaceView,
                    onPlay = { glSurfaceView.startRun() },
                    onPause = { glSurfaceView.pauseRun() },
                    onResume = { glSurfaceView.resumeRun() },
                    onRestart = { glSurfaceView.startRun() },
                    onReturnHome = { glSurfaceView.returnToTitle() },
                    onToggleSound = { viewModel.toggleSound() }
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        glSurfaceView.onResume()
    }

    override fun onPause() {
        glSurfaceView.pauseRun()
        glSurfaceView.onPause()
        super.onPause()
    }

    override fun onDestroy() {
        glSurfaceView.queueEvent { renderer.release() }
        soundEngine.release()
        super.onDestroy()
    }
}
