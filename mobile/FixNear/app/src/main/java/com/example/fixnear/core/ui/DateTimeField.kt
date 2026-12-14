package com.example.fixnear.core.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import java.time.OffsetDateTime

/** Người dùng chọn giờ địa phương; API nhận ISO kèm offset để tránh nhầm UTC. */
class DateTimeField(screen: FeatureScreen, title: String, initial: OffsetDateTime) {
    var value: OffsetDateTime =
        screen.savedValue("date.$title")?.let {
            runCatching { OffsetDateTime.parse(it) }.getOrNull()
        } ?: initial
        private set

    private val button = screen.action("$title: ${format()}") {}

    init {
        button.setOnClickListener {
            DatePickerDialog(
                    screen,
                    { _, y, m, d ->
                        TimePickerDialog(
                                screen,
                                { _, h, min ->
                                    value =
                                        value
                                            .withDayOfMonth(1)
                                            .withYear(y)
                                            .withMonth(m + 1)
                                            .withDayOfMonth(d)
                                            .withHour(h)
                                            .withMinute(min)
                                            .withSecond(0)
                                            .withNano(0)
                                    screen.rememberValue("date.$title", value.toString())
                                    button.text = "$title: ${format()}"
                                },
                                value.hour,
                                value.minute,
                                true,
                            )
                            .show()
                    },
                    value.year,
                    value.monthValue - 1,
                    value.dayOfMonth,
                )
                .show()
        }
    }

    private fun format() =
        value.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm"))
}
