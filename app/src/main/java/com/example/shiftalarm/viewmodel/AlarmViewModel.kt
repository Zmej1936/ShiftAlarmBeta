package com.example.shiftalarm.viewmodel

import android.app.Application
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.shiftalarm.data.Alarm
import com.example.shiftalarm.data.AlarmRepository
import com.example.shiftalarm.receivers.AlarmSoundService
import com.example.shiftalarm.utils.AlarmScheduler
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

class AlarmViewModel(application: Application) : AndroidViewModel(application) {

    private val context: Context = application.applicationContext
    private val scheduler = AlarmScheduler(context)

    val alarms: StateFlow<List<Alarm>> = AlarmRepository.alarmsFlow

    fun getAlarmById(id: Int): Flow<Alarm?> =
        flowOf(AlarmRepository.alarmsFlow.value.find { it.id == id })

    fun insertAlarm(alarm: Alarm) {
        viewModelScope.launch {
            val currentList = AlarmRepository.alarmsFlow.value.toMutableList()
            val index = currentList.indexOfFirst { it.id == alarm.id }
            if (index != -1) currentList[index] = alarm else currentList.add(alarm)

            scheduler.cancelAlarm(alarm.id)
            if (alarm.isEnabled) scheduler.scheduleAlarm(alarm)   // сначала планируем...

            AlarmRepository.saveAlarms(context, currentList)      // ...потом сохраняем nextTriggerDateTime
        }
    }

    fun deleteAlarm(alarm: Alarm) {
        viewModelScope.launch {
            context.stopService(Intent(context, AlarmSoundService::class.java))
            context.getSystemService(NotificationManager::class.java).cancel(alarm.id + 1000)
            scheduler.cancelAlarm(alarm.id)                       // снимет и основной PI, и snooze

            val currentList = AlarmRepository.alarmsFlow.value.filterNot { it.id == alarm.id }
            AlarmRepository.saveAlarms(context, currentList)
        }
    }

    fun updateAlarmEnabled(alarm: Alarm, isEnabled: Boolean) {
        viewModelScope.launch {
            val updated = alarm.copy(isEnabled = isEnabled)
            if (isEnabled) {
                scheduler.scheduleAlarm(updated)
            } else {
                scheduler.cancelAlarm(updated.id)
            }
            AlarmRepository.updateAlarm(context, updated)
        }
    }
}