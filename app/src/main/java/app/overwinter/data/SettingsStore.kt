package app.overwinter.data

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.LocalDate

private val Context.dataStore by preferencesDataStore("settings")

data class Settings(
    val onboarded: Boolean = false,
    /** The station's name in its telegrams. */
    val callsign: String = "",
    /** 0: as the system, 1: polar day, 2: polar night. */
    val theme: Int = 0,
    /** The hours of the three terms. */
    val hours: List<Int> = listOf(9, 15, 21),
    val remind: Boolean = true,
    /** Morse when a telegram is sent. */
    val sound: Boolean = true,
    /** The day the station opened, as an epoch day; the shifts count from it. */
    val started: Long = LocalDate.now().toEpochDay(),
    /** Where the station stands (#7): polar, island, tundra, desert, mountains, taiga. */
    val land: String = "polar",
    /** The season of the scene: true – as outside, by the month (and the hemisphere of the city); false – the land's own. */
    val realSeason: Boolean = false,
    /** The weather outside the window (#2): fetched only when on; the city it's fetched for. */
    val outside: Boolean = false,
    val city: String = "",
    val lat: Double = 0.0,
    val lon: Double = 0.0,
    /** The sky outside at the last fetch (an Outside.Sky name), when it was, and the temperature. */
    val sky: String = "",
    val skyAt: Long = 0,
    val temp: Float = 0f,
) {
    val startDate: LocalDate get() = LocalDate.ofEpochDay(started)
}

class SettingsStore(context: Context) {
    private val store = context.applicationContext.dataStore

    val settings: Flow<Settings> = store.data.map { it.read() }

    private fun Preferences.read() = Settings(
        onboarded = this[ONBOARDED] ?: false,
        callsign = this[CALLSIGN] ?: "",
        theme = this[THEME] ?: 0,
        hours = this[HOURS]?.split(",")?.mapNotNull { it.toIntOrNull() }?.takeIf { it.size == 3 } ?: listOf(9, 15, 21),
        remind = this[REMIND] ?: true,
        sound = this[SOUND] ?: true,
        started = this[STARTED] ?: LocalDate.now().toEpochDay(),
        land = this[LAND] ?: "polar",
        realSeason = this[REAL_SEASON] ?: false,
        outside = this[OUTSIDE] ?: false,
        city = this[CITY] ?: "",
        lat = this[LAT]?.toDoubleOrNull() ?: 0.0,
        lon = this[LON]?.toDoubleOrNull() ?: 0.0,
        sky = this[SKY] ?: "",
        skyAt = this[SKY_AT] ?: 0,
        temp = this[TEMP]?.toFloatOrNull() ?: 0f,
    )

    suspend fun now(): Settings = settings.first()

    suspend fun update(change: (Settings) -> Settings) {
        store.edit {
            val s = change(it.read())
            it[ONBOARDED] = s.onboarded
            it[CALLSIGN] = s.callsign
            it[THEME] = s.theme
            it[HOURS] = s.hours.joinToString(",")
            it[REMIND] = s.remind
            it[SOUND] = s.sound
            it[STARTED] = s.started
            it[LAND] = s.land
            it[REAL_SEASON] = s.realSeason
            it[OUTSIDE] = s.outside
            it[CITY] = s.city
            it[LAT] = s.lat.toString()
            it[LON] = s.lon.toString()
            it[SKY] = s.sky
            it[SKY_AT] = s.skyAt
            it[TEMP] = s.temp.toString()
        }
    }

    private companion object {
        val ONBOARDED = booleanPreferencesKey("onboarded")
        val CALLSIGN = stringPreferencesKey("callsign")
        val THEME = intPreferencesKey("theme")
        val HOURS = stringPreferencesKey("hours")
        val REMIND = booleanPreferencesKey("remind")
        val SOUND = booleanPreferencesKey("sound")
        val STARTED = longPreferencesKey("started")
        val LAND = stringPreferencesKey("land")
        val REAL_SEASON = booleanPreferencesKey("realSeason")
        val OUTSIDE = booleanPreferencesKey("outside")
        val CITY = stringPreferencesKey("city")
        val LAT = stringPreferencesKey("lat")
        val LON = stringPreferencesKey("lon")
        val SKY = stringPreferencesKey("sky")
        val SKY_AT = longPreferencesKey("skyAt")
        val TEMP = stringPreferencesKey("temp")
    }
}
