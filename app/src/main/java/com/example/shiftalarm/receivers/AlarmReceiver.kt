package com.example.shiftalarm.receivers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.shiftalarm.data.AlarmStorage
import com.example.shiftalarm.utils.AlarmScheduler
import com.example.shiftalarm.utils.ShiftCalculator
import java.time.LocalDate

class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val alarmId = intent.getIntExtra(AlarmScheduler.EXTRA_ALARM_ID, -1)
            .takeIf { it != -1 }
            ?: intent.data?.lastPathSegment?.toIntOrNull()
            ?: return

        val alarm = AlarmStorage(context).getAlarms().find { it.id == alarmId }
        if (alarm == null || !alarm.isEnabled) {
            Log.d("AlarmSched", "ID $alarmId удалён или выключен — не звеним")
            AlarmScheduler(context).cancelAlarm(alarmId)
            return
        }

        val isSnooze = intent.getBooleanExtra(AlarmScheduler.EXTRA_IS_SNOOZE, false)
        if (!isSnooze) {
            val anchor = ShiftCalculator.parseAnchor(alarm.anchorDate)
            if (!ShiftCalculator.matches(LocalDate.now(), anchor, alarm.blockLength, alarm.shiftType)) {
                Log.d("AlarmSched", "ID $alarmId: сегодня не та смена, переносим")
                AlarmScheduler(context).scheduleAlarm(alarm)
                return
            }
        }

        val serviceIntent = Intent(context, AlarmSoundService::class.java).apply {
            putExtra(AlarmScheduler.EXTRA_ALARM_ID, alarmId)
            putExtra("label", alarm.label)
            putExtra("hour", alarm.hour)
            putExtra("minute", alarm.minute)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.startForegroundService(serviceIntent)
        } else {
            context.startService(serviceIntent)
        }
    }
}