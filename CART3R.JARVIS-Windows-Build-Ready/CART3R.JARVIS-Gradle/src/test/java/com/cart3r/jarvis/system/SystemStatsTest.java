package com.cart3r.jarvis.system;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SystemStatsTest {

    @Test
    void snapshotValuesAreWithinRange() {
        SystemStats.Snapshot s = SystemStats.snapshot();
        assertTrue(s.cpu() >= 0 && s.cpu() <= 1);
        assertTrue(s.memory() >= 0 && s.memory() <= 1);
        assertTrue(s.totalMb() > 0);
    }

    @Test
    void spokenSummaryMentionsBothFigures() {
        String text = SystemStats.spoken(new SystemStats.Snapshot(0.25, 0.5, 4096, 8192));
        assertTrue(text.contains("25 percent"));
        assertTrue(text.contains("50 percent"));
    }
}
