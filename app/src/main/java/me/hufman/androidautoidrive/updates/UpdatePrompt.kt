package me.hufman.androidautoidrive.updates

internal fun shouldOfferUpdate(automatic: Boolean, connected: Boolean, foreground: Boolean, state: UpdateState,
                              lastVersion: String?, lastPrompt: Long, now: Long): Boolean {
	val asset = state.asset ?: return false
	if (!foreground || state.manual || state.busy || state.message != 0) return false
	val lastForVersion = if (asset.version == lastVersion) lastPrompt else 0L
	return autoDue(automatic, connected, lastForVersion, now)
}