package app.roadstr.startup

import android.app.Activity
import android.content.Intent
import android.os.Bundle

/**
 * Where Android sends the `geo:` links of other apps (the place of a calendar event, a contact's
 * address, a position in a chat). It draws nothing: it hands the link to the app's own task and
 * closes. Without this step the link would open a second Roadstr inside the task of the calling app,
 * next to the one that may be guiding a trip.
 */
class OpenLocationActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val link = intent?.data
        if (intent?.action == Intent.ACTION_VIEW && link != null) {
            // Only the address goes on: no extras and no flags of the caller.
            startActivity(
                Intent(Intent.ACTION_VIEW, link, this, NativeAppActivity::class.java)
                    .addFlags(
                        Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP,
                    ),
            )
        }
        finish()
    }
}
