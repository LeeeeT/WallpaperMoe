package dev.leeeet.wallpapermoe.ui

import android.content.res.Resources
import android.icu.text.ListFormatter
import android.icu.text.NumberFormat
import android.text.format.Formatter
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import dev.leeeet.wallpapermoe.R
import dev.leeeet.wallpapermoe.model.AppData
import dev.leeeet.wallpapermoe.model.BingResolution
import dev.leeeet.wallpapermoe.model.CombineMode
import dev.leeeet.wallpapermoe.model.Frequency
import dev.leeeet.wallpapermoe.model.LemmySort
import dev.leeeet.wallpapermoe.model.LemmyType
import dev.leeeet.wallpapermoe.model.OwallStyle
import dev.leeeet.wallpapermoe.model.PixabayCategory
import dev.leeeet.wallpapermoe.model.PixabayColor
import dev.leeeet.wallpapermoe.model.PixabayContent
import dev.leeeet.wallpapermoe.model.Image
import dev.leeeet.wallpapermoe.model.Kind
import dev.leeeet.wallpapermoe.model.Pick
import dev.leeeet.wallpapermoe.model.PixivFeed
import dev.leeeet.wallpapermoe.model.PixivRanking
import dev.leeeet.wallpapermoe.model.Problem
import dev.leeeet.wallpapermoe.model.Provider
import dev.leeeet.wallpapermoe.model.Recipe
import dev.leeeet.wallpapermoe.model.Refresh
import dev.leeeet.wallpapermoe.model.Screen
import dev.leeeet.wallpapermoe.model.Sorting
import dev.leeeet.wallpapermoe.model.Source
import dev.leeeet.wallpapermoe.source.Failure
import dev.leeeet.wallpapermoe.source.forAccount
import java.util.Locale
import kotlin.math.roundToInt

val Screen.label: Int
    @StringRes get() = when (this) {
        Screen.HOME -> R.string.screen_home
        Screen.LOCK -> R.string.screen_lock
    }

val Kind.label: Int
    @StringRes get() = when (this) {
        Kind.WALLHAVEN -> R.string.kind_wallhaven
        Kind.PIXIV -> R.string.kind_pixiv
        Kind.UNSPLASH -> R.string.kind_unsplash
        Kind.NEKOS_BEST -> R.string.kind_nekos_best
        Kind.PANDORA -> R.string.kind_pandora
        Kind.FOLDER -> R.string.kind_folder
        Kind.FAVORITES -> R.string.kind_favorites
        Kind.SAVE_FOR_LATER -> R.string.kind_save_for_later
        Kind.COMBINE -> R.string.kind_combine
        Kind.PICSUM -> R.string.kind_picsum
        Kind.BING -> R.string.kind_bing
        Kind.WIKIPEDIA -> R.string.kind_wikipedia
        Kind.NASA -> R.string.kind_nasa
        Kind.SPOTLIGHT -> R.string.kind_spotlight
        Kind.PIXEL -> R.string.kind_pixel
        Kind.OWALLS -> R.string.kind_owalls
        Kind.LEMMY -> R.string.kind_lemmy
        Kind.PIXABAY -> R.string.kind_pixabay
    }

val Kind.pickerDetail: Int
    @StringRes get() = when (this) {
        Kind.WALLHAVEN -> R.string.source_picker_wallhaven
        Kind.PIXIV -> R.string.source_picker_pixiv
        Kind.UNSPLASH -> R.string.source_picker_unsplash
        Kind.NEKOS_BEST -> R.string.source_picker_nekos_best
        Kind.PANDORA -> R.string.source_picker_pandora
        Kind.FOLDER -> R.string.kind_folder_detail
        Kind.FAVORITES -> R.string.source_picker_favorites
        Kind.SAVE_FOR_LATER -> R.string.source_picker_save_for_later
        Kind.COMBINE -> R.string.source_picker_combine
        Kind.PICSUM -> R.string.source_picker_picsum
        Kind.BING -> R.string.source_picker_bing
        Kind.WIKIPEDIA -> R.string.source_picker_wikipedia
        Kind.NASA -> R.string.source_picker_nasa
        Kind.SPOTLIGHT -> R.string.source_picker_spotlight
        Kind.PIXEL -> R.string.source_picker_pixel
        Kind.OWALLS -> R.string.source_picker_owalls
        Kind.LEMMY -> R.string.source_picker_lemmy
        Kind.PIXABAY -> R.string.source_picker_pixabay
    }

