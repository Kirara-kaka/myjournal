package com.myjournal

import java.time.LocalDate
import java.time.YearMonth

internal fun homeDates(entries: List<JournalEntry>, filter: String?): Map<YearMonth, Map<LocalDate, List<JournalEntry>>> =
    entries.asSequence()
        .filter { filter == null || filter in it.tags }
        .groupBy { YearMonth.from(it.date) }
        .mapValues { (_, monthEntries) -> monthEntries.groupBy(JournalEntry::date) }
