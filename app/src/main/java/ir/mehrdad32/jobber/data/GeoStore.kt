package ir.mehrdad32.jobber.data

import android.content.Context
import ir.mehrdad32.jobber.domain.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/** All private origin/alias/custom point data stays in app-private storage (backup disabled). */
internal class GeoStore(context: Context) {
    private val prefs = context.getSharedPreferences("jobber_geo_v1", Context.MODE_PRIVATE)
    private val bundled = runCatching {
        val root = context.assets.open("geo/tehran_reference.json").bufferedReader().use { JSONObject(it.readText()) }
        readPlaces(root.optJSONArray("places"))
    }.getOrDefault(emptyList())
    private val _state = MutableStateFlow(load())
    val state = _state.asStateFlow()

    private fun load(): GeoState {
        val root = runCatching { JSONObject(prefs.getString("state", "{}") ?: "{}") }.getOrDefault(JSONObject())
        val custom = readPlaces(root.optJSONArray("custom")).filter { it.id.startsWith("custom:") }
        val places = (bundled + custom).distinctBy { it.id }
        val ids = places.map { it.id }.toSet()
        val aliases = mutableMapOf<String, GeoAlias>()
        val a = root.optJSONObject("aliases") ?: JSONObject()
        a.keys().forEach { key ->
            val entry = a.optJSONObject(key) ?: return@forEach
            val target = entry.optString("target")
            if (target in ids) aliases[key] = GeoAlias(entry.optString("label", key), target)
        }
        val factor = root.optDouble("factor", 1.3).takeIf { it.isFinite() && it in 1.0..2.5 } ?: 1.3
        val green = root.optDouble("green", 5.0).takeIf { it.isFinite() && it in 0.1..100.0 } ?: 5.0
        val yellow = root.optDouble("yellow", 12.0).takeIf { it.isFinite() && it > green && it <= 200.0 } ?: maxOf(12.0, green + 1)
        val savedHome = readPlace(root.optJSONObject("home"))
        val home = savedHome?.let { saved ->
            if (saved.id.startsWith("ref:")) places.firstOrNull { it.id == saved.id } ?: saved else saved
        }
        return GeoState(places, home, aliases, factor, green, yellow)
    }

    fun setHome(place: GeoPlace?) {
        require(place == null || place.valid())
        persist(_state.value.copy(home = place))
    }

    fun map(key: String, label: String, place: GeoPlace) {
        require(key.isNotBlank() && place.valid())
        val old = _state.value
        val places = if (old.places.none { it.id == place.id }) old.places + place else old.places
        persist(old.copy(places = places, aliases = old.aliases + (key to GeoAlias(label, place.id))))
    }

    fun removeMapping(key: String) = persist(_state.value.copy(aliases = _state.value.aliases - key))

    fun configure(factor: Double, green: Double, yellow: Double) {
        require(factor in 1.0..2.5 && green in 0.1..100.0 && yellow > green && yellow <= 200.0)
        persist(_state.value.copy(factor = factor, greenKm = green, yellowKm = yellow))
    }

    private fun persist(value: GeoState) {
        val custom = JSONArray()
        value.places.filter { it.id.startsWith("custom:") }.forEach { custom.put(encode(it)) }
        val aliases = JSONObject()
        value.aliases.forEach { (key, a) -> aliases.put(key, JSONObject().put("label", a.label).put("target", a.targetId)) }
        val root = JSONObject().put("custom", custom).put("aliases", aliases)
            .put("home", value.home?.let(::encode) ?: JSONObject.NULL)
            .put("factor", value.factor).put("green", value.greenKm).put("yellow", value.yellowKm)
        prefs.edit().putString("state", root.toString()).apply()
        _state.value = value
    }

    private fun encode(p: GeoPlace) = JSONObject().put("id", p.id).put("name", p.name)
        .put("lat", p.lat).put("lon", p.lon).put("kind", p.kind)
    private fun readPlace(o: JSONObject?): GeoPlace? {
        if (o == null) return null
        return GeoPlace(o.optString("id"), o.optString("name"), o.optDouble("lat"), o.optDouble("lon"), o.optString("kind"))
            .takeIf { it.valid() }
    }
    private fun readPlaces(a: JSONArray?): List<GeoPlace> =
        if (a == null) emptyList() else (0 until a.length()).mapNotNull { readPlace(a.optJSONObject(it)) }
}
