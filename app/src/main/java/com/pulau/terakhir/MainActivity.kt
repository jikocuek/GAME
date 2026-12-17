package com.pulau.terakhir

import android.app.Activity
import android.os.Bundle
import android.view.View

class MainActivity : Activity() {
    private lateinit var game: GameView
    override fun onCreate(b: Bundle?) {
        super.onCreate(b)
        game = GameView(this)
        setContentView(game)
    }
    override fun onWindowFocusChanged(f: Boolean) {
        super.onWindowFocusChanged(f)
        @Suppress("DEPRECATION")
        if (f) window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
    }
    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        @Suppress("DEPRECATION")
        if (!game.goBack()) super.onBackPressed()
    }
    override fun onPause() { super.onPause(); game.save() }
}
