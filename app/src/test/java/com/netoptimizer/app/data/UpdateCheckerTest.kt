package com.netoptimizer.app.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCheckerTest {
    @Test
    fun compareVersions_handlesPrefixesAndSuffixes() {
        assertEquals(0, UpdateChecker.compareVersions("v2.5.0", "2.5.0-premium"))
        assertEquals(0, UpdateChecker.compareVersions("2.5", "2.5.0"))
        assertTrue(UpdateChecker.compareVersions("2.5.0", "2.4.9") > 0)
        assertTrue(UpdateChecker.compareVersions("2.4.0", "2.5.0") < 0)
        assertTrue(UpdateChecker.compareVersions("2.10.0", "2.9.9") > 0)
        assertTrue(UpdateChecker.compareVersions("3.0.0", "2.99.99") > 0)
        assertEquals(0, UpdateChecker.compareVersions("2.5.0", "not-a-version"))
    }

    @Test
    fun isNewer_onlyTrueWhenLatestIsGreater() {
        assertTrue(UpdateChecker.isNewer("v2.5.0", "2.4.0-premium"))
        assertFalse(UpdateChecker.isNewer("v2.5.0", "2.5.0-premium"))
        assertFalse(UpdateChecker.isNewer("v2.4.0", "2.5.0-premium"))
        assertFalse(UpdateChecker.isNewer("v2.4.0", "2.5.0"))
    }
}