val Provider.label: Int
    @StringRes get() = when (this) {
        Provider.WALLHAVEN -> R.string.kind_wallhaven
        Provider.PIXIV -> R.string.kind_pixiv
        Provider.UNSPLASH -> R.string.kind_unsplash
        Provider.NEKOS_BEST -> R.string.kind_nekos_best
        Provider.PANDORA -> R.string.kind_pandora
        Provider.FOLDER -> R.string.kind_folder
        Provider.PICSUM -> R.string.kind_picsum
        Provider.BING -> R.string.kind_bing
        Provider.WIKIPEDIA -> R.string.kind_wikipedia
        Provider.NASA -> R.string.kind_nasa
        Provider.SPOTLIGHT -> R.string.kind_spotlight
        Provider.PIXEL -> R.string.kind_pixel
        Provider.OWALLS -> R.string.kind_owalls
        Provider.LEMMY -> R.string.kind_lemmy
        Provider.PIXABAY -> R.string.kind_pixabay
    }

val Pick.label: Int
    @StringRes get() = when (this) {
        Pick.RANDOM -> R.string.source_name_random
        Pick.IN_TURN -> R.string.source_name_round_robin
    }

val Sorting.label: Int
    @StringRes get() = when (this) {
        Sorting.RANDOM -> R.string.sorting_random
        Sorting.NEWEST -> R.string.sorting_newest
        Sorting.TOPLIST -> R.string.sorting_toplist
        Sorting.VIEWS -> R.string.sorting_views
        Sorting.FAVORITES -> R.string.sorting_favorites
    }

val PixivFeed.label: Int
    @StringRes get() = when (this) {
        PixivFeed.RANKING -> R.string.pixiv_feed_ranking
        PixivFeed.FOLLOWING -> R.string.pixiv_feed_following
        PixivFeed.RECOMMENDED -> R.string.pixiv_feed_recommended
        PixivFeed.BOOKMARKS -> R.string.pixiv_feed_bookmarks
        PixivFeed.PRIVATE_BOOKMARKS -> R.string.pixiv_feed_private_bookmarks
        PixivFeed.ARTIST -> R.string.pixiv_feed_artist
        PixivFeed.SEARCH -> R.string.pixiv_feed_search
    }

val PixivRanking.label: Int
    @StringRes get() = when (this) {
        PixivRanking.DAILY -> R.string.pixiv_ranking_daily
        PixivRanking.WEEKLY -> R.string.pixiv_ranking_weekly
        PixivRanking.MONTHLY -> R.string.pixiv_ranking_monthly
        PixivRanking.ROOKIE -> R.string.pixiv_ranking_rookie
        PixivRanking.ORIGINAL -> R.string.pixiv_ranking_original
        PixivRanking.MALE -> R.string.pixiv_ranking_male
        PixivRanking.FEMALE -> R.string.pixiv_ranking_female
    }

val BingResolution.label: String
    get() = suffix.replace("x", " × ")

val OwallStyle.label: Int
    @StringRes get() = when (this) {
        OwallStyle.ALL -> R.string.owalls_all
        OwallStyle.LIGHT -> R.string.owalls_light
        OwallStyle.DARK -> R.string.owalls_dark
    }

