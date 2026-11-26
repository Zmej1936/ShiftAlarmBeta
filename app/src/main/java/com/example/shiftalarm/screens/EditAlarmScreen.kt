package com.example.shiftalarm.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavController
import com.example.shiftalarm.data.Alarm
import com.example.shiftalarm.data.AlarmRepository
import com.example.shiftalarm.data.ShiftType
import com.example.shiftalarm.utils.AlarmScheduler
import com.example.shiftalarm.utils.ShiftCalculator
import com.example.shiftalarm.viewmodel.AlarmViewModel
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditAlarmScreen(
    navController: NavController,
    viewModel: AlarmViewModel,
    alarmId: Int
) {
    val context = LocalContext.current
    val alarmState = viewModel.getAlarmById(alarmId).collectAsStateWithLifecycle(initialValue = null)
    val alarm = alarmState.value

    var label by remember { mutableStateOf("") }
    var hour by remember { mutableStateOf(8) }
    var minute by remember { mutableStateOf(0) }
    var shiftType by remember { mutableStateOf(ShiftType.WORK_DAY) }
    var blockLength by remember { mutableStateOf(2) }
    var anchorDate by remember { mutableStateOf(LocalDate.now().plusDays(1)) }

    var showTimePicker by remember { mutableStateOf(false) }
    var dropdownExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(alarm) {
        alarm?.let {
            label = it.label
            hour = it.hour
            minute = it.minute
            shiftType = it.shiftType
            blockLength = it.blockLength
            anchorDate = ShiftCalculator.parseAnchor(it.anchorDate, LocalDate.now().plusDays(1))
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Параметры будильника") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                }
            )
        },
        floatingActionButton = {
            Button(
                onClick = {
                    val isNew = alarmId == -1
                    val newId = if (isNew) {
                        (AlarmRepository.alarmsFlow.value.maxOfOrNull { it.id } ?: 0) + 1
                    } else alarmId

                    val alarmToSave = Alarm(
                        id = newId,
                        hour = hour,
                        minute = minute,
                        label = label,
                        shiftType = shiftType,
                        blockLength = blockLength,
                        anchorDate = ShiftCalculator.formatAnchor(anchorDate),
                        isEnabled = alarm?.isEnabled ?: true,
                        soundId = alarm?.soundId
                    )

                    AlarmScheduler(context).scheduleAlarm(alarmToSave)  // проставит nextTriggerDateTime

                    val currentList = AlarmRepository.alarmsFlow.value.toMutableList()
                    val idx = currentList.indexOfFirst { it.id == newId }
                    if (idx != -1) currentList[idx] = alarmToSave else currentList.add(alarmToSave)

                    AlarmRepository.saveAlarms(context, currentList)
                    navController.popBackStack()
                },
                modifier = Modifier.padding(16.dp)
            ) {
                Text("Сохранить", modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp))
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            OutlinedTextField(
                value = label,
                onValueChange = { label = it },
                label = { Text("Название будильника") },
                modifier = Modifier.fillMaxWidth()
            )

            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showTimePicker = true },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Время срабатывания", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = String.format(Locale.US, "%02d:%02d", hour, minute),
                        fontSize = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Цикл смен", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(2, 3, 4).forEach { len ->
                        FilterChip(
                            selected = blockLength == len,
                            onClick = { blockLength = len },
                            label = { Text("$len/$len") }
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Первая смена", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = anchorDate == LocalDate.now(),
                        onClick = { anchorDate = LocalDate.now() },
                        label = { Text("Сегодня") }
                    )
                    FilterChip(
                        selected = anchorDate == LocalDate.now().plusDays(1),
                        onClick = { anchorDate = LocalDate.now().plusDays(1) },
                        label = { Text("Завтра") }
                    )
                }
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { dropdownExpanded = true },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Тип смены", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = when (shiftType) {
                                ShiftType.WORK_DAY -> "Рабочий день"
                                ShiftType.OFF_DAY -> "Выходной день"
                                ShiftType.ALL -> "Каждый день"
                            },
                            fontSize = 16.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                DropdownMenu(
                    expanded = dropdownExpanded,
                    onDismissRequest = { dropdownExpanded = false },
                    modifier = Modifier.fillMaxWidth(0.9f)
                ) {
                    DropdownMenuItem(
                        text = { Text("Рабочий день") },
                        onClick = { shiftType = ShiftType.WORK_DAY; dropdownExpanded = false }
                    )
                    DropdownMenuItem(
                        text = { Text("Выходной день") },
                        onClick = { shiftType = ShiftType.OFF_DAY; dropdownExpanded = false }
                    )
                    DropdownMenuItem(
                        text = { Text("Каждый день") },
                        onClick = { shiftType = ShiftType.ALL; dropdownExpanded = false }
                    )
                }
            }

            val upcoming = ShiftCalculator.upcoming(
                anchor = anchorDate,
                blockLength = blockLength,
                type = shiftType,
                hour = hour,
                minute = minute,
                count = 8
            )
            val dayFormat = remember { DateTimeFormatter.ofPattern("E dd.MM HH:mm", Locale.getDefault()) }

            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text("Ближайшие срабатывания", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Spacer(modifier = Modifier.height(8.dp))
                    upcoming.forEach { moment ->
                        Text(moment.format(dayFormat), fontSize = 14.sp)
                    }
                }
            }
        }
    }

    if (showTimePicker) {
        val timePickerState = rememberTimePickerState(
            initialHour = hour,
            initialMinute = minute,
            is24Hour = true
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    hour = timePickerState.hour
                    minute = timePickerState.minute
                    showTimePicker = false
                }) { Text("OK") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Отмена") }
            },
            text = { TimePicker(state = timePickerState) }
        )
    }
}