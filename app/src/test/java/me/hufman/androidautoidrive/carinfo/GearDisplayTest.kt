package me.hufman.androidautoidrive.carinfo

import com.google.gson.JsonObject
import io.bimmergestalt.idriveconnectkit.CDS
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.test.runTest
import me.hufman.androidautoidrive.CarInformation
import me.hufman.androidautoidrive.cds.CDSDataProvider
import me.hufman.androidautoidrive.cds.CDSMetrics
import org.junit.Assert.assertEquals
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock

class GearDisplayTest {
	@Test fun gearIsIndependentOfDriveModeAndInvalidUpdatesClearIt() = runTest {
		val data = CDSDataProvider()
		val car = mock<CarInformation> {
			on { cdsData } doReturn data
			on { cachedCdsData } doReturn data
		}
		val labels = mutableListOf<String>()
		val job = CDSMetrics(car).drivingGearName.onEach { labels.add(it) }.launchIn(this)
		testScheduler.runCurrent()
		fun gear(value: Number?) {
			val update = JsonObject().apply { if (value != null) addProperty("gear", value) }
			data.onPropertyChangedEvent(CDS.DRIVING.GEAR, update)
			testScheduler.runCurrent()
		}
		gear(7)
		data.onPropertyChangedEvent(CDS.DRIVING.MODE, JsonObject().apply { addProperty("mode", 5) })
		testScheduler.runCurrent()
		gear(8)
		gear(0)
		gear(2)
		gear(null)
		gear(5.5)
		job.cancel()
		assertEquals(listOf("3", "4", "-", "R", "-", "-"), labels)
	}
}
