package me.hufman.androidautoidrive.road

import org.junit.Assert.*
import org.junit.Test

class AssistantDestinationTest {
    private fun nav(uri: String) = AssistantDestination.read("android.intent.action.NAVIGATE", uri)

    @Test fun acceptsAddressOrCoordinatesFromGoogleNavigationIntents() {
        assertEquals("Utrecht Centraal", nav("geo:0,0?q=Utrecht+Centraal&mode=d&intent=navigation"))
        assertEquals("Domplein 9, Utrecht", nav("geo:52.10,5.1?q=Domplein%209%2C%20Utrecht"))
        assertEquals("52.09,5.12", nav("geo:52.09,5.12"))
        assertEquals("52.09,5.12", nav("geo:0,0?q=52.09%2C5.12"))
    }

    @Test fun rejectsUnsupportedInstructionsAndDoesNotConvertLinksToSearchQueries() {
        assertNull(AssistantDestination.read("android.intent.action.VIEW", "geo:0,0?q=Amsterdam"))
        for (invalid in listOf("https://example.com", "geo:0,0", "geo:0,0?q=Utrecht&q=Berlin",
            "geo:0,0?q=Utrecht&intent=add_a_stop", "geo:0,0?q=Utrecht&mode=w", "geo:0,0?q=Utrecht&avoid=t",
            "geo:0,0?q=NaN%2C5", "geo:0,0?q=https%3A%2F%2Fexample.com", "geo:0,0?q=%zz",
            "geo:0,0?q=" + "u".repeat(241), "geo:0,0?q=one%0Atwo", "geo:0,0?q=one%EF%BF%BDtwo")) {
            assertNull(invalid, nav(invalid))
        }
    }
}
