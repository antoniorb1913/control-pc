package io.github.antoniorb1913.controlpc

import org.junit.Assert.assertEquals
import org.junit.Test

class AppContractTest {
    @Test
    fun apiVersionIsV1() {
        assertEquals("v1", AppContract.API_VERSION)
    }
}
