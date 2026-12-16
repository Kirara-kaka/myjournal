package com.myjournal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class EntryDatePickerTest {
    @Test
    fun pickerSelectionUsesUtcCalendarDay() {
        val day = LocalDate.of(2024, 2, 29)
        val millis = Instant.parse("2024-02-29T00:00:00Z").toEpochMilli()
        assertEquals(millis, day.toEntryPickerMillis())
        assertEquals(day, entryPickerSelection(millis, day))
    }

    @Test
    fun pickerSelectionHandlesDatesBeforeUnixEpoch() {
        val day = LocalDate.of(1900, 1, 1)
        val millis = Instant.parse("1900-01-01T00:00:00Z").toEpochMilli()
        assertEquals(millis, day.toEntryPickerMillis())
        assertEquals(day, entryPickerSelection(millis, LocalDate.of(2026, 12, 16)))
    }

    @Test
    fun pickerSelectionRejectsEmptyOrFutureDate() {
        val today = LocalDate.of(2026, 12, 16)
        assertNull(entryPickerSelection(null, today))
        assertNull(entryPickerSelection(today.plusDays(1).toEntryPickerMillis(), today))
    }
}
