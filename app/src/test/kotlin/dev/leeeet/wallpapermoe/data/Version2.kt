package dev.leeeet.wallpapermoe.data

import dev.leeeet.wallpapermoe.model.CombineMode
import dev.leeeet.wallpapermoe.model.Pick
import dev.leeeet.wallpapermoe.model.Recipe
import dev.leeeet.wallpapermoe.model.Refresh
import dev.leeeet.wallpapermoe.model.Save
import dev.leeeet.wallpapermoe.model.Source

object Version2 {
    val STATE = resource("state.json")
    val BACKUP = resource("backup.json")

    const val NEKOS_BEST = "d7587a00-f483-4573-9d6c-d694b16f2687"
    const val NEXT_HOME = "nekos-best:https://nekos.best/api/v2/neko/2c737217-8eff-4d0c-84be-b803408d903e.png"
    const val NEXT_LOCK = "nekos-best:https://nekos.best/api/v2/waifu/d596d8e8-efc9-417f-9261-19d116fb5f25.png"

    val UPGRADED_SOURCES = listOf(
        Source(NEKOS_BEST, "Nekos.best", Recipe.NekosBest(listOf("neko", "waifu"), Pick.RANDOM)),
        Source("w1", "Landscapes", Recipe.Wallhaven(query = "landscape")),
        Source("s1", "Offline", Recipe.SaveForLater("w1", Save(20, Refresh.DAILY))),
        Source("m1", "Mix", Recipe.Combine(listOf(NEKOS_BEST, "w1", "s1"), CombineMode.IN_TURN)),
    )

    private fun resource(name: String): String =
        checkNotNull(Version2::class.java.getResource("/version2/$name")).readText()
}