val LemmySort.label: Int
    @StringRes get() = when (this) {
        LemmySort.ACTIVE -> R.string.lemmy_sort_active
        LemmySort.HOT -> R.string.lemmy_sort_hot
        LemmySort.NEW -> R.string.lemmy_sort_new
        LemmySort.OLD -> R.string.lemmy_sort_old
        LemmySort.TOP_DAY -> R.string.lemmy_sort_top_day
        LemmySort.TOP_WEEK -> R.string.lemmy_sort_top_week
        LemmySort.TOP_MONTH -> R.string.lemmy_sort_top_month
        LemmySort.TOP_YEAR -> R.string.lemmy_sort_top_year
        LemmySort.TOP_ALL -> R.string.lemmy_sort_top_all
        LemmySort.MOST_COMMENTS -> R.string.lemmy_sort_most_comments
        LemmySort.NEW_COMMENTS -> R.string.lemmy_sort_new_comments
        LemmySort.TOP_HOUR -> R.string.lemmy_sort_top_hour
        LemmySort.TOP_SIX_HOUR -> R.string.lemmy_sort_top_six_hours
        LemmySort.TOP_TWELVE_HOUR -> R.string.lemmy_sort_top_twelve_hours
        LemmySort.TOP_THREE_MONTHS -> R.string.lemmy_sort_top_three_months
        LemmySort.TOP_SIX_MONTHS -> R.string.lemmy_sort_top_six_months
        LemmySort.TOP_NINE_MONTHS -> R.string.lemmy_sort_top_nine_months
    }

val LemmyType.label: Int
    @StringRes get() = when (this) {
        LemmyType.ALL -> R.string.lemmy_type_all
        LemmyType.LOCAL -> R.string.lemmy_type_local
    }

val PixabayCategory.label: Int
    @StringRes get() = when (this) {
        PixabayCategory.PHOTOS -> R.string.pixabay_photos
        PixabayCategory.ILLUSTRATIONS -> R.string.pixabay_illustrations
        PixabayCategory.VECTORS -> R.string.pixabay_vectors
    }

val PixabayColor.label: Int
    @StringRes get() = when (this) {
        PixabayColor.ALL -> R.string.pixabay_color_all
        PixabayColor.RED -> R.string.pixabay_color_red
        PixabayColor.GREEN -> R.string.pixabay_color_green
        PixabayColor.BLUE -> R.string.pixabay_color_blue
        PixabayColor.YELLOW -> R.string.pixabay_color_yellow
        PixabayColor.TURQUOISE -> R.string.pixabay_color_turquoise
        PixabayColor.LILAC -> R.string.pixabay_color_lilac
        PixabayColor.PINK -> R.string.pixabay_color_pink
        PixabayColor.WHITE -> R.string.pixabay_color_white
        PixabayColor.GRAY -> R.string.pixabay_color_gray
        PixabayColor.BLACK -> R.string.pixabay_color_black
        PixabayColor.BROWN -> R.string.pixabay_color_brown
    }

val PixabayContent.label: Int
    @StringRes get() = when (this) {
        PixabayContent.ALL -> R.string.pixabay_content_all
        PixabayContent.AUTHENTIC -> R.string.pixabay_content_authentic
        PixabayContent.AI -> R.string.pixabay_content_ai
    }

val Refresh.label: Int
    @StringRes get() = when (this) {
        Refresh.NEVER -> R.string.cache_refresh_never
        Refresh.HOURLY -> R.string.cache_refresh_hourly
        Refresh.SIX_HOURS -> R.string.cache_refresh_6_hours
        Refresh.DAILY -> R.string.cache_refresh_daily
    }

val CombineMode.label: Int
    @StringRes get() = when (this) {
        CombineMode.RANDOM -> R.string.source_name_random
        CombineMode.IN_TURN -> R.string.source_name_round_robin
        CombineMode.FIRST_AVAILABLE -> R.string.source_name_fallthrough
    }

val CombineMode.detail: Int
    @StringRes get() = when (this) {
        CombineMode.RANDOM -> R.string.random_description
        CombineMode.IN_TURN -> R.string.round_robin_description
        CombineMode.FIRST_AVAILABLE -> R.string.fallthrough_description
    }

val Frequency.label: Int
    @StringRes get() = when (this) {
        Frequency.EVERY_SCREEN_OFF -> R.string.interval_every_screen_off
        Frequency.HOURLY -> R.string.interval_1_hour
        Frequency.SIX_HOURS -> R.string.interval_6_hours
        Frequency.DAILY -> R.string.interval_24_hours
        Frequency.NEVER -> R.string.interval_never
    }

