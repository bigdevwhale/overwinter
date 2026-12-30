package app.overwinter.ui.art

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.geometry.Offset
import kotlin.math.cos
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import app.overwinter.data.Settings
import app.overwinter.domain.Building
import app.overwinter.domain.Rare
import app.overwinter.domain.Sight
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * The painted station (#7): a landscape for the land and the season (tools/gen_art.py → land_<land>_<season>), the
 * station's buildings and the land's own animals as sprites, and the weather laid over them in code – night,
 * overcast, fog, rain or snow, and the drift of the days nobody observed.
 */
object Art {
    private val cache = HashMap<String, ImageBitmap?>()

    @SuppressLint("DiscouragedApi")
    @Synchronized fun get(ctx: Context, name: String): ImageBitmap? = cache.getOrPut(name) {
        val id = ctx.resources.getIdentifier(name, "drawable", ctx.packageName)
        if (id == 0) null else BitmapFactory.decodeResource(ctx.resources, id, BitmapFactory.Options().apply { inScaled = false })?.asImageBitmap()
    }

    /** The land's own season when it doesn't follow the calendar. */
    private val OWN = mapOf("polar" to "winter", "island" to "summer", "tundra" to "summer", "desert" to "summer", "mountains" to "summer", "taiga" to "winter")

    /** The season the scene shows: the land's own, or the calendar's (the southern half of the world turned over). */
    fun season(s: Settings, today: LocalDate = LocalDate.now()): String {
        if (!s.realSeason) return OWN[s.land] ?: "winter"
        val m = (today.monthValue - 1 + (if (s.lat < 0) 6 else 0)) % 12 + 1
        return when (m) { 12, 1, 2 -> "winter"; 3, 4, 5 -> "spring"; 6, 7, 8 -> "summer"; else -> "autumn" }
    }

    /** The sky outside, if it was fetched in the last six hours. */
    fun outside(s: Settings): String? = s.sky.takeIf { s.outside && it.isNotBlank() && System.currentTimeMillis() - s.skyAt < 6 * 3_600_000L }
}

/** The painted art the scene needs, loaded before drawing. */
class Painting(val land: ImageBitmap?, val buildings: Map<Building, ImageBitmap>, val animals: Map<Rare, ImageBitmap>)

fun painting(ctx: Context, s: SceneState): Painting {
    val land = Art.get(ctx, "land_${s.land}_${s.season}") ?: Art.get(ctx, "land_polar_winter")
    val b = s.built.mapNotNull { k -> Art.get(ctx, "b_" + k.name.lowercase())?.let { k to it } }.toMap()
    val kinds = mapOf(Rare.FOX to "fox", Rare.BEAR to "bear", Rare.OWL to "owl", Rare.DEER to "deer")
    val a = s.guests.mapNotNull { r -> kinds[r]?.let { Art.get(ctx, "a_${s.land}_$it") }?.let { r to it } }.toMap()
    return Painting(land, b, a)
}

/** Where things stand: the horizontal share and the height in plan units (360 × 260 plan, ground at 72%). */
private class Spot(val x: Float, val h: Float, val dy: Float = 0f)

private val SPOTS = mapOf(
    Building.DOME to Spot(.10f, 50f), Building.BEACON to Spot(.21f, 78f), Building.RADIO to Spot(.31f, 48f),
    Building.GREENHOUSE to Spot(.62f, 36f), Building.BANYA to Spot(.72f, 42f), Building.WINDMILL to Spot(.93f, 92f),
    Building.MAST to Spot(.84f, 108f), Building.HUT to Spot(.47f, 62f, 6f), Building.SCREEN to Spot(.26f, 30f, 14f),
    Building.VANE to Spot(.15f, 56f, 16f), Building.HELIPAD to Spot(.80f, 30f, 38f), Building.DOG to Spot(.62f, 26f, 32f),
)
/** Back to front: the far row first, the near things last. */
private val ORDER = listOf(Building.DOME, Building.BEACON, Building.RADIO, Building.GREENHOUSE, Building.BANYA, Building.WINDMILL, Building.MAST,
    Building.HUT, Building.SCREEN, Building.VANE, Building.HELIPAD, Building.DOG)

private fun DrawScope.sprite(img: ImageBitmap, cx: Float, base: Float, hgt: Float, alpha: Float = 1f) {
    val w = hgt * img.width / img.height
    drawImage(img, dstOffset = IntOffset((cx - w / 2).roundToInt(), (base - hgt).roundToInt()), dstSize = IntSize(w.roundToInt(), hgt.roundToInt()),
        alpha = alpha, filterQuality = FilterQuality.High)
}

/** The windsock in its painting (167 × 216 px): where the cloth is, its ring, and the ties on the pole. */
private val SOCK = Rect(77f, 49f, 167f, 93f)
private val SOCK_AT = Offset(81f, 68f)
private val SOCK_TIES = listOf(Offset(66f, 50f) to Offset(84f, 53f), Offset(66f, 77f) to Offset(79f, 82f))

/** The vane with its sock let down or blown out by the wind (#9): the cloth is cut from the painting and turned on its ring. */
private fun DrawScope.vane(img: ImageBitmap, cx: Float, base: Float, hgt: Float, wind: Int, t: Float) {
    val k = hgt / 216f
    val o = Offset(cx - 167f * k / 2, base - hgt)
    fun at(p: Offset) = o + p * k
    clipRect(o.x + 66f * k, o.y + SOCK.top * k, o.x + 168f * k, o.y + SOCK.bottom * k, ClipOp.Difference) { sprite(img, cx, base, hgt) }
    val sway = sin((t * 2 * PI * (4 + wind)).toFloat()) * (1.5f + wind * .3f)
    val turn = Sight.sock(wind) + sway
    val a = turn / 180f * PI.toFloat()
    for ((pole, ring) in SOCK_TIES) {
        val d = ring - SOCK_AT
        drawLine(Color(0xFF8C7F84), at(pole), at(SOCK_AT + Offset(d.x * cos(a) - d.y * sin(a), d.x * sin(a) + d.y * cos(a))), 1.2f * k)
    }
    rotate(turn, at(SOCK_AT)) {
        clipRect(o.x + SOCK.left * k, o.y + SOCK.top * k, o.x + (SOCK.right + 1) * k, o.y + SOCK.bottom * k) { sprite(img, cx, base, hgt) }
    }
}

fun DrawScope.painted(s: SceneState, p: Painting, t: Float) {
    val w = size.width; val h = size.height
    val ground = h * .72f
    val u = min(w / 360f, h / 260f)
    val sky = Art.outside(s.settings)
    val wet = sky == "RAIN" || sky == "SNOW" || sky == "STORM"

    // The landscape: scaled to cover, its horizon (about 70% down the painting) on the scene's ground line.
    p.land?.let { img ->
        val k = max(w / img.width, h / img.height)
        val dw = img.width * k; val dh = img.height * k
        val dy = (ground - img.height * .70f * k).coerceIn(h - dh, 0f)
        drawImage(img, dstOffset = IntOffset(((w - dw) / 2).roundToInt(), dy.roundToInt()), dstSize = IntSize(dw.roundToInt(), dh.roundToInt()), filterQuality = FilterQuality.High)
    }
    // Overcast and bad weather grey the sky; fog veils everything.
    val grey = when { sky == "STORM" -> .42f; wet -> .3f; sky == "CLOUDY" -> .18f; sky == "CLEAR" -> 0f; else -> s.cloud / 8f * .5f }
    if (grey > 0f) drawRect(Brush.verticalGradient(listOf(Color(0xFF6E7884).copy(alpha = grey), Color(0xFF6E7884).copy(alpha = grey * .3f)), 0f, h))
    // Night: a deep blue wash and stars where the sky is clear.
    if (s.night) {
        drawRect(Color(0xFF0B1630).copy(alpha = .62f))
        for (i in 0 until 60) {
            val x = ((i * 73 + 11) % 360) / 360f * w
            val y = ((i * 37 + 5) % 150) / 150f * ground * .75f
            val tw = .4f + .6f * abs(sin((t * 2 * PI + i).toFloat()))
            drawCircle(Color.White.copy(alpha = (.25f + .5f * tw) * (1f - s.cloud / 9f) * (if (wet) .2f else 1f)), (if (i % 7 == 0) 1.6f else 1f) * u, Offset(x, y))
        }
    }
    if (Rare.AURORA in s.guests) aurora(w, ground, u, t, s.night)

    // The icebreaker passes along the sea, where there is one.
    if (Building.ICEBREAKER in s.built && s.land in setOf("polar", "island"))
        p.buildings[Building.ICEBREAKER]?.let { sprite(it, w * (.12f + .06f * sin((t * 2 * PI).toFloat())), ground - 6f * u, 22f * u) }
    // The bear keeps to the far side.
    p.animals[Rare.BEAR]?.let { sprite(it, w * .70f, ground + 2f * u, 26f * u) }

    for (b in ORDER) {
        val img = p.buildings[b] ?: continue
        val sp = SPOTS.getValue(b)
        if (b == Building.VANE) vane(img, w * sp.x, ground + sp.dy * u, sp.h * u, s.wind, t)
        else sprite(img, w * sp.x, ground + sp.dy * u, sp.h * u)
    }
    // A night window glows in the hut.
    if (s.night && Building.HUT in s.built) Offset(w * .47f, ground - 22f * u).let { c -> drawCircle(Brush.radialGradient(listOf(Color(0x40FFD27A), Color(0x00FFD27A)), c, 40f * u), 40f * u, c) }
    // The balloon rises and is gone.
    if (Building.BALLOON in s.built) p.buildings[Building.BALLOON]?.let { sprite(it, w * .55f, ground - (40f + 150f * t) * u, 34f * u, (1f - t).coerceIn(0f, 1f)) }
    // The guests: the owl by the hut, the fox in front, the deer at the edge.
    // the owl comes with its own stump (or rock, or cactus): it sits by the hut
    p.animals[Rare.OWL]?.let { sprite(it, w * .385f, ground + 10f * u, 22f * u) }
    p.animals[Rare.FOX]?.let { sprite(it, w * .36f, ground + 42f * u, 22f * u) }
    p.animals[Rare.DEER]?.let { sprite(it, w * .06f, ground + 30f * u, 40f * u) }

    // What gathered while nobody observed: snow, sand or leaves, by the land and the season.
    if (s.drift > 0) {
        val k = (s.drift / 7f).coerceAtMost(1f)
        val col = when {
            s.land == "desert" || s.land == "island" -> Color(0xFFE6CF9C)
            s.season == "winter" || s.land == "polar" -> if (s.night) Color(0xFFCAD8EA) else Color.White
            s.season == "autumn" -> Color(0xFFC8955A)
            else -> Color(0xFFA9B98A)
        }
        val drift = Path().apply {
            moveTo(0f, h); lineTo(0f, h - 10f * u * (1 + k * 2))
            cubicTo(w * .3f, h - 40f * u * k - 8f * u, w * .5f, h - 58f * u * k, w * .62f, h - 30f * u * k - 6f * u)
            cubicTo(w * .8f, h - 10f * u, w * .9f, h - 22f * u * k, w, h - 12f * u)
            lineTo(w, h); close()
        }
        drawPath(drift, col)
    }

    // Falling weather is pain (#9, #11), slanted by the wind: snow in winter and the cold lands, blown sand in the
    // desert, rain elsewhere. The sky outside, when it is on, has the last word.
    val snow = when (sky) { "SNOW" -> true; "RAIN", "STORM" -> false; else -> s.season == "winter" && s.land != "island" && s.land != "desert" || s.land == "polar" && s.season != "summer" }
    val amount = when (sky) {
        "RAIN", "SNOW" -> 60; "STORM" -> 90; "CLEAR", "FOG", "CLOUDY" -> 0
        else -> Sight.falling(s.pain)
    }
    val sand = sky == null && s.land == "desert"
    val slant = s.wind / 12f
    for (i in 0 until amount) {
        val fx = ((i * 97 % 360) / 360f + t * (0.4f + slant * 2f) + i * .013f) % 1f
        val fy = ((i * 53 % 260) / 260f + t * (if (snow) 1.5f + (i % 3) * .5f else 6f + (i % 3))) % 1f
        val x = fx * w - slant * fy * 60f * u; val y = fy * h
        if (sand) drawLine(Color(0xFFD9A75E).copy(alpha = .8f), Offset(x, y), Offset(x - 12f * u, y + 2f * u), 1.4f * u)
        else if (snow) drawCircle(Color.White.copy(alpha = .8f), (1f + (i % 3) * .6f) * u, Offset(x, y))
        else drawLine(Color(0xFFDCE6F0).copy(alpha = .55f), Offset(x, y), Offset(x - (2f + slant * 6f) * u, y + 9f * u), 1.1f * u)
    }
    // A foggy head is fog.
    val fog = when (sky) { null -> Sight.fog(s.vis); "FOG" -> .45f; else -> 0f }
    if (fog > 0f) drawRect((if (s.night) Color(0xFF9FB0C4) else Color(0xFFE8EDF1)).copy(alpha = fog))
}
