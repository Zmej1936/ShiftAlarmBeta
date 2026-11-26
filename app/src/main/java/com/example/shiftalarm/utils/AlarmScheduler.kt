package com.example.shiftalarm.utils

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.util.Log
import com.example.shiftalarm.MainActivity
import com.example.shiftalarm.data.Alarm
import com.example.shiftalarm.data.AlarmStorage
import com.example.shiftalarm.receivers.AlarmReceiver
import java.time.format.DateTimeFormatter

class AlarmScheduler(private val context: Context) {

    private val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private val prefs = context.getSharedPreferences("shift_alarm_prefs", Context.MODE_PRIVATE)
    private val display = DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm")

    companion object {
        const val ACTION_FIRE = "com.example.shiftalarm.ACTION_FIRE"
        const val EXTRA_ALARM_ID = "alarm_id"
        const val EXTRA_IS_SNOOZE = "is_snooze"
        const val SNOOZE_OFFSET = 5000
        const val SNOOZE_MINUTES = 10

        private const val KEY_LEGACY_SWEEP = "legacy_sweep_done"
    }

    /**
     * Идентичность PendingIntent = requestCode + filterEquals(action, data, type, class).
     * Поэтому интент строится ТОЛЬКО здесь: ни в одном другом файле не должно быть
     * своего Intent(context, AlarmReceiver::class.java) для тех же будильников.
     */
    private fun fireIntent(alarmId: Int): Intent =
        Intent(context, AlarmReceiver::class.java).apply {
            action = ACTION_FIRE
            data = Uri.parse("alarm://$alarmId")
        }

    private fun firePendingIntent(alarmId: Int, requestCode: Int, flags: Int): PendingIntent =
        PendingIntent.getBroadcast(
            context, requestCode, fireIntent(alarmId), flags or PendingIntent.FLAG_IMMUTABLE
        )

    fun scheduleAlarm(alarm: Alarm): Boolean {
        if (!alarm.isEnabled) {
            cancelAlarm(alarm.id)
            return false
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !alarmManager.canScheduleExactAlarms()) {
            Log.e("AlarmScheduler", "Нет разрешения на точные будильники, ID ${alarm.id}")
            return false
        }

        val trigger = ShiftCalculator.nextTrigger(
            anchor = ShiftCalculator.parseAnchor(alarm.anchorDate),
            blockLength = alarm.blockLength,
            type = alarm.shiftType,
            hour = alarm.hour,
            minute = alarm.minute
        )
        val millis = trigger.toInstant().toEpochMilli()
        val pending = firePendingIntent(alarm.id, alarm.id, PendingIntent.FLAG_UPDATE_CURRENT)

        alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(millis, showIntent(alarm.id)), pending)
        alarm.nextTriggerDateTime = trigger.format(display)
        Log.d("AlarmScheduler", "ID ${alarm.id} «${alarm.label}» → ${alarm.nextTriggerDateTime}")
        return true
    }

    fun cancelAlarm(alarmId: Int) {
        cancelSnooze(alarmId)
        val scheduled = firePendingIntent(alarmId, alarmId, PendingIntent.FLAG_NO_CREATE) ?: return
        alarmManager.cancel(scheduled)
        scheduled.cancel()
        Log.d("AlarmScheduler", "Отменён будильник ID $alarmId")
    }

    fun scheduleSnooze(alarmId: Int, minutes: Int = SNOOZE_MINUTES) {
        val at = System.currentTimeMillis() + minutes * 60_000L
        val pending = firePendingIntent(alarmId, alarmId + SNOOZE_OFFSET, PendingIntent.FLAG_UPDATE_CURRENT)
        alarmManager.setAlarmClock(AlarmManager.AlarmClockInfo(at, showIntent(alarmId)), pending)
        Log.d("AlarmScheduler", "ID $alarmId отложен на $minutes мин")
    }

    fun cancelSnooze(alarmId: Int) {
        val snoozed = firePendingIntent(alarmId, alarmId + SNOOZE_OFFSET, PendingIntent.FLAG_NO_CREATE) ?: return
        alarmManager.cancel(snoozed)
        snoozed.cancel()
    }

    fun rescheduleAllAlarms() {
        val storage = AlarmStorage(context)
        storage.getAlarms().forEach { alarm ->
            if (alarm.isEnabled) {
                scheduleAlarm(alarm)
                storage.updateAlarm(alarm)
            } else {
                cancelAlarm(alarm.id)
            }
        }
        runLegacySweepOnce()
    }

    /**
     * Одноразовая зачистка PendingIntent старых версий. Новые PI всегда содержат
     * action = ACTION_FIRE, поэтому от старых (без action) они отличаются и в выборку не попадут.
     */
    private fun runLegacySweepOnce() {
        if (prefs.getBoolean(KEY_LEGACY_SWEEP, false)) return
        val receiver = AlarmReceiver::class.java
        val requestCodes = (0..100) + (5000..5100)

        requestCodes.forEach { code ->
            listOf(
                Intent(context, receiver),
                Intent(context, receiver).apply { data = Uri.parse("alarm://$code") }
            ).forEach { legacy ->
                val old = PendingIntent.getBroadcast(
                    context, code, legacy, PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )
                if (old != null) {
                    alarmManager.cancel(old)
                    old.cancel()
                }
            }
        }

        prefs.edit().putBoolean(KEY_LEGACY_SWEEP, true).apply()
        Log.d("AlarmScheduler", "Одноразовая зачистка старых PendingIntent выполнена")
    }

    private fun showIntent(alarmId: Int): PendingIntent =
        PendingIntent.getActivity(
            context,
            alarmId,
            Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_ALARM_ID, alarmId)
                putExtra("is_alarm_trigger", true)
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}