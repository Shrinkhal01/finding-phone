package app.findingphone

import org.junit.Assert.assertEquals
import org.junit.Test

class HealthTest {
    private fun h(paired: Boolean = true, perm: Boolean = true, link: LinkState = LinkState.READY, since: Long? = 5L) =
        Health.evaluate(paired, perm, link, since)

    @Test fun readyShowsSince() = assertEquals(Health.Ready(5L), h())
    @Test fun notPairedComesFirst() = assertEquals(Health.NotPaired, h(paired = false, perm = false))
    @Test fun missingPermission() = assertEquals(Health.NeedsBluetoothPermission, h(perm = false))
    @Test fun bluetoothOff() = assertEquals(Health.BluetoothOff, h(link = LinkState.BLUETOOTH_OFF, since = null))
    @Test fun serviceNotRunning() = assertEquals(Health.NotRunning, h(link = LinkState.NOT_RUNNING, since = null))
    @Test fun broadcastFailureIsNotReady() = assertEquals(Health.NotBroadcasting, h(link = LinkState.ADVERTISE_FAILED, since = 5L))
    @Test fun readyWithoutTimeIsNotClaimed() = assertEquals(Health.NotRunning, h(since = null))
}
