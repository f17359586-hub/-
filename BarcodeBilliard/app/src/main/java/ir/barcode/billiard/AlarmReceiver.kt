package ir.barcode.billiard

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.RingtoneManager
import org.json.JSONArray

/** زمان‌بندی آلارم‌های بومی برای میزهایی که تایمرشان در حال اجراست (حتی وقتی برنامه در پس‌زمینه است). */
object Alarms {
    private const val PREFS = "alarms"

    private fun pending(ctx: Context, i: Int, name: String): PendingIntent {
        val intent = Intent(ctx, AlarmReceiver::class.java).putExtra("i", i).putExtra("n", name)
        return PendingIntent.getBroadcast(ctx, 100 + i, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    fun sync(ctx: Context, json: String) {
        val am = ctx.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val prefs = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val old = prefs.getStringSet("ids", emptySet()) ?: emptySet()
        val arr = JSONArray(json)
        val now = System.currentTimeMillis()
        val keep = HashSet<String>()
        val show = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        for (k in 0 until arr.length()) {
            val o = arr.getJSONObject(k)
            val i = o.getInt("i")
            val at = o.getLong("at")
            if (at <= now) continue
            keep.add(i.toString())
            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pending(ctx, i, o.optString("n", "")))
        }
        for (id in old) if (id !in keep) am.cancel(pending(ctx, id.toInt(), ""))
        prefs.edit().putStringSet("ids", keep).apply()
    }
}

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (MainActivity.foreground) return            // وقتی برنامه باز است خود صفحه زنگ می‌زند
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channel = "table_alarm"
        val sound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        val ch = NotificationChannel(channel, "پایان زمان میز", NotificationManager.IMPORTANCE_HIGH).apply {
            setSound(
                sound,
                AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()
            )
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 500, 250, 500, 250, 800)
        }
        nm.createNotificationChannel(ch)
        val open = PendingIntent.getActivity(
            ctx, 0, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val name = intent.getStringExtra("n").orEmpty()
        val n = Notification.Builder(ctx, channel)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("⏰ زمان بازی تمام شد")
            .setContentText(name)
            .setCategory(Notification.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(open)
            .build()
        nm.notify(1000 + intent.getIntExtra("i", 0), n)
    }
}
