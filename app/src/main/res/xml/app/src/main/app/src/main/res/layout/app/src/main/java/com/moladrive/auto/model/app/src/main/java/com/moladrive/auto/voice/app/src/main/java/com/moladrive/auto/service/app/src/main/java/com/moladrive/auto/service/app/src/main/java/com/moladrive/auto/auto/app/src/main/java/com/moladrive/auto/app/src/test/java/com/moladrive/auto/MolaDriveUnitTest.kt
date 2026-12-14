package com.moladrive.auto

import com.moladrive.auto.model.DriveState
import com.moladrive.auto.model.DrivingRuleMode
import com.moladrive.auto.service.MolaEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test

class MolaDriveUnitTest {

    @Before
    fun resetEngine() {
        MolaEngine.stopAndReset()
    }

    @Test
    fun `120 dakika surus tamamlandiginda mola uyarisi tetiklenir`() {
        MolaEngine.startDriving()
        assertEquals(DriveState.DRIVING, MolaEngine.status.value.state)

        var lastAlert: String? = null
        // 120 dakika = 7200 saniye simule et
        repeat(7200) {
            val alert = MolaEngine.tickOneSecond()
            if (alert != null) {
                lastAlert = alert
            }
        }

        assertEquals(DriveState.BREAK_REQUIRED, MolaEngine.status.value.state)
        assertEquals(0, MolaEngine.status.value.remainingDriveMinutes)
        assertNotNull(lastAlert)
    }

    @Test
    fun `ticari takograf modu 270 dakika limitine gecer`() {
        MolaEngine.toggleRuleMode()
        assertEquals(DrivingRuleMode.COMMERCIAL_TACHO, MolaEngine.status.value.ruleMode)
        assertEquals(270, MolaEngine.status.value.remainingDriveMinutes)
    }
}
