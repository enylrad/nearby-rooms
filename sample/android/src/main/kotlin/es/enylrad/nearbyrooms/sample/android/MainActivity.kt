package es.enylrad.nearbyrooms.sample.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts.RequestMultiplePermissions
import es.enylrad.nearbyrooms.AndroidNearbyLink
import es.enylrad.nearbyrooms.sample.App
import es.enylrad.nearbyrooms.sample.SampleSession

/** The only screen of Android: everything in it is drawn by the shared code. It asks for what the radio needs. */
class MainActivity : ComponentActivity() {
    private val session: SampleSession
        get() = (application as SampleApplication).session

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            // The link does not hear the answer: the status is read again once the person gives it.
            val request = rememberLauncherForActivityResult(RequestMultiplePermissions()) { session.refreshStatus() }
            App(session, onAllow = { request.launch(AndroidNearbyLink.requiredPermissions().toTypedArray()) })
        }
    }

    /** While the app was behind, the person may have turned Bluetooth on or allowed the app in its settings. */
    override fun onResume() {
        super.onResume()
        session.refreshStatus()
    }
}
