package com.talhaluxury.talhakhata.data.local

import androidx.room.TypeConverter
import java.time.LocalDate
import java.time.LocalTime

/** Dates and times are stored as numbers, so they sort and compare correctly in SQL. */
class Converters {
    @TypeConverter fun fromDate(value: LocalDate): Long = value.toEpochDay()
    @TypeConverter fun toDate(value: Long): LocalDate = LocalDate.ofEpochDay(value)
    @TypeConverter fun fromTime(value: LocalTime): Int = value.toSecondOfDay()
    @TypeConverter fun toTime(value: Int): LocalTime = LocalTime.ofSecondOfDay(value.toLong())
}
