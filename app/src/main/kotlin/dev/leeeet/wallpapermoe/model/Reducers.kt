package dev.leeeet.wallpapermoe.model

fun AppData.blobs(): Set<String> = buildSet {
    shown.values.forEach { add(it.image.blob) }
    prepared.values.forEach { images -> images.forEach { add(it.blob) } }
    history.forEach { add(it.blob) }
    favorites.forEach { add(it.blob) }
    states.values.forEach { state -> state.saved.forEach { add(it.image.blob) } }
}

fun AppData.normalized(): AppData {
    val ids = sources.mapTo(HashSet(), Source::id)
    return copy(
        home = home.takeIf { it.sourceId == null || it.sourceId in ids } ?: home.copy(sourceId = null),
        lock = lock?.let { feed -> feed.takeIf { it.sourceId == null || it.sourceId in ids } ?: feed.copy(sourceId = null) },
        shown = if (lock == null) shown - Screen.LOCK else shown,
        prepared = prepared.filter { (screen, images) -> images.isNotEmpty() && feed(screen)?.sourceId?.let { it in ids } == true },
        history = history.take(HISTORY_LIMIT),
        states = states.filterKeys(ids::contains),
    )
}

fun AppData.withSource(draft: Source): AppData {
    val source = draft.copy(name = draft.name.trim())
    val existing = source(source.id)
    val next = if (existing == null) sources + source else sources.map { if (it.id == source.id) source else it }
    val stale = if (existing == null || existing.recipe == source.recipe) {
        emptySet()
    } else {
        next.dependents(source.id) + source.id
    }
    return copy(sources = next, states = states - stale, prepared = prepared.filterKeys { feed(it)?.sourceId !in stale }).normalized()
}

fun AppData.withCopy(id: String, copyId: String): AppData {
    val index = sources.indexOfFirst { it.id == id }
    if (index < 0) return this
    val original = sources[index]
    val copy = original.copy(id = copyId, name = sources.copyName(original.name))
    return copy(sources = sources.toMutableList().apply { add(index + 1, copy) })
}

fun AppData.withoutSource(id: String): AppData =
    copy(sources = sources.filterNot { it.id == id }).normalized()

fun AppData.withSourceOrder(ids: List<String>): AppData {
    val rank = ids.withIndex().associate { it.value to it.index }
    return copy(sources = sources.sortedBy { rank[it.id] ?: Int.MAX_VALUE })
}

fun AppData.withFeed(screen: Screen, feed: Feed?): AppData = when (screen) {
    Screen.HOME -> copy(home = feed ?: Feed())
    Screen.LOCK -> copy(lock = feed)
}.copy(prepared = if (this.feed(screen)?.sourceId == feed?.sourceId) prepared else prepared - screen).normalized()

enum class Placement { HOME, LOCK, BOTH }

fun AppData.placing(sourceId: String, placement: Placement): AppData {
    val own = lock ?: home
    val split = if (lock == null) copy(shown = shown + listOfNotNull(shown[Screen.HOME]?.let { Screen.LOCK to it })) else this
    return when (placement) {
        Placement.HOME -> split.withFeed(Screen.LOCK, own).withFeed(Screen.HOME, home.copy(sourceId = sourceId))
        Placement.LOCK -> split.withFeed(Screen.LOCK, own.copy(sourceId = sourceId))
        Placement.BOTH -> withFeed(Screen.LOCK, null).withFeed(Screen.HOME, home.copy(sourceId = sourceId))
    }
}

fun AppData.withActiveFeed(screen: Screen, change: (Feed) -> Feed): AppData =
    withFeed(feedOwner(screen), change(activeFeed(screen)))

fun AppData.separatingLock(): AppData =
    if (lock == null) withFeed(Screen.LOCK, home) else this

fun AppData.withAppearance(screen: Screen, appearance: Appearance): AppData = when (screen) {
    Screen.HOME -> copy(homeAppearance = appearance)
    Screen.LOCK -> copy(lockAppearance = appearance)
}

fun AppData.withNext(screen: Screen, image: Image): AppData =
    copy(prepared = prepared + (screen to listOf(image) + prepared(screen).filterNot { it.id == image.id })).normalized()

fun AppData.withPrepared(screen: Screen, image: Image): AppData =
    copy(prepared = prepared + (screen to prepared(screen) + image)).normalized()

fun AppData.showing(screen: Screen, image: Image, now: Long): AppData = copy(
    shown = shown + (screen to Shown(image, now)),
    prepared = prepared + (screen to prepared(screen).filterNot { it.id == image.id }),
    history = (listOf(image) + history.filterNot { it.id == image.id }).take(HISTORY_LIMIT),
).normalized()

fun AppData.withFavorite(image: Image, favorite: Boolean): AppData = copy(
    favorites = favorites.filterNot { it.id == image.id }.let { if (favorite) listOf(image) + it else it },
)

fun AppData.withFavoriteAt(image: Image, index: Int): AppData =
    if (isFavorite(image)) this else copy(favorites = favorites.toMutableList().apply { add(index.coerceIn(0, size), image) })

fun List<Image>.including(favorites: List<Image>): List<Image> {
    val shown = mapTo(HashSet(), Image::id)
    val result = toMutableList()
    var anchor = -1
    for (favorite in favorites) {
        if (favorite.id in shown) {
            anchor = result.indexOfFirst { it.id == favorite.id }
        } else {
            anchor += 1
            result.add(anchor, favorite)
        }
    }
    return result
}

fun AppData.withFavoriteOrder(ids: List<String>): AppData {
    val rank = ids.withIndex().associate { it.value to it.index }
    return copy(favorites = favorites.sortedBy { rank[it.id] ?: Int.MAX_VALUE })
}

fun AppData.withState(sourceId: String, transform: (SourceState) -> SourceState): AppData =
    if (source(sourceId) == null) this else copy(states = states + (sourceId to transform(state(sourceId))))

fun AppData.due(screen: Screen, now: Long): Boolean {
    val feed = feed(screen) ?: return false
    if (feed.sourceId == null) return false
    val last = shown[screen]?.changedAt ?: return true
    val minutes = feed.frequency.minutes ?: return false
    return now < last || now - last >= minutes * 60_000
}

fun AppData.withPixiv(account: PixivAccount?): AppData {
    val pixivSources = sources.filter { it.recipe is Recipe.Pixiv }.mapTo(HashSet(), Source::id)
    return copy(
        pixiv = account,
        states = states.mapValues { (id, state) ->
            if (id in pixivSources) state.copy(candidates = emptyList(), cursors = emptyMap()) else state
        },
    )
}
