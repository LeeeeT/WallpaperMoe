package dev.leeeet.wallpapermoe.service

import com.materialkolor.hct.Hct
import kotlin.math.abs
import kotlin.math.roundToInt

fun seedColors(populations: Map<Int, Int>): List<Int> {
    val total = populations.values.sum().toDouble()
    if (total == 0.0) return emptyList()
    val hcts = populations.keys.associateWith(Hct::fromInt)
    val hueShares = DoubleArray(360)
    for ((argb, population) in populations) {
        val hct = hcts.getValue(argb)
        if (hct.chroma > MIN_CHROMA) hueShares[hct.hue.roundToInt() % 360] += population / total
    }
    fun hueShare(hct: Hct): Double {
        val hue = hct.hue.roundToInt()
        return (hue - HUE_WINDOW..hue + HUE_WINDOW).sumOf { hueShares[Math.floorMod(it, 360)] }
    }
    val ranked = hcts.entries
        .filter { (_, hct) -> hct.chroma >= MIN_CHROMA && hueShare(hct) > MIN_HUE_SHARE }
        .sortedByDescending { (_, hct) -> score(hct, hueShare(hct)) }
    var seeds = emptyList<Hct>()
    for (distance in MAX_HUE_DISTANCE downTo MIN_HUE_DISTANCE) {
        seeds = ranked.fold(emptyList()) { picked, (_, hct) ->
            if (picked.size >= MAX_SEEDS || picked.any { hueDistance(it, hct) < distance }) picked else picked + hct
        }
        if (seeds.size >= MAX_SEEDS) break
    }
    return seeds.map(Hct::toInt)
}

private fun score(hct: Hct, hueShare: Double): Double {
    val chromaWeight = if (hct.chroma < TARGET_CHROMA) 0.1 else 0.3
    return chromaWeight * (hct.chroma - TARGET_CHROMA) + 70 * hueShare
}

private fun hueDistance(a: Hct, b: Hct): Double = 180 - abs(abs(a.hue - b.hue) - 180)

private const val MIN_CHROMA = 5.0
private const val TARGET_CHROMA = 48.0
private const val HUE_WINDOW = 15
private const val MIN_HUE_SHARE = 0.01
private const val MAX_HUE_DISTANCE = 90
private const val MIN_HUE_DISTANCE = 15
private const val MAX_SEEDS = 3
