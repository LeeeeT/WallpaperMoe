package dev.leeeet.wallpapermoe.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
data class Source(val id: String, val name: String, val recipe: Recipe)

enum class Kind {
    COMBINE, NEKOS_BEST, PIXIV, WALLHAVEN, UNSPLASH, PANDORA, SAVE_FOR_LATER, FAVORITES, FOLDER,
    PICSUM, BING, WIKIPEDIA, NASA, SPOTLIGHT, PIXEL, OWALLS, LEMMY, PIXABAY,
}

@Serializable
enum class Pick { RANDOM, IN_TURN }

@Serializable
enum class CombineMode { RANDOM, IN_TURN, FIRST_AVAILABLE }

@Serializable
enum class Sorting(val apiValue: String) {
    RANDOM("random"),
    NEWEST("date_added"),
    TOPLIST("toplist"),
    VIEWS("views"),
    FAVORITES("favorites"),
}

@Serializable
enum class PixivFeed { RANKING, FOLLOWING, RECOMMENDED, BOOKMARKS, PRIVATE_BOOKMARKS, ARTIST, SEARCH }

@Serializable
enum class PixivRanking(val mode: String, val adultMode: String?) {
    DAILY("day", "day_r18"),
    WEEKLY("week", "week_r18"),
    MONTHLY("month", null),
    ROOKIE("week_rookie", null),
    ORIGINAL("week_original", null),
    MALE("day_male", "day_male_r18"),
    FEMALE("day_female", "day_female_r18"),
}

@Serializable
enum class Refresh(val hours: Int) { NEVER(0), HOURLY(1), SIX_HOURS(6), DAILY(24) }

@Serializable
enum class BingResolution(val suffix: String) {
    PORTRAIT("1080x1920"),
    LANDSCAPE("1920x1080"),
    UHD("UHD"),
}

@Serializable
enum class OwallStyle(val apiValue: String) {
    ALL(""),
    LIGHT("light"),
    DARK("dark"),
}

@Serializable
enum class LemmySort(val apiValue: String) {
    ACTIVE("Active"),
    HOT("Hot"),
    NEW("New"),
    OLD("Old"),
    TOP_DAY("TopDay"),
    TOP_WEEK("TopWeek"),
    TOP_MONTH("TopMonth"),
    TOP_YEAR("TopYear"),
    TOP_ALL("TopAll"),
    MOST_COMMENTS("MostComments"),
    NEW_COMMENTS("NewComments"),
    TOP_HOUR("TopHour"),
    TOP_SIX_HOUR("TopSixHour"),
    TOP_TWELVE_HOUR("TopTwelveHour"),
    TOP_THREE_MONTHS("TopThreeMonths"),
    TOP_SIX_MONTHS("TopSixMonths"),
    TOP_NINE_MONTHS("TopNineMonths"),
}

@Serializable
enum class LemmyType(val apiValue: String) {
    ALL("All"),
    LOCAL("Local"),
}

@Serializable
enum class PixabayCategory(val apiValue: String) {
    PHOTOS("photos"),
    ILLUSTRATIONS("illustrations"),
    VECTORS("vectors"),
}

@Serializable
enum class PixabayColor(val apiValue: String) {
    ALL(""),
    RED("red"),
    GREEN("green"),
    BLUE("blue"),
    YELLOW("yellow"),
    TURQUOISE("turquoise"),
    LILAC("lilac"),
    PINK("pink"),
    WHITE("white"),
    GRAY("gray"),
    BLACK("black"),
    BROWN("brown"),
}

@Serializable
enum class PixabayContent(val apiValue: String) {
    ALL(""),
    AUTHENTIC("authentic"),
    AI("ai"),
}

@Serializable
data class Save(val count: Int = 10, val refresh: Refresh = Refresh.NEVER) {
    companion object {
        val COUNT = 10..100
        const val STEP = 10
    }
}

@Serializable
data class Channel(val id: String, val name: String)

@Serializable
sealed interface Recipe {
    val kind: Kind

    @Serializable
    @SerialName("wallhaven")
    data class Wallhaven(
        val query: String = "",
        val general: Boolean = true,
        val anime: Boolean = true,
        val people: Boolean = false,
        val sfw: Boolean = true,
        val sketchy: Boolean = false,
        val nsfw: Boolean = false,
        val portrait: Boolean = true,
        val landscape: Boolean = false,
        val sorting: Sorting = Sorting.RANDOM,
    ) : Recipe {
        override val kind get() = Kind.WALLHAVEN
    }

