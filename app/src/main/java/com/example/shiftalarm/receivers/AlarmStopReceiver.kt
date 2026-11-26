package com.example.shiftalarm.receivers

import android.app.NotificationManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.shiftalarm.data.AlarmStorage
import com.example.shiftalarm.utils.AlarmScheduler

class AlarmStopReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1)
        if (alarmId == -1) return

        context.stopService(Intent(context, AlarmSoundService::class.java))
        context.getSystemService(NotificationManager::class.java).cancel(alarmId + 1000)

        val storage = AlarmStorage(context)
        val alarm = storage.getAlarms().find { it.id == alarmId }

        if (alarm != null && alarm.isEnabled) {
            val scheduler = AlarmScheduler(context)
            scheduler.scheduleAlarm(alarm)   // сам посчитает следующую смену
            storage.updateAlarm(alarm)       // сохранит nextTriggerDateTime
            Log.d("AlarmSched", "ID $alarmId пересчитан на ${alarm.nextTriggerDateTime}")
        } else {
            AlarmScheduler(context).cancelAlarm(alarmId)
            Log.d("AlarmSched", "ID $alarmId удалён — снимаем всё")
        }
    }
}