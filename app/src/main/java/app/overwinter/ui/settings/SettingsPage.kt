package app.overwinter.ui.settings

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import app.overwinter.BuildConfig
import app.overwinter.R
import app.overwinter.container
import app.overwinter.data.Barometer
import app.overwinter.data.Settings
import app.overwinter.ui.Nav
import app.overwinter.ui.Overlay
import app.overwinter.ui.components.Btn
import app.overwinter.ui.components.Caps
import app.overwinter.ui.components.Card
import app.overwinter.ui.components.Chip
import app.overwinter.ui.components.CommunityLinks
import app.overwinter.ui.components.Field
import app.overwinter.ui.components.Gap
import app.overwinter.ui.components.IconBtn
import app.overwinter.ui.components.Kind
import app.overwinter.ui.components.Ornament
import app.overwinter.ui.components.TopBar
import app.overwinter.ui.components.Words
import app.overwinter.ui.theme.C
import app.overwinter.ui.theme.T
import kotlinx.coroutines.delay

@Composable
fun SettingsPage(s: Settings, nav: Nav) {
    val ctx = LocalContext.current
    val c = ctx.container
    var callsign by remember { mutableStateOf(s.callsign) }
    LaunchedEffect(callsign) { delay(400); if (callsign.trim() != s.callsign) c.settings.update { it.copy(callsign = callsign.trim()) } }
    val notify = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    fun save(change: (Settings) -> Settings) = c.write { settings.update(change); replan() }

    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.settings), onBack = { nav.close() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).navigationBarsPadding().padding(horizontal = 18.dp)) {
            Gap(8.dp)
            Caps(stringResource(R.string.callsign))
            Gap(6.dp)
            Field(callsign, { callsign = it.take(12) }, Modifier.fillMaxWidth(), stringResource(R.string.callsign_default))
            Gap(4.dp)
            Text(stringResource(R.string.callsign_note), style = T.Small)
            Gap(20.dp)

            Caps(stringResource(R.string.terms_t))
            Gap(6.dp)
            val slots = Words.arr(ctx, R.array.slot_terms)
            for (i in 0..2) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(slots[i], style = T.Body, modifier = Modifier.weight(1f))
                    val lo = if (i == 0) 4 else s.hours[i - 1] + 1
                    val hi = if (i == 2) 23 else s.hours[i + 1] - 1
                    IconBtn(Icons.Rounded.Remove, { if (s.hours[i] > lo) save { it.copy(hours = it.hours.toMutableList().also { h -> h[i]-- }) } })
                    Text(Words.hour(s.hours[i]), style = T.Tape, modifier = Modifier.padding(horizontal = 10.dp))
                    IconBtn(Icons.Rounded.Add, { if (s.hours[i] < hi) save { it.copy(hours = it.hours.toMutableList().also { h -> h[i]++ }) } })
                }
                Gap(6.dp)
            }
            Gap(6.dp)
            Toggle(stringResource(R.string.remind), stringResource(R.string.remind_b), s.remind) { on ->
                if (on && android.os.Build.VERSION.SDK_INT >= 33) notify.launch(Manifest.permission.POST_NOTIFICATIONS)
                save { it.copy(remind = on) }
            }
            Gap(10.dp)
            Toggle(stringResource(R.string.sound), stringResource(R.string.sound_b), s.sound) { on -> save { it.copy(sound = on) } }
            Gap(20.dp)

            Caps(stringResource(R.string.gear_t))
            Gap(6.dp)
            Btn(stringResource(R.string.gear_edit_long), { nav.open(Overlay.Gear) }, Modifier.fillMaxWidth(), kind = Kind.QUIET)
            Gap(20.dp)

            // where the station stands and its season (#7)
            Caps(stringResource(R.string.land_t))
            Gap(8.dp)
            androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LANDS.forEach { (id, r) -> Chip(stringResource(r), s.land == id, { c.write { settings.update { it.copy(land = id) } } }) }
            }
            Gap(10.dp)
            Toggle(stringResource(R.string.season_real), stringResource(R.string.season_real_b), s.realSeason) { on -> c.write { settings.update { it.copy(realSeason = on) } } }
            Gap(20.dp)

            // the weather outside the window (#2)
            Caps(stringResource(R.string.weather_t))
            Gap(6.dp)
            Text(stringResource(if (Barometer.has(ctx)) R.string.baro_yes else R.string.baro_no), style = T.Small)
            Gap(10.dp)
            Toggle(stringResource(R.string.outside), stringResource(R.string.outside_b), s.outside) { on ->
                save { it.copy(outside = on) }
                if (on && s.city.isNotBlank()) c.write { fetchOutside() }
            }
            if (s.outside) OutsideCity(s)
            Gap(20.dp)

            Caps(stringResource(R.string.theme))
            Gap(8.dp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(R.string.theme_system, R.string.theme_light, R.string.theme_dark).forEachIndexed { i, r ->
                    Chip(stringResource(r), s.theme == i, { c.write { settings.update { it.copy(theme = i) } } })
                }
            }
            Gap(20.dp)
            Caps(stringResource(R.string.language))
            Gap(8.dp)
            val cur = AppCompatDelegate.getApplicationLocales().toLanguageTags()
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((tag, label) in listOf("" to stringResource(R.string.lang_system), "ru" to stringResource(R.string.lang_ru), "en" to stringResource(R.string.lang_en))) {
                    Chip(label, cur == tag || (tag.isNotEmpty() && cur.startsWith(tag)), {
                        AppCompatDelegate.setApplicationLocales(if (tag.isEmpty()) LocaleListCompat.getEmptyLocaleList() else LocaleListCompat.forLanguageTags(tag))
                    })
                }
            }
            Gap(22.dp)
            Card(Modifier.fillMaxWidth(), color = C.surface2) {
                Caps(stringResource(R.string.about_t))
                Gap(6.dp)
                Text(stringResource(R.string.about_b), style = T.Small.copy(color = C.ink2))
            }
            Gap(22.dp)
            Caps(stringResource(R.string.community))
            Gap(8.dp)
            CommunityLinks()
            Gap(18.dp)
            Ornament()
            Gap(8.dp)
            Text(stringResource(R.string.version, BuildConfig.VERSION_NAME), style = T.Small)
            Gap(24.dp)
        }
    }
}