    @Serializable
    @SerialName("pixiv")
    data class Pixiv(
        val feed: PixivFeed = PixivFeed.RANKING,
        val ranking: PixivRanking = PixivRanking.DAILY,
        val artist: String = "",
        val tag: String = "",
        val minBookmarks: Int = 0,
        val safe: Boolean = true,
        val suggestive: Boolean = false,
        val adult: Boolean = false,
        val portrait: Boolean = true,
        val landscape: Boolean = false,
        val hideAi: Boolean = true,
    ) : Recipe {
        override val kind get() = Kind.PIXIV

        val artistId: String? get() = ARTIST_ID.find(artist.trim())?.groupValues?.get(1)

        companion object {
            val MIN_BOOKMARKS = listOf(0, 100, 500, 1000, 5000, 10000)
            private val ARTIST_ID = Regex("""^(?:(?:https?://)?(?:www\.)?pixiv\.net/(?:[a-z]{2}/)?users/)?(\d+)/?$""")
        }
    }

    @Serializable
    @SerialName("unsplash")
    data class Unsplash(
        val query: String = "",
        val portrait: Boolean = true,
        val landscape: Boolean = false,
    ) : Recipe {
        override val kind get() = Kind.UNSPLASH
    }

    @Serializable
    @SerialName("nekos_best")
    data class NekosBest(
        val categories: List<String> = emptyList(),
        val pick: Pick = Pick.RANDOM,
    ) : Recipe {
        override val kind get() = Kind.NEKOS_BEST
    }

    @Serializable
    @SerialName("pandora")
    data class Pandora(val channels: List<Channel> = emptyList()) : Recipe {
        override val kind get() = Kind.PANDORA
    }

    @Serializable
    @SerialName("folder")
    data class Folder(
        val treeUri: String = "",
        val label: String = "",
        val pick: Pick = Pick.RANDOM,
    ) : Recipe {
        override val kind get() = Kind.FOLDER
    }

    @Serializable
    @SerialName("favorites")
    data class Favorites(val pick: Pick = Pick.RANDOM) : Recipe {
        override val kind get() = Kind.FAVORITES
    }

    @Serializable
    @SerialName("save_for_later")
    data class SaveForLater(
        val sourceId: String? = null,
        val save: Save = Save(),
    ) : Recipe {
        override val kind get() = Kind.SAVE_FOR_LATER
    }

    @Serializable
    @SerialName("combine")
    data class Combine(
        val sourceIds: List<String> = emptyList(),
        val mode: CombineMode = CombineMode.RANDOM,
    ) : Recipe {
        override val kind get() = Kind.COMBINE
    }

    @Serializable
    @SerialName("picsum")
    data class Picsum(val pick: Pick = Pick.RANDOM) : Recipe {
        override val kind get() = Kind.PICSUM
    }

    @Serializable
    @SerialName("bing")
    data class Bing(val resolution: BingResolution = BingResolution.PORTRAIT) : Recipe {
        override val kind get() = Kind.BING
    }

    @Serializable
    @SerialName("wikipedia")
    data class Wikipedia(val pick: Pick = Pick.RANDOM) : Recipe {
        override val kind get() = Kind.WIKIPEDIA
    }

    @Serializable
    @SerialName("nasa")
    data class Nasa(val pick: Pick = Pick.RANDOM) : Recipe {
        override val kind get() = Kind.NASA
    }

    @Serializable
    @SerialName("spotlight")
    data class Spotlight(
        val country: String = "",
        val portrait: Boolean = true,
        val landscape: Boolean = false,
    ) : Recipe {
        override val kind get() = Kind.SPOTLIGHT
    }

    @Serializable
    @SerialName("pixel")
    data class Pixel(val category: String = "") : Recipe {
        override val kind get() = Kind.PIXEL
    }

    @Serializable
    @SerialName("owalls")
    data class Owalls(val style: OwallStyle = OwallStyle.ALL) : Recipe {
        override val kind get() = Kind.OWALLS
    }

    @Serializable
    @SerialName("lemmy")
    data class Lemmy(
        val community: String = "pics@lemmy.world",
        val sort: LemmySort = LemmySort.NEW,
        val postType: LemmyType = LemmyType.ALL,
    ) : Recipe {
        override val kind get() = Kind.LEMMY
    }

