package com.purenica.wirdi

import org.junit.Assert.*
import org.junit.Test
import java.time.*

class WirdPolicyTest {
    @Test fun urgentDoesNotCrossLocalMidnight() {
        assertFalse(WirdPolicy.allowed("2026-12-06",null,false,"2026-12-05",2000,1000))
    }
    @Test fun urgentExpiresAtBoundary() {
        assertFalse(WirdPolicy.allowed("2026-12-05",null,false,"2026-12-05",1000,1000))
        assertTrue(WirdPolicy.allowed("2026-12-05",null,false,"2026-12-05",1001,1000))
    }
    @Test fun declarationExpiresNextDay() {
        assertTrue(WirdPolicy.allowed("2026-12-05","2026-12-05",false,null,0,1000))
        assertFalse(WirdPolicy.allowed("2026-12-06","2026-12-05",false,null,0,1000))
    }
    @Test fun suspensionAlwaysAllowsAccess() {
        assertTrue(WirdPolicy.allowed("2026-12-05",null,true,null,0,1000))
    }
    @Test fun dateUsesSelectedZoneAcrossMidnight() {
        val zone=ZoneId.of("Africa/Casablanca")
        val day=LocalDate.of(2026,12,6)
        val midnight=day.atStartOfDay(zone).toInstant()
        assertEquals("2026-12-06",WirdPolicy.today(Clock.fixed(midnight,zone)))
        assertEquals("2026-12-05",WirdPolicy.today(Clock.fixed(midnight.minusSeconds(1),zone)))
        assertEquals("2026-12-05",WirdPolicy.today(Clock.fixed(Instant.parse("2026-12-05T23:30:00Z"),ZoneOffset.UTC)))
    }
}