private val LANDS = listOf("polar" to R.string.land_polar, "island" to R.string.land_island, "tundra" to R.string.land_tundra,
    "desert" to R.string.land_desert, "mountains" to R.string.land_mountains, "taiga" to R.string.land_taiga)

/** The city the weather is fetched for: a name typed, then one picked from what Open-Meteo knows. */
@Composable
private fun OutsideCity(s: Settings) {
    val ctx = LocalContext.current
    val c = ctx.container
    var q by remember { mutableStateOf("") }
    var found by remember { mutableStateOf<List<app.overwinter.data.Outside.Place>>(emptyList()) }
    var busy by remember { mutableStateOf(false) }
    val focus = androidx.compose.ui.platform.LocalFocusManager.current
    val lang = if (java.util.Locale.getDefault().language == "ru") "ru" else "en"
    LaunchedEffect(q) {
        if (q.trim().length < 2) { found = emptyList(); return@LaunchedEffect }
        delay(500); busy = true
        found = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { app.overwinter.data.Outside.search(q, lang) }
        busy = false
    }
    Gap(8.dp)
    if (s.city.isNotBlank()) {
        Text(stringResource(R.string.outside_city, s.city) + if (s.skyAt > 0) " · " + "%.0f°".format(s.temp) else "", style = T.Body)
        Gap(6.dp)
    }
    Field(q, { q = it }, Modifier.fillMaxWidth(), stringResource(if (s.city.isBlank()) R.string.outside_find else R.string.outside_change))
    if (busy) Text("…", style = T.Small)
    found.forEach { p ->
        Text(p.label, style = T.Body, modifier = Modifier.fillMaxWidth().clickable {
            q = ""; found = emptyList(); focus.clearFocus()
            c.write { settings.update { it.copy(city = p.name, lat = p.lat, lon = p.lon, sky = "", skyAt = 0) }; replan(); fetchOutside() }
        }.padding(vertical = 8.dp))
    }
}

@Composable
fun Toggle(title: String, sub: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!on) }, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = T.Body)
            Text(sub, style = T.Small)
        }
        Gap(0.dp)
        Text("", Modifier.width(8.dp))
        Switch(on, onChange, colors = SwitchDefaults.colors(checkedThumbColor = C.onAccent, checkedTrackColor = C.accent, uncheckedTrackColor = C.surface2, uncheckedBorderColor = C.line))
    }
}
