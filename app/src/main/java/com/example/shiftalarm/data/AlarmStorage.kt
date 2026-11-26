package com.example.shiftalarm.data

import android.content.Context
import android.util.Log
import com.example.shiftalarm.utils.ShiftCalculator
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

class AlarmStorage(context: Context) {

    private val prefs = context.getSharedPreferences("shift_alarm_prefs", Context.MODE_PRIVATE)

    fun getAlarms(): List<Alarm> {
        val jsonString = prefs.getString("alarms_json", null) ?: return emptyList()
        val list = mutableListOf<Alarm>()
        try {
            val jsonArray = JSONArray(jsonString)
            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)

                val rawAnchor = if (obj.has("anchorDate")) {
                    obj.optString("anchorDate", "")
                } else {
                    obj.optString("startDate", "")
                }
                val anchor = if (rawAnchor.isBlank() || rawAnchor == LEGACY_DEFAULT_DATE) {
                    ShiftCalculator.formatAnchor(LocalDate.now())
                } else {
                    rawAnchor
                }

                val shiftType = try {
                    ShiftType.valueOf(obj.getString("shiftType"))
                } catch (e: Exception) {
                    ShiftType.WORK_DAY
                }

                val rawSound = obj.optString("soundId", "")

                list.add(
                    Alarm(
                        id = obj.getInt("id"),
                        hour = obj.getInt("hour"),
                        minute = obj.getInt("minute"),
                        label = obj.getString("label"),
                        shiftType = shiftType,
                        blockLength = obj.optInt("blockLength", obj.optInt("shiftCycle", 2)).coerceIn(1, 14),
                        anchorDate = anchor,
                        isEnabled = obj.optBoolean("isEnabled", true),
                        nextTriggerDateTime = obj.optString("nextTriggerDateTime", ""),
                        soundId = if (rawSound.isBlank()) null else rawSound
                    )
                )
            }
        } catch (e: Exception) {
            Log.e("AlarmStorage", "Ошибка чтения JSON: ${e.message}")
        }
        return list
    }

    fun saveAlarms(alarms: List<Alarm>) {
        val jsonArray = JSONArray()
        alarms.forEach { alarm ->
            val obj = JSONObject().apply {
                put("id", alarm.id)
                put("hour", alarm.hour)
                put("minute", alarm.minute)
                put("label", alarm.label)
                put("isEnabled", alarm.isEnabled)
                put("shiftType", alarm.shiftType.name)
                put("blockLength", alarm.blockLength)
                put("anchorDate", alarm.anchorDate ?: ShiftCalculator.formatAnchor(LocalDate.now()))
                put("nextTriggerDateTime", alarm.nextTriggerDateTime ?: "")
                put("soundId", alarm.soundId ?: "")
            }
            jsonArray.put(obj)
        }
        prefs.edit().putString("alarms_json", jsonArray.toString()).commit()
        Log.d("AlarmStorage", "JSON сохранён, записей: ${alarms.size}")
    }

    fun updateAlarm(alarm: Alarm) {
        val current = getAlarms().toMutableList()
        val index = current.indexOfFirst { it.id == alarm.id }
        if (index != -1) {
            current[index] = alarm
            saveAlarms(current)
        }
    }

    private companion object {
        // Хардкод-заглушка прежних версий: это не дата, выбранная пользователем
        const val LEGACY_DEFAULT_DATE = "2026-05-20"
    }
}