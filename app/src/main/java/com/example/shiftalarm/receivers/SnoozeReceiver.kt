package com.example.shiftalarm.receivers

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.shiftalarm.data.AlarmStorage
import com.example.shiftalarm.utils.AlarmScheduler

/**
 * «Отложить» — перенос ОДНОГО срабатывания на 10 минут.
 * Основное расписание, якорь цикла и данные в хранилище не меняются:
 * отдельный PendingIntent с requestCode = alarmId + SNOOZE_OFFSET живёт рядом с основным.
 */
class SnoozeReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1)
        if (alarmId == -1) return

        // Замолчать: звук, вибрация, уведомление. Основной алярм остаётся взведённым.
        context.stopService(Intent(context, AlarmSoundService::class.java))
        context.getSystemService(NotificationManager::class.java).cancel(alarmId + 1000)

        val alarm = AlarmStorage(context).getAlarms().find { it.id == alarmId }
        if (alarm == null || !alarm.isEnabled) {
            Log.d("AlarmSched", "ID $alarmId удалён/выключен — откладывать нечего")
            AlarmScheduler(context).cancelSnooze(alarmId)
            return
        }

        AlarmScheduler(context).scheduleSnooze(alarmId)
    }
}