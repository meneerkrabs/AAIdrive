package me.hufman.androidautoidrive.road

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import me.hufman.androidautoidrive.R

/** Public entry for Android phone navigation intents, not a hotword listener. */
class AssistantDestinationActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = AssistantDestination.read(intent.action, intent.dataString)
        when {
            RoadService.active -> Toast.makeText(this, R.string.road_active, Toast.LENGTH_LONG).show()
            text == null -> Toast.makeText(this, R.string.road_unsupported, Toast.LENGTH_LONG).show()
            else -> startActivity(Intent(this, RoadActivity::class.java).putExtra("destination", text))
        }
        finish()
    }
}
