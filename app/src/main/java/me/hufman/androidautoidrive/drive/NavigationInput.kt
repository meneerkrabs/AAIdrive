package me.hufman.androidautoidrive.drive

object NavigationInput {
	private val link = Regex("""(?<![\w.+-])(?:https?://|geo:|google\.navigation:)\S+""")

	fun extract(text: String?): String? = text?.let { link.find(it)?.value }

	fun confirmed(custom: Boolean, carActive: Boolean, accepted: Boolean) = if (custom) accepted else carActive
}
