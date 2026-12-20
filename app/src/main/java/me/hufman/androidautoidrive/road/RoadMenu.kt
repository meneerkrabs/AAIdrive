package me.hufman.androidautoidrive.road

internal enum class RoadAction {
	REPEAT, VOICE, COURSE, STOP, ALTERNATIVE, PLAY, PAUSE, NEXT, PREVIOUS, DESTINATION, EXPLORE
}

internal data class RoadCommand(val action: RoadAction, val index: Int = 0, val place: RoadPlace? = null)

internal class RoadMenu(private val dutch: Boolean) {
	private data class Row(val label: String, val command: RoadCommand? = null, val confirmLabel: String? = null)

	private var rows: List<Row> = emptyList()
	val labels: List<String> get() = rows.map { it.label }
	var selected: Int = 0
		private set

	fun close() {
		rows = emptyList()
		selected = 0
	}

	fun rotate(delta: Int) {
		if (rows.isNotEmpty()) selected += delta.coerceIn(-selected, rows.lastIndex - selected)
	}

	fun click(exploring: Boolean, voice: Boolean, courseUp: Boolean, song: Boolean, playing: Boolean,
	          choices: List<String>, current: Int, places: List<RoadPlace>): RoadCommand? {
		// Bind commands to the displayed rows once, even if routes or recent places change.
		if (rows.isEmpty()) {
			rows = options(exploring, voice, courseUp, song, playing, choices, current, places)
			return null
		}

		val row = rows[selected]
		if (row.confirmLabel != null) {
			rows = listOf(Row(text("Annuleren", "Cancel")), Row(row.confirmLabel, row.command))
			selected = 0
			return null
		}
		close()
		return row.command
	}

	private fun options(exploring: Boolean, voice: Boolean, courseUp: Boolean, song: Boolean, playing: Boolean,
	                    choices: List<String>, current: Int, places: List<RoadPlace>): List<Row> {
		val items = mutableListOf<Row>()
		if (exploring) {
			for (place in places) {
				if (place.label.isBlank() || !place.point.valid()) continue
				items += Row(place.label, RoadCommand(RoadAction.DESTINATION, place = place),
					text("Navigeer naar ${place.label}", "Navigate to ${place.label}"))
			}
		} else {
			items += Row(text("Herhaal", "Repeat"), RoadCommand(RoadAction.REPEAT))
			choices.forEachIndexed { index, label ->
				if (index != current && label.isNotBlank()) items += Row(label, RoadCommand(RoadAction.ALTERNATIVE, index))
			}
			val speech = if (voice) text("Stem uit", "Mute guidance") else text("Stem aan", "Unmute guidance")
			items += Row(speech, RoadCommand(RoadAction.VOICE))
		}

		val orientation = if (courseUp) text("Noorden boven", "North up") else text("Rijrichting boven", "Course up")
		items += Row(orientation, RoadCommand(RoadAction.COURSE))
		if (song) {
			val playback = if (playing) text("Pauzeren", "Pause") else text("Afspelen", "Play")
			items += Row(playback, RoadCommand(if (playing) RoadAction.PAUSE else RoadAction.PLAY))
			items += Row(text("Volgende", "Next"), RoadCommand(RoadAction.NEXT))
			items += Row(text("Vorige", "Previous"), RoadCommand(RoadAction.PREVIOUS))
		}
		if (!exploring) {
			items += Row(text("Rijden zonder bestemming", "Drive without a destination"), RoadCommand(RoadAction.EXPLORE))
		}
		val stop = if (exploring) text("Kaart sluiten", "Close map") else text("Stop route", "Stop guidance")
		items += Row(stop, RoadCommand(RoadAction.STOP), text("Ja: $stop", "Yes: $stop"))
		items += Row(text("Terug", "Back"))
		return items
	}

	private fun text(nl: String, en: String) = if (dutch) nl else en
}