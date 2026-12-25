package it.koliada.app

import android.Manifest
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import it.koliada.app.ui.KoliadaApp
import it.koliada.app.update.UpdateReceiver
import it.koliada.app.update.Updater

class MainActivity : ComponentActivity() {
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) {}

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // The app is always dark, whatever the phone theme: the clock and the status icons must be light.
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        if (Build.VERSION.SDK_INT >= 33) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        setContent { KoliadaApp() }
    }

    override fun onResume() {
        super.onResume()
        UpdateReceiver.clear(this)
        Updater.get(this).onResume()
    }

    override fun onPause() {
        Updater.get(this).onPause()
        super.onPause()
    }
}
