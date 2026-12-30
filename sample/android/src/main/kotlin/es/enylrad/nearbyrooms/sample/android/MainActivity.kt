package es.enylrad.nearbyrooms.sample.android

import android.Manifest.permission.POST_NOTIFICATIONS
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import androidx.activity.result.contract.ActivityResultContracts.RequestPermission
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import es.enylrad.nearbyrooms.AndroidNearbyLink
import es.enylrad.nearbyrooms.sample.App
import es.enylrad.nearbyrooms.sample.SampleSession
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.launch

/** The only screen of Android: everything in it is drawn by the shared code. It asks for what the radio needs. */
class MainActivity : ComponentActivity() {
    private val sample: SampleApplication
        get() = application as SampleApplication
    private val session: SampleSession
        get() = sample.session

    /** With a no the room goes on behind all the same: only its notifications are not seen. */
    private val notificationsRequest = registerForActivityResult(RequestPermission()) { startRoomService() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // The link does not hear the answer: the status is read again once the person gives it.
            val request = rememberLauncherForActivityResult(RequestMultiplePermissions()) { session.refreshStatus() }
            App(session, onAllow = { request.launch(AndroidNearbyLink.requiredPermissions().toTypedArray()) })
        }
        keepRoomsOpenBehind()
    }

    override fun onStart() {
        super.onStart()
        sample.notifications.isAppInFront = true
    }

    override fun onStop() {
        sample.notifications.isAppInFront = false
        super.onStop()
    }

    /** While the app was behind, the person may have turned Bluetooth on or allowed the app in its settings. */
    override fun onResume() {
        super.onResume()
        session.refreshStatus()
    }

    /**
     * Starts [RoomService] from here and not from the room: Android only lets an app start it while it is in front.
     * The notifications are asked for first, since Android drops the one of the service when it comes before the yes.
     */
    private fun keepRoomsOpenBehind() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                session.openRoom.filterNotNull().collect {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notificationsRequest.launch(POST_NOTIFICATIONS)
                    } else {
                        startRoomService()
                    }
                }
            }
        }
    }

    private fun startRoomService() {
        startService(Intent(this, RoomService::class.java))
    }
}
