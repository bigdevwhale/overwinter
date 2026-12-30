package app.overwinter.domain

/** What the readings look like from the window (#9, #11): pain falls from the sky, a foggy head is fog, energy is wind. */
object Sight {
    /** How many drops or flakes are in the air for a pain level: a painless day is dry. */
    fun falling(pain: Int): Int = when (pain) { 0 -> 0; 1 -> 18; 2 -> 48; else -> 90 }

    /** How thick the fog is, by the visibility: 0 fog, 1 haze, 2 and 3 clear air. */
    fun fog(vis: Int): Float = when (vis) { 0 -> .45f; 1 -> .2f; else -> 0f }

    /** How far the windsock hangs down from the horizontal, in degrees: limp in a calm, straight out in a gale. */
    fun sock(wind: Int): Float = 74f * (1f - (wind.coerceIn(0, 12) / 9f).coerceAtMost(1f))

    /** Whether it's night over a landscape in its season at this hour. */
    fun night(season: String, hour: Int): Boolean = hour !in when (season) {
        "winter" -> 9..16
        "summer" -> 5..21
        else -> 7..18
    }

    /** Rows for labels laid along a line, so that none covers another (#13): each takes the first row free at its start. */
    fun rows(spans: List<Pair<Float, Float>>, gap: Float): List<Int> {
        val taken = ArrayList<MutableList<Pair<Float, Float>>>()
        return spans.map { s ->
            val r = taken.indexOfFirst { row -> row.all { s.first >= it.second + gap || s.second + gap <= it.first } }
            if (r >= 0) { taken[r] += s; r } else { taken += mutableListOf(s); taken.size - 1 }
        }
    }
}
