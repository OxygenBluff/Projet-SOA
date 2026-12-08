package com.biolab.ticketing.policy;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import com.biolab.ticketing.ws.Permission;

class ClearancePolicyTest {

    @Test
    void readIsAllowedForEveryone() {
        for (int level = 1; level <= 3; level++) {
            assertTrue(ClearancePolicy.allows(level, Permission.READ));
        }
    }

    @Test
    void writeNeedsLevelTwo() {
        assertFalse(ClearancePolicy.allows(1, Permission.WRITE));
        assertTrue(ClearancePolicy.allows(2, Permission.WRITE));
        assertTrue(ClearancePolicy.allows(3, Permission.WRITE));
    }

    @Test
    void exportNeedsLevelThree() {
        assertFalse(ClearancePolicy.allows(1, Permission.EXPORT));
        assertFalse(ClearancePolicy.allows(2, Permission.EXPORT));
        assertTrue(ClearancePolicy.allows(3, Permission.EXPORT));
    }

    @Test
    void durationIsClampedToTheMaximumOfTheLevel() {
        assertEquals(5, ClearancePolicy.clampDuration(1, 60));
        assertEquals(15, ClearancePolicy.clampDuration(2, 60));
        assertEquals(30, ClearancePolicy.clampDuration(3, 60));
        assertEquals(3, ClearancePolicy.clampDuration(1, 3));
        assertEquals(1, ClearancePolicy.clampDuration(3, 0));
        assertEquals(1, ClearancePolicy.clampDuration(3, -10));
    }
}
