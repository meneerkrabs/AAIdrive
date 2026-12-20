package me.hufman.androidautoidrive.road

import android.content.Context
import me.hufman.androidautoidrive.drive.RoutePoint
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.EOFException
import java.io.File
import java.io.FileNotFoundException
import java.io.IOException
import java.io.UTFDataFormatException

internal data class RoadPlace(val label: String, val point: RoutePoint) {
    fun valid() = label.isNotBlank() && label.length <= 240 && point.valid()
}

internal enum class RoadShortcut {
    HOME, WORK;

    companion object {
        fun parse(query: String) = when (query.trim().lowercase()) {
            "home", "huis", "thuis" -> HOME
            "work", "werk" -> WORK
            else -> null
        }
    }
}

internal data class SavedPlaces(val home: RoadPlace? = null, val work: RoadPlace? = null,
                               val recent: List<RoadPlace> = emptyList()) {
    operator fun get(key: RoadShortcut) = if (key == RoadShortcut.HOME) home else work
}

/** One small, private, replace-on-write file. Call on an IO dispatcher. */
internal class RoadPlaces(directory: File) {
    constructor(context: Context) : this(context.noBackupFilesDir)

    private companion object {
        const val LIMIT = 5
        val lock = Any()
    }

    private val file = File(directory, "road-places-v1")
    private val temp = File(directory, "road-places-v1.tmp")

    private fun available() = try { snapshot() } catch (_: IOException) { SavedPlaces() }

    fun home() = available().home
    fun work() = available().work
    fun recent() = available().recent

    fun save(key: RoadShortcut, place: RoadPlace) {
        if (place.valid()) update { if (key == RoadShortcut.HOME) copy(home = place) else copy(work = place) }
    }

    fun remember(place: RoadPlace) {
        if (place.valid()) update { copy(recent = (listOf(place) + recent).distinctBy { it.point }.take(LIMIT)) }
    }

    fun clearRecent() = update { copy(recent = emptyList()) }
    fun clear() = synchronized(lock) {
        for (f in listOf(temp, file)) if (f.exists() && !f.delete()) throw IOException()
    }

    fun snapshot(): SavedPlaces = synchronized(lock) {
        val stream = try {
            file.inputStream()
        } catch (error: FileNotFoundException) {
            // Open can also fail for an inaccessible file. Only initialise a known missing file.
            if (file.parentFile?.list()?.contains(file.name) == false) return SavedPlaces()
            throw error
        }
        DataInputStream(stream.buffered()).use { input ->
            try {
                fun place() = RoadPlace(input.readUTF(), RoutePoint(input.readDouble(), input.readDouble()))
                val home = if (input.readBoolean()) place() else null
                val work = if (input.readBoolean()) place() else null
                val count = input.readUnsignedByte()
                if (count > LIMIT || home?.valid() == false || work?.valid() == false) return SavedPlaces()
                val recent = List(count) { place() }
                if (recent.all { it.valid() }) SavedPlaces(home, work, recent) else SavedPlaces()
            } catch (_: EOFException) {
                SavedPlaces()
            } catch (_: UTFDataFormatException) {
                SavedPlaces()
            }
        }
    }

    private fun update(change: SavedPlaces.() -> SavedPlaces) = synchronized(lock) {
        val next = snapshot().change()
        try {
            DataOutputStream(temp.outputStream().buffered()).use { output ->
                fun place(entry: RoadPlace) {
                    output.writeUTF(entry.label)
                    output.writeDouble(entry.point.lat)
                    output.writeDouble(entry.point.lon)
                }
                for (entry in listOf(next.home, next.work)) {
                    output.writeBoolean(entry != null)
                    entry?.let { place(it) }
                }
                output.writeByte(next.recent.size)
                next.recent.forEach { place(it) }
            }
            if (!temp.renameTo(file)) throw IOException()
        } finally { temp.delete() }
    }
}