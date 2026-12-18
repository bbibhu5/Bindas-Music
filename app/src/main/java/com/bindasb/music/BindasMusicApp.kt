package com.bindasb.music

import android.app.Application
import com.bindasb.music.player.BindasPlaybackHub

class BindasMusicApp : Application() {
    override fun onCreate() {
        super.onCreate()
        BindasPlaybackHub.init(this)
    }
}
