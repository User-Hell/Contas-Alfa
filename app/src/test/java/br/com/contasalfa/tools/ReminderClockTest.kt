package br.com.contasalfa.tools

import br.com.contasalfa.backup.isBackupToolSetting
import java.time.ZonedDateTime
import org.junit.Assert.*
import org.junit.Test

class ReminderClockTest {
    @Test fun localTimeIsStrictlyInTheFuture() {
        val now = ZonedDateTime.parse("2026-01-31T08:59:59-03:00")
        val nine = now.plusSeconds(1)
        assertEquals(nine, nextReminder(now, DEFAULT_REMINDER_MINUTE))
        assertEquals(nine.plusDays(1), nextReminder(nine, DEFAULT_REMINDER_MINUTE))
        assertEquals(nine.plusHours(15), nextReminder(nine, 0))
        assertEquals(nine.plusHours(14).plusMinutes(59), nextReminder(nine, 1439))
    }

    @Test fun clockTracksLocalDateAcrossTimeChanges() {
        val now = ZonedDateTime.parse("2026-03-07T09:00:00-05:00[America/New_York]")
        assertEquals(now.plusHours(23), nextReminder(now, 540))
        assertEquals(now.plusDays(1).withHour(3).withMinute(30), nextReminder(now, 150))
    }

    @Test fun backupValidatesClockAndLeadTimeIndependently() {
        for (minute in listOf(0, 540, 1439)) assertTrue(isBackupToolSetting(REMINDER_MINUTE_KEY, minute))
        for (invalid in listOf(-1, 1440, true, "09:00")) assertFalse(isBackupToolSetting(REMINDER_MINUTE_KEY, invalid))
        assertTrue(isBackupToolSetting("leadDays", 30))
        assertFalse(isBackupToolSetting("leadDays", 540))
    }
}
