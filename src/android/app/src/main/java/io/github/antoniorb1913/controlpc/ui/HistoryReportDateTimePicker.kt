package io.github.antoniorb1913.controlpc.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Context
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

internal fun pickHistoryReportDateTime(
    context: Context,
    initialMillis: Long,
    onPicked: (Long) -> Unit,
) {
    val zoneId = ZoneId.systemDefault()
    val initial = Instant.ofEpochMilli(initialMillis).atZone(zoneId)
    val dateDialog =
        DatePickerDialog(
            context,
            { _, year, month, dayOfMonth ->
                TimePickerDialog(
                    context,
                    { _, hourOfDay, minute ->
                        val picked =
                            LocalDateTime
                                .of(year, month + 1, dayOfMonth, hourOfDay, minute)
                                .atZone(zoneId)
                                .toInstant()
                                .toEpochMilli()
                        onPicked(picked)
                    },
                    initial.hour,
                    initial.minute,
                    true,
                ).show()
            },
            initial.year,
            initial.monthValue - 1,
            initial.dayOfMonth,
        )
    dateDialog.datePicker.maxDate = System.currentTimeMillis()
    dateDialog.show()
}
