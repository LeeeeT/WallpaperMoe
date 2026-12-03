package dev.leeeet.wallpapermoe

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import dev.leeeet.wallpapermoe.service.MoeWallpaperService

class NextWallpaperActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (MoeWallpaperService.isActive(this)) {
            (application as MoeApp).graph.changer.changeAll()
        } else {
            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        finish()
    }
}
