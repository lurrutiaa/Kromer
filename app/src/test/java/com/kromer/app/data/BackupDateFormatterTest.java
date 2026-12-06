package com.kromer.app.data;

import static org.junit.Assert.assertEquals;
import org.junit.Test;

public class BackupDateFormatterTest {
    @Test public void convertsUtcToElSalvadorTime() {
        assertEquals("6 Dic 2026 - 1:13 PM",
            BackupDateFormatter.format("2026-12-06T19:13:00+00:00"));
    }

    @Test public void respectsSourceOffsetAndMidnight() {
        assertEquals("1 Dic 2026 - 12:05 AM",
            BackupDateFormatter.format("2026-12-01T08:05:00+02:00"));
    }
}
