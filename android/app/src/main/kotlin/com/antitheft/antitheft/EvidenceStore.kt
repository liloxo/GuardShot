package com.antitheft.antitheft

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

data class IntruderEvent(
    val id: String,
    val timestampMs: Long,
    val photoPath: String,
    val latitude: Double?,
    val longitude: Double?,
    val address: String?,
    val trigger: String,
) {
    fun toJson(): JSONObject =
        JSONObject()
            .put("id", id)
            .put("timestampMs", timestampMs)
            .put("photoPath", photoPath)
            .put("latitude", latitude)
            .put("longitude", longitude)
            .put("address", address)
            .put("trigger", trigger)

    companion object {
        fun fromJson(obj: JSONObject): IntruderEvent =
            IntruderEvent(
                id = obj.getString("id"),
                timestampMs = obj.getLong("timestampMs"),
                photoPath = obj.getString("photoPath"),
                latitude = if (obj.isNull("latitude")) null else obj.getDouble("latitude"),
                longitude = if (obj.isNull("longitude")) null else obj.getDouble("longitude"),
                address = if (!obj.has("address") || obj.isNull("address")) null else obj.getString("address"),
                trigger = obj.optString("trigger", "failed_unlock"),
            )
    }
}

object EvidenceStore {
    private const val FILE_NAME = "intruder_events.json"
    private const val PHOTOS_DIR = "intruder_photos"

    fun photosDir(context: Context): File {
        val dir = File(context.filesDir, PHOTOS_DIR)
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun newPhotoFile(context: Context): File {
        val name = "intruder_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.jpg"
        return File(photosDir(context), name)
    }

    @Synchronized
    fun addEvent(context: Context, event: IntruderEvent) {
        val events = loadEvents(context).toMutableList()
        events.add(0, event)
        // Keep last 200 events
        val trimmed = events.take(200)
        saveEvents(context, trimmed)
    }

    @Synchronized
    fun loadEvents(context: Context): List<IntruderEvent> {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return emptyList()
        return try {
            val array = JSONArray(file.readText())
            buildList {
                for (i in 0 until array.length()) {
                    add(IntruderEvent.fromJson(array.getJSONObject(i)))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    @Synchronized
    fun deleteEvent(context: Context, id: String): Boolean {
        val events = loadEvents(context).toMutableList()
        val target = events.firstOrNull { it.id == id } ?: return false
        events.removeAll { it.id == id }
        File(target.photoPath).takeIf { it.exists() }?.delete()
        saveEvents(context, events)
        return true
    }

    @Synchronized
    fun clearAll(context: Context) {
        loadEvents(context).forEach { File(it.photoPath).takeIf { f -> f.exists() }?.delete() }
        saveEvents(context, emptyList())
    }

    private fun saveEvents(context: Context, events: List<IntruderEvent>) {
        val array = JSONArray()
        events.forEach { array.put(it.toJson()) }
        File(context.filesDir, FILE_NAME).writeText(array.toString())
    }
}
