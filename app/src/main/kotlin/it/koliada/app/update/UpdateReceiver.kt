package it.koliada.app.update

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.IntentCompat
import androidx.core.graphics.drawable.toBitmap
import it.koliada.app.BuildConfig
import it.koliada.app.MainActivity
import it.koliada.app.R

/** Hears Android's answer to an installation, and wakes up in the new version once it is in place. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ANSWER -> Updater.get(context).onAnswer(
                intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1),
                intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE),
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java),
            )
            // Android closes the app to replace it and does not let it open again by itself: a tap brings it back.
            Intent.ACTION_MY_PACKAGE_REPLACED -> if (Updater.get(context).arrived()) sayUpdated(context)
        }
    }

    private fun sayUpdated(context: Context) {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL, "Aggiornamenti", NotificationManager.IMPORTANCE_DEFAULT).apply { setSound(null, null) })
        val open = PendingIntent.getActivity(context, 0, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK), PendingIntent.FLAG_IMMUTABLE)
        manager.notify(
            NOTIFICATION,
            NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_notify)
                .setLargeIcon(ContextCompat.getDrawable(context, R.mipmap.ic_launcher)?.toBitmap(192, 192))
                .setColor(0xFFF2C94C.toInt())
                .setContentTitle("Koliada è aggiornata")
                .setContentText("Ora hai la versione ${BuildConfig.VERSION_NAME}. Tocca per tornare ai canti")
                .setContentIntent(open).setAutoCancel(true).build(),
        )
    }

    companion object {
        const val ANSWER = "it.koliada.app.INSTALL_ANSWER"
        private const val CHANNEL = "updates"
        private const val NOTIFICATION = 7001

        /** Whoever opens the app from its icon no longer needs the notification. */
        fun clear(context: Context) = context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION)
    }
}
