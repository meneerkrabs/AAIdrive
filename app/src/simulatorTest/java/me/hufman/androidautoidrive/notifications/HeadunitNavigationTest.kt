package me.hufman.androidautoidrive.notifications

import android.app.Notification
import android.graphics.drawable.Drawable
import io.bimmergestalt.idriveconnectkit.rhmi.FocusCallback
import org.mockito.kotlin.any
import org.mockito.kotlin.isA
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import io.bimmergestalt.idriveconnectkit.IDriveConnection
import me.hufman.androidautoidrive.carapp.notifications.NotificationApp
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

/** Opt-in loopback integration with Simulator-kt, never a production head unit.
 * The notification, security service and phone resources are JVM fixtures. The
 * Etch connection, AAIdrive views, simulator rendering and input are exercised.
 */
class HeadunitNavigationTest {
	@Test fun simulatorShowsDirectionsAndOpensDetails() {
		val fixture = NotificationAppTest()
		fixture.setUp()
		with(fixture) {
			// Supply a valid PNG, not the byte-count markers from the recording-server tests.
			val png = File("src/main/res/drawable/ic_notify.png").readBytes()
			whenever(graphicsHelpers.compress(isA<Drawable>(), any(), any(), any(), any())) doReturn png
			whenever(phoneAppResources.getAppName(any())) doReturn "AAIdrive · simulatie"
			val previous = IDriveConnection.mockRemotingServer
			IDriveConnection.mockRemotingServer = null
			whenever(iDriveConnectionStatus.host) doReturn "127.0.0.1"
			whenever(iDriveConnectionStatus.port) doReturn 14006
			try {
				val app = NotificationApp(iDriveConnectionStatus, securityAccess, carAppResources,
					phoneAppResources, graphicsHelpers, carNotificationController, audioPlayer, notificationSettings)
				try {
					val parser = NotificationParser(mock(), phoneAppResources, mock())
					val notification = createNotification("", "300 m", "Rechtsaf naar de teststraat", "ETA 12:45", true, "nl.flitsmeister")
					notification.notification.category = Notification.CATEGORY_NAVIGATION
					val guide = parser.summarizeNotification(notification)
					assertTrue(guide.isNavigation)
					NotificationsState.replaceNotifications(listOf(guide))
					app.notificationListener.onUpdatedList()
					val opened = CountDownLatch(1)
					val details = app.viewDetails.state
					val original = requireNotNull(details.focusCallback)
					details.focusCallback = FocusCallback { focused ->
						original.onFocus(focused)
						if (focused) opened.countDown()
					}
					app.focusTriggerController.focusState(app.viewList.state, true)
					// The UI driver must tap the row on the simulator; do not invoke its callback here.
					assertTrue("No details focus event from simulator", opened.await(60, TimeUnit.SECONDS))
				} finally {
					app.disconnect()
				}
			} finally {
				IDriveConnection.mockRemotingServer = previous
				NotificationsState.notifications.clear()
				fixture.tearDown()
			}
		}
	}
}