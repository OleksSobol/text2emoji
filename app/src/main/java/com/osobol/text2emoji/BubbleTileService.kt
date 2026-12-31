package com.osobol.text2emoji

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/**
 * Quick Settings tile (pull-down shade) that toggles the floating bubble on or off.
 */
class BubbleTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        if (!Settings.canDrawOverlays(this)) {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
            return
        }

        val shouldStart = !BubbleOverlayService.isRunning
        if (shouldStart) {
            BubbleOverlayService.start(this)
        } else {
            BubbleOverlayService.stop(this)
        }
        updateTileState(isActive = shouldStart)
    }

    private fun updateTileState(isActive: Boolean = BubbleOverlayService.isRunning) {
        val tile = qsTile ?: return
        tile.label = "text2emoji"
        tile.state = if (isActive) {
            Tile.STATE_ACTIVE
        } else {
            Tile.STATE_INACTIVE
        }
        tile.updateTile()
    }
}