    @Serializable
    @SerialName("pixabay")
    data class Pixabay(
        val query: String = "",
        val category: PixabayCategory = PixabayCategory.PHOTOS,
        val portrait: Boolean = true,
        val landscape: Boolean = false,
        val color: PixabayColor = PixabayColor.ALL,
        val content: PixabayContent = PixabayContent.ALL,
    ) : Recipe {
        override val kind get() = Kind.PIXABAY
    }
}

fun Kind.newRecipe(): Recipe = when (this) {
    Kind.WALLHAVEN -> Recipe.Wallhaven()
    Kind.PIXIV -> Recipe.Pixiv()
    Kind.UNSPLASH -> Recipe.Unsplash()
    Kind.NEKOS_BEST -> Recipe.NekosBest()
    Kind.PANDORA -> Recipe.Pandora()
    Kind.FOLDER -> Recipe.Folder()
    Kind.FAVORITES -> Recipe.Favorites()
    Kind.SAVE_FOR_LATER -> Recipe.SaveForLater()
    Kind.COMBINE -> Recipe.Combine()
    Kind.PICSUM -> Recipe.Picsum()
    Kind.BING -> Recipe.Bing()
    Kind.WIKIPEDIA -> Recipe.Wikipedia()
    Kind.NASA -> Recipe.Nasa()
    Kind.SPOTLIGHT -> Recipe.Spotlight()
    Kind.PIXEL -> Recipe.Pixel()
    Kind.OWALLS -> Recipe.Owalls()
    Kind.LEMMY -> Recipe.Lemmy()
    Kind.PIXABAY -> Recipe.Pixabay()
}

val Recipe.inputs: List<String>
    get() = when (this) {
        is Recipe.SaveForLater -> listOfNotNull(sourceId)
        is Recipe.Combine -> sourceIds
        else -> emptyList()
    }

val Recipe.downloads: Boolean
    get() = when (this) {
        is Recipe.Wallhaven, is Recipe.Pixiv, is Recipe.Unsplash, is Recipe.NekosBest, is Recipe.Pandora,
        is Recipe.Picsum, is Recipe.Bing, is Recipe.Wikipedia, is Recipe.Nasa, is Recipe.Spotlight,
        is Recipe.Pixel, is Recipe.Owalls, is Recipe.Lemmy, is Recipe.Pixabay -> true
        is Recipe.Folder, is Recipe.Favorites, is Recipe.SaveForLater, is Recipe.Combine -> false
    }

@Serializable
data class Candidate(
    val id: String,
    val url: String,
    val pageUrl: String? = null,
    val title: String? = null,
    val artist: String? = null,
    val artistUrl: String? = null,
)

@Serializable
data class Saved(val image: Image, val savedAt: Long)

@Serializable
data class SourceState(
    val turn: Int = 0,
    val page: Int = 1,
    val candidates: List<Candidate> = emptyList(),
    val cursors: Map<String, String> = emptyMap(),
    val saved: List<Saved> = emptyList(),
)

fun List<Source>.reaches(from: String, to: String): Boolean {
    val byId = associateBy(Source::id)
    val seen = HashSet<String>()
    val pending = ArrayDeque(listOf(from))
    while (pending.isNotEmpty()) {
        val id = pending.removeFirst()
        if (id == to) return true
        if (seen.add(id)) byId[id]?.recipe?.inputs?.let(pending::addAll)
    }
    return false
}

fun List<Source>.users(id: String): List<Source> = filter { id in it.recipe.inputs }

fun List<Source>.dependents(id: String): Set<String> =
    filter { it.id != id && reaches(it.id, id) }.mapTo(HashSet(), Source::id)

fun List<Source>.closure(roots: Collection<String>): List<Source> {
    val byId = associateBy(Source::id)
    val seen = LinkedHashSet<String>()
    fun visit(id: String) {
        val source = byId[id] ?: return
        if (!seen.add(id)) return
        source.recipe.inputs.forEach(::visit)
    }
    roots.forEach(::visit)
    return seen.map(byId::getValue)
}

fun List<Source>.downloads(sourceId: String): Boolean = closure(listOf(sourceId)).any { it.recipe.downloads }

fun List<Source>.generatedName(base: String): String {
    val taken = mapTo(HashSet(), Source::name)
    return generateSequence(1) { it + 1 }.map { if (it == 1) base else "$base $it" }.first { it !in taken }
}

private val numberedName = Regex("""(.*\S) ([1-9]\d{0,8})""")

fun List<Source>.copyName(name: String): String {
    val taken = mapTo(HashSet(), Source::name)
    val match = numberedName.matchEntire(name)
    val base = match?.groupValues?.get(1) ?: name
    val first = match?.groupValues?.get(2)?.toInt()?.plus(1) ?: 2
    return generateSequence(first) { it + 1 }.map { "$base $it" }.first { it !in taken }
}

