package com.talhaluxury.talhakhata.core

import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object DateTimeFormats {
    private val date = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)
    private val time = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)

    fun date(value: LocalDate): String = value.format(date)
    fun time(value: LocalTime): String = value.format(time)
}
