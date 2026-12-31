package dev.fabesa.moneyhandler

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BuildIdentityTest {
    @Test fun debugUsesSeparatePackage() {
        assertTrue(BuildConfig.DEBUG)
        assertEquals("dev.fabesa.moneyhandler.debug", BuildConfig.APPLICATION_ID)
        assertTrue(BuildConfig.VERSION_CODE > 0)
    }
}