val Problem.label: Int
    @StringRes get() = when (this) {
        Problem.NAME_TAKEN -> R.string.problem_name_taken
        Problem.WALLHAVEN_CATEGORY -> R.string.problem_wallhaven_category
        Problem.WALLHAVEN_PURITY -> R.string.problem_wallhaven_purity
        Problem.WALLHAVEN_ASPECT, Problem.PIXIV_ASPECT, Problem.UNSPLASH_ASPECT,
        Problem.SPOTLIGHT_ASPECT, Problem.PIXABAY_ASPECT -> R.string.problem_aspect
        Problem.WALLHAVEN_KEY -> R.string.problem_wallhaven_key
        Problem.PIXIV_ACCOUNT -> R.string.problem_pixiv_account
        Problem.PIXIV_CONTENT -> R.string.problem_pixiv_content
        Problem.PIXIV_NO_ADULT_RANKING -> R.string.problem_pixiv_no_adult_ranking
        Problem.PIXIV_ARTIST -> R.string.problem_pixiv_artist
        Problem.PIXIV_TAG -> R.string.problem_pixiv_tag
        Problem.NEKOS_BEST_CATEGORY -> R.string.problem_nekos_best_category
        Problem.PANDORA_CHANNEL -> R.string.problem_pandora_channel
        Problem.FOLDER_MISSING -> R.string.problem_folder_missing
        Problem.SAVE_FOR_LATER_SOURCE -> R.string.problem_save_for_later_source
        Problem.COMBINE_SOURCES -> R.string.problem_combine_sources
        Problem.INPUT_MISSING -> R.string.problem_input_missing
        Problem.INPUT_CYCLE -> R.string.problem_input_cycle
        Problem.LEMMY_COMMUNITY -> R.string.problem_lemmy_community
    }

fun Failure.message(resources: Resources): String = when (this) {
    Failure.NoSource -> resources.getString(R.string.failure_no_source)
    is Failure.SignIn -> resources.getString(R.string.failure_sign_in, resources.getString(provider.label))
    is Failure.Unavailable -> resources.getString(R.string.failure_unavailable, resources.getString(provider.label))
    is Failure.Empty -> resources.getString(R.string.failure_empty, resources.getString(provider.label))
    is Failure.Download -> resources.getString(R.string.failure_download, resources.getString(provider.label))
    Failure.FolderDenied -> resources.getString(R.string.failure_folder_denied)
    Failure.FavoritesEmpty -> resources.getString(R.string.failure_favorites_empty)
    Failure.Metered -> resources.getString(R.string.failure_metered)
    Failure.Storage -> resources.getString(R.string.failure_storage)
    Failure.Unexpected -> resources.getString(R.string.failure_unexpected)
}

fun String.categoryLabel(): String = replaceFirstChar { it.titlecase(Locale.ROOT) }

