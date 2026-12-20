package me.hufman.androidautoidrive.connections

import me.hufman.androidautoidrive.connections.ConnectionRecovery.Companion.ACTION_START
import me.hufman.androidautoidrive.connections.ConnectionRecovery.Companion.ACTION_STOP
import me.hufman.androidautoidrive.connections.ConnectionRecovery.Command
import org.junit.Assert.*
import org.junit.Test

class ConnectionRecoveryTest {
	private val recovery = ConnectionRecovery()

	@Test fun stickyRestartStartsConnectionButMalformedCommandsDoNot() {
		assertEquals(Command.IGNORE, recovery.command(""))
		assertEquals(Command.IGNORE, recovery.command("unknown"))
		assertEquals(Command.START, recovery.command(null))
		assertTrue(recovery.beginProbe())
	}

	@Test fun repeatedSignalsDoNotRestartTheProbeWindow() {
		assertEquals(Command.START, recovery.command(ACTION_START))
		assertTrue(recovery.beginProbe())
		assertEquals(Command.REFRESH, recovery.command(ACTION_START))
		assertFalse(recovery.beginProbe())
		assertFalse(recovery.extendProbe(false))
	}

	@Test fun eachStableConnectionRestoresOneBluetoothExtension() {
		recovery.command(ACTION_START)
		repeat(2) {
			assertTrue(recovery.beginProbe())
			assertTrue(recovery.extendProbe(true))
			assertFalse(recovery.extendProbe(true))
			recovery.connected()
			assertFalse(recovery.probing)
		}
	}

	@Test fun linkArrivingAtDeadlineGetsOnlyOneDebouncePeriod() {
		recovery.command(ACTION_START)
		recovery.beginProbe()
		assertTrue(recovery.allowDebounce(true))
		assertFalse(recovery.beginProbe())
		assertFalse(recovery.allowDebounce(true))
		recovery.connected()
		assertFalse(recovery.allowDebounce(true))
		recovery.beginProbe()
		assertFalse(recovery.allowDebounce(false))
		assertTrue(recovery.allowDebounce(true))
	}

	@Test fun usbAndRecoveringGatewayGetOnlyOneExtension() {
		recovery.command(ACTION_START)
		recovery.beginProbe()
		assertFalse(recovery.extendProbe(false, false, true)) // just opening the app
		assertTrue(recovery.extendProbe(false, true, false))
		assertFalse(recovery.extendProbe(true, true, false))
		recovery.connected()
		recovery.beginProbe()
		assertTrue(recovery.extendProbe(false, false, true))
		assertFalse(recovery.extendProbe(false, false, true))
		recovery.stop()
		recovery.command(ACTION_START)
		recovery.beginProbe()
		assertFalse(recovery.extendProbe(false, false, true))
	}

	@Test fun stickyGatewayCanRecoverWithoutBluetooth() {
		recovery.command(null)
		recovery.beginProbe()
		assertFalse(recovery.extendProbe(false, false, false))
		assertTrue(recovery.extendProbe(false, false, true))
		assertFalse(recovery.extendProbe(false, false, true))
	}

	@Test fun stopCancelsRecoveryUntilExplicitStart() {
		recovery.command(ACTION_START)
		recovery.beginProbe()
		assertEquals(Command.STOP, recovery.command(ACTION_STOP))
		assertFalse(recovery.probing)
		assertFalse(recovery.beginProbe())
		assertFalse(recovery.extendProbe(true))
		assertEquals(Command.IGNORE, recovery.command(null))
		assertEquals(Command.START, recovery.command(ACTION_START))
		assertTrue(recovery.beginProbe())
	}
}
