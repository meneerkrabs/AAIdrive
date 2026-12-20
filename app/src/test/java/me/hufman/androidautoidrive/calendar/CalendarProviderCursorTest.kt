package me.hufman.androidautoidrive.calendar

import android.content.ContentResolver
import android.content.Context
import android.database.Cursor
import android.provider.CalendarContract
import me.hufman.androidautoidrive.AppSettings
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import org.mockito.Mockito
import org.mockito.kotlin.*
import java.util.GregorianCalendar

@RunWith(Parameterized::class)
class CalendarProviderCursorTest(count: Int) {
	companion object {
		@JvmStatic
		@Parameterized.Parameters(name = "{0} rows")
		fun counts() = listOf(0, 1, 3)
	}

	private val rows = listOf("First", "Second", "Third").take(count)
	private var position = -1
	private val cursor = mock<Cursor> {
		on { moveToFirst() } doAnswer {
			position = 0
			rows.isNotEmpty()
		}
		on { moveToNext() } doAnswer { ++position < rows.size }
	}
	private val resolver = mock<ContentResolver>()
	private val context = mock<Context> { on { contentResolver } doReturn resolver }
	private val settings = mock<AppSettings> { on { get(any()) } doReturn "false" }
	private val provider = CalendarProvider(context, settings)

	@Test
	fun getCalendarsReadsAllRows() {
		whenever(resolver.query(CalendarContract.Calendars.CONTENT_URI, CalendarProvider.CALENDAR_PROJECTION, null, null, null)).thenReturn(cursor)
		whenever(cursor.getString(CalendarProvider.INDEX_CALENDAR_NAME)).thenAnswer { rows[position] }

		assertEquals(rows, provider.getCalendars().map { it.name })
		verify(cursor).close()
	}

	@Test
	fun getEventsReadsAllRows() {
		whenever(cursor.getString(CalendarProvider.INDEX_TITLE)).thenAnswer { rows[position] }
		whenever(cursor.getLong(CalendarProvider.INDEX_BEGIN)).thenReturn(GregorianCalendar(2025, 0, 2, 10, 0).timeInMillis)
		whenever(cursor.getLong(CalendarProvider.INDEX_END)).thenReturn(GregorianCalendar(2025, 0, 2, 11, 0).timeInMillis)
		Mockito.mockStatic(CalendarContract.Instances::class.java).use { instances ->
			instances.`when`<Cursor> {
				CalendarContract.Instances.query(eq(resolver), eq(CalendarProvider.PROJECTION), any(), any())
			}.thenReturn(cursor)

			assertEquals(rows, provider.getEvents(2025, 1, 2).map { it.title })
			verify(cursor).close()
		}
	}
}
