package ir.mehrdad32.jobber.data

import android.content.Context
import ir.mehrdad32.jobber.domain.RadarSnapshot
import org.json.JSONArray
import org.json.JSONObject

/** Persist the visibility snapshot so app restart does not reveal excluded cached rows. */
internal class RadarSnapshotStore(context: Context) {
    private val prefs = context.getSharedPreferences("jobber_radar_snapshot_v1", Context.MODE_PRIVATE)

    fun load(): RadarSnapshot = runCatching {
        val root = JSONObject(prefs.getString("snapshot", "{}") ?: "{}")
        val sources = root.optJSONObject("sources") ?: JSONObject()
        val keys = mutableMapOf<String, Set<String>>()
        sources.keys().forEach { source ->
            val array = sources.optJSONArray(source) ?: return@forEach
            keys[source] = (0 until array.length()).map { array.getString(it) }.toSet()
        }
        val incomplete = root.optJSONArray("incomplete") ?: JSONArray()
        RadarSnapshot(keys, (0 until incomplete.length()).map { incomplete.getString(it) }.toSet())
    }.getOrDefault(RadarSnapshot())

    fun save(snapshot: RadarSnapshot) {
        val sources = JSONObject()
        snapshot.keysBySource.forEach { (source, keys) ->
            sources.put(source, JSONArray(keys.toList()))
        }
        val root = JSONObject().put("sources", sources)
            .put("incomplete", JSONArray(snapshot.incompleteSources.toList()))
        prefs.edit().putString("snapshot", root.toString()).apply()
    }
}
