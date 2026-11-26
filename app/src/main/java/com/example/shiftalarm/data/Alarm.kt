package com.example.shiftalarm.data

data class Alarm(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val label: String,
    val shiftType: ShiftType,
    val blockLength: Int = 2,          // 2 = 2/2, 3 = 3/3
    val anchorDate: String? = null,    // ПЕРВЫЙ рабочий день блока, yyyy-MM-dd
    val isEnabled: Boolean = true,
    var nextTriggerDateTime: String? = null,
    val soundId: String? = null        // задел под платные мелодии
)