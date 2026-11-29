package app.overwinter.data

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * The weather outside the window (#2), from Open-Meteo, only when it's switched on in the settings: the city's
 * coordinates go out, nothing of the journal does. Pressure comes on the barograph tape when the phone has no
 * barometer of its own, so the rules about falling pressure work too; the sky now dresses the station's scene.
 */
object Outside {
    /** One hour of the weather: pressure (hPa), temperature, precipitation (mm), WMO weather code. */
    data class Hour(val at: Long, val hpa: Float, val temp: Float, val rain: Float, val code: Int)

    data class Place(val name: String, val country: String, val lat: Double, val lon: Double) {
        val label get() = if (country.isBlank()) name else "$name, $country"
    }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10_000; c.readTimeout = 15_000
        c.setRequestProperty("User-Agent", "Overwinter weather diary")
        return c.inputStream.bufferedReader().use { it.readText() }
    }

    /** Cities by name, for the settings. */
    fun search(name: String, lang: String): List<Place> = runCatching {
        val j = JSONObject(get("https://geocoding-api.open-meteo.com/v1/search?count=6&language=$lang&name=" + URLEncoder.encode(name.trim(), "UTF-8")))
        val a = j.optJSONArray("results") ?: return emptyList()
        (0 until a.length()).map { a.getJSONObject(it) }.map { o ->
            Place(o.optString("name"), listOf(o.optString("admin1"), o.optString("country")).filter { it.isNotBlank() }.distinct().joinToString(", "), o.getDouble("latitude"), o.getDouble("longitude"))
        }
    }.getOrDefault(emptyList())

    /** The last two days and today, hour by hour; empty without the network. */
    fun hours(lat: Double, lon: Double): List<Hour> = runCatching {
        val j = JSONObject(get("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&hourly=surface_pressure,temperature_2m,precipitation,weather_code&past_days=2&forecast_days=1&timezone=auto"))
        val zone = runCatching { ZoneId.of(j.optString("timezone")) }.getOrDefault(ZoneId.systemDefault())
        val h = j.getJSONObject("hourly")
        val time = h.getJSONArray("time"); val p = h.getJSONArray("surface_pressure"); val t = h.getJSONArray("temperature_2m")
        val r = h.getJSONArray("precipitation"); val w = h.getJSONArray("weather_code")
        val fmt = DateTimeFormatter.ISO_LOCAL_DATE_TIME
        (0 until time.length()).mapNotNull { i ->
            if (p.isNull(i)) return@mapNotNull null
            val at = LocalDateTime.parse(time.getString(i), fmt).atZone(zone).toInstant().toEpochMilli()
            Hour(at, p.getDouble(i).toFloat(), t.optDouble(i, 0.0).toFloat(), r.optDouble(i, 0.0).toFloat(), w.optInt(i, 0))
        }
    }.getOrDefault(emptyList())

    /** What the sky does in a WMO weather code: for the scene. */
    enum class Sky { CLEAR, CLOUDY, FOG, RAIN, SNOW, STORM }

    fun sky(code: Int): Sky = when (code) {
        0, 1 -> Sky.CLEAR
        2, 3 -> Sky.CLOUDY
        45, 48 -> Sky.FOG
        in 51..67, in 80..82 -> Sky.RAIN
        in 71..77, 85, 86 -> Sky.SNOW
        in 95..99 -> Sky.STORM
        else -> Sky.CLOUDY
    }
}