@Composable
fun Source.summary(data: AppData): String = when (val recipe = recipe) {
    is Recipe.Wallhaven -> stringResource(
        recipe.sorting.summary,
        recipe.query.trim().ifEmpty { null }?.let { stringResource(R.string.summary_search, it) }
            ?: stringResource(R.string.summary_any_wallpaper),
    )
    is Recipe.Pixiv -> when (recipe.feed) {
        PixivFeed.RANKING -> stringResource(R.string.summary_pixiv_ranking, stringResource(recipe.ranking.label))
        PixivFeed.ARTIST -> stringResource(R.string.summary_pixiv_artist, recipe.artistId ?: recipe.artist.trim())
        PixivFeed.SEARCH -> {
            val tag = stringResource(R.string.summary_search, recipe.tag.trim())
            val minBookmarks = recipe.forAccount(data.pixiv).minBookmarks
            if (minBookmarks > 0) {
                stringResource(R.string.summary_pair, tag, pluralStringResource(R.plurals.summary_min_bookmarks, minBookmarks, count(minBookmarks)))
            } else {
                tag
            }
        }
        else -> stringResource(recipe.feed.label)
    }
    is Recipe.Unsplash -> stringResource(
        R.string.summary_at_random,
        recipe.query.trim().ifEmpty { null }?.let { stringResource(R.string.summary_search, it) }
            ?: stringResource(R.string.summary_unsplash_wallpapers),
    )
    is Recipe.NekosBest -> stringResource(recipe.pick.summary, pluralStringResource(R.plurals.summary_kinds, recipe.categories.size, recipe.categories.size))
    is Recipe.Pandora -> joined(recipe.channels.map { it.name })
    is Recipe.Folder -> stringResource(recipe.pick.summary, recipe.label)
    is Recipe.Favorites -> stringResource(
        recipe.pick.summary,
        pluralStringResource(R.plurals.summary_wallpapers, data.favorites.size, data.favorites.size),
    )
    is Recipe.Picsum -> stringResource(recipe.pick.summary, stringResource(R.string.summary_picsum_photos))
    is Recipe.Bing -> stringResource(R.string.summary_pair, recipe.resolution.label, stringResource(R.string.summary_bing_pictures))
    is Recipe.Wikipedia -> stringResource(recipe.pick.summary, stringResource(R.string.summary_wikipedia_pictures))
    is Recipe.Nasa -> stringResource(recipe.pick.summary, stringResource(R.string.summary_nasa_pictures))
    is Recipe.Spotlight -> {
        val country = recipe.country.ifBlank { LocalConfiguration.current.locales[0].country }
        stringResource(R.string.summary_pair, stringResource(R.string.kind_spotlight), country)
    }
    is Recipe.Pixel -> stringResource(
        R.string.summary_pair,
        recipe.category.ifEmpty { stringResource(R.string.pixel_category_all) },
        stringResource(R.string.kind_pixel),
    )
    is Recipe.Owalls -> stringResource(recipe.style.label)
    is Recipe.Lemmy -> stringResource(
        R.string.summary_pair,
        recipe.community.trim().ifEmpty { stringResource(R.string.kind_lemmy) },
        stringResource(recipe.sort.label),
    )
    is Recipe.Pixabay -> stringResource(
        R.string.summary_pair,
        recipe.query.trim().ifEmpty { null }?.let { stringResource(R.string.summary_search, it) }
            ?: stringResource(R.string.summary_any_wallpaper),
        stringResource(recipe.category.label),
    )
    is Recipe.SaveForLater -> {
        val name = data.source(recipe.sourceId)?.name.orEmpty()
        stringResource(R.string.summary_pair, name, pluralStringResource(R.plurals.summary_saved, recipe.save.count, recipe.save.count))
    }
    is Recipe.Combine -> stringResource(
        recipe.mode.summary,
        pluralStringResource(R.plurals.summary_sources, recipe.sourceIds.size, recipe.sourceIds.size),
    )
}

private val Pick.summary: Int
    @StringRes get() = when (this) {
        Pick.RANDOM -> R.string.summary_at_random
        Pick.IN_TURN -> R.string.summary_in_turn
    }

private val CombineMode.summary: Int
    @StringRes get() = when (this) {
        CombineMode.RANDOM -> R.string.summary_at_random
        CombineMode.IN_TURN -> R.string.summary_in_turn
        CombineMode.FIRST_AVAILABLE -> R.string.summary_first_available
    }

private val Sorting.summary: Int
    @StringRes get() = when (this) {
        Sorting.RANDOM -> R.string.summary_at_random
        Sorting.NEWEST -> R.string.summary_newest_first
        Sorting.TOPLIST -> R.string.summary_top_list
        Sorting.VIEWS -> R.string.summary_most_viewed_first
        Sorting.FAVORITES -> R.string.summary_most_favorited_first
    }

@Composable
private fun joined(items: List<String>): String =
    ListFormatter.getInstance(LocalConfiguration.current.locales[0]).format(items)

@Composable
fun count(value: Int): String = NumberFormat.getIntegerInstance(LocalConfiguration.current.locales[0]).format(value)

@Composable
fun percent(value: Float): String = stringResource(R.string.percent, (value * 100).roundToInt())

@Composable
fun bytes(value: Long): String = Formatter.formatShortFileSize(LocalContext.current, value)

@Composable
fun Image.label(position: Int, count: Int): String =
    artist?.let { stringResource(R.string.wallpaper_label_by_artist, position, count, it) }
        ?: stringResource(R.string.wallpaper_label, position, count)
