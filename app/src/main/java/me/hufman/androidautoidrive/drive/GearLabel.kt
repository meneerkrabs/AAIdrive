package me.hufman.androidautoidrive.drive

// DRIVE.GEAR carries the gear number. The chassis drive mode is not the selector position.
fun gearLabel(gear: Int) = when (gear) {
	1 -> "N"
	2 -> "R"
	3 -> "P"
	in 5..16 -> (gear - 4).toString()
	else -> "-"
}