enum class Problem {
    NAME_TAKEN,
    WALLHAVEN_CATEGORY,
    WALLHAVEN_PURITY,
    WALLHAVEN_ASPECT,
    WALLHAVEN_KEY,
    PIXIV_ACCOUNT,
    PIXIV_CONTENT,
    PIXIV_NO_ADULT_RANKING,
    PIXIV_ASPECT,
    PIXIV_ARTIST,
    PIXIV_TAG,
    UNSPLASH_ASPECT,
    NEKOS_BEST_CATEGORY,
    PANDORA_CHANNEL,
    FOLDER_MISSING,
    SAVE_FOR_LATER_SOURCE,
    COMBINE_SOURCES,
    INPUT_MISSING,
    INPUT_CYCLE,
    SPOTLIGHT_ASPECT,
    PIXABAY_ASPECT,
    LEMMY_COMMUNITY,
}

fun AppData.problems(draft: Source): List<Problem> = buildList {
    val name = draft.name.trim()
    if (name.isNotEmpty() && sources.any { it.id != draft.id && it.name == name }) add(Problem.NAME_TAKEN)
    when (val recipe = draft.recipe) {
        is Recipe.Wallhaven -> {
            if (!recipe.general && !recipe.anime && !recipe.people) add(Problem.WALLHAVEN_CATEGORY)
            if (!recipe.sfw && !recipe.sketchy && !recipe.nsfw) add(Problem.WALLHAVEN_PURITY)
            if (!recipe.portrait && !recipe.landscape) add(Problem.WALLHAVEN_ASPECT)
            if (recipe.nsfw && wallhavenKey.isBlank()) add(Problem.WALLHAVEN_KEY)
        }
        is Recipe.Pixiv -> {
            if (pixiv == null) add(Problem.PIXIV_ACCOUNT)
            if (!recipe.safe && !recipe.suggestive && !recipe.adult) {
                add(Problem.PIXIV_CONTENT)
            } else if (recipe.feed == PixivFeed.RANKING && !recipe.safe && !recipe.suggestive && recipe.ranking.adultMode == null) {
                add(Problem.PIXIV_NO_ADULT_RANKING)
            }
            if (!recipe.portrait && !recipe.landscape) add(Problem.PIXIV_ASPECT)
            if (recipe.feed == PixivFeed.ARTIST && recipe.artistId == null) add(Problem.PIXIV_ARTIST)
            if (recipe.feed == PixivFeed.SEARCH && recipe.tag.isBlank()) add(Problem.PIXIV_TAG)
        }
        is Recipe.Unsplash -> if (!recipe.portrait && !recipe.landscape) add(Problem.UNSPLASH_ASPECT)
        is Recipe.NekosBest -> if (recipe.categories.isEmpty()) add(Problem.NEKOS_BEST_CATEGORY)
        is Recipe.Pandora -> if (recipe.channels.isEmpty()) add(Problem.PANDORA_CHANNEL)
        is Recipe.Folder -> if (recipe.treeUri.isEmpty()) add(Problem.FOLDER_MISSING)
        is Recipe.Favorites -> Unit
        is Recipe.SaveForLater -> if (recipe.sourceId == null) add(Problem.SAVE_FOR_LATER_SOURCE)
        is Recipe.Combine -> if (recipe.sourceIds.distinct().size < 2) add(Problem.COMBINE_SOURCES)
        is Recipe.Spotlight -> if (!recipe.portrait && !recipe.landscape) add(Problem.SPOTLIGHT_ASPECT)
        is Recipe.Pixabay -> if (!recipe.portrait && !recipe.landscape) add(Problem.PIXABAY_ASPECT)
        is Recipe.Lemmy -> if (recipe.community.isBlank()) add(Problem.LEMMY_COMMUNITY)
        is Recipe.Picsum, is Recipe.Bing, is Recipe.Wikipedia, is Recipe.Nasa, is Recipe.Pixel, is Recipe.Owalls -> Unit
    }
    val inputs = draft.recipe.inputs
    if (inputs.any { source(it) == null }) add(Problem.INPUT_MISSING)
    if (inputs.any { it == draft.id || sources.reaches(it, draft.id) }) add(Problem.INPUT_CYCLE)
}

fun AppData.eligibleInputs(draft: Source): List<Source> =
    sources.filter { it.id != draft.id && !sources.reaches(it.id, draft.id) }
