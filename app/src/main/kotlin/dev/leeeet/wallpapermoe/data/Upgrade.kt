package dev.leeeet.wallpapermoe.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

inline fun <reified T> decodeUpgraded(text: String): T =
    moeJson.decodeFromJsonElement<T>(moeJson.parseToJsonElement(text).jsonObject.upgradedFromVersion2())

fun JsonObject.upgradedFromVersion2(): JsonObject {
    val sources = get("sources")?.jsonArray?.map(JsonElement::jsonObject) ?: return this
    val prepareOnly = sources
        .filter { it.recipe?.type == "keep_ready" && it.recipe?.get("save").isNull }
        .mapNotNull { source -> source.id?.let { it to source.recipe?.sourceId } }
        .toMap()
    val resolve = Resolver(prepareOnly)
    return JsonObject(
        buildMap {
            putAll(this@upgradedFromVersion2)
            put("sources", JsonArray(sources.filterNot { it.id in prepareOnly }.map { it.upgraded(resolve) }))
            get("home")?.let { put("home", it.feed(resolve)) }
            get("lock")?.let { put("lock", it.feed(resolve)) }
            get("next")?.let { next ->
                remove("next")
                put("prepared", JsonObject(next.jsonObject.mapValues { (_, image) -> JsonArray(listOf(image)) }))
            }
            get("states")?.let { states ->
                put(
                    "states",
                    JsonObject(
                        states.jsonObject
                            .filterKeys { it !in prepareOnly }
                            .mapValues { (_, state) -> JsonObject(state.jsonObject - "prepared") },
                    ),
                )
            }
        },
    )
}

private class Resolver(private val prepareOnly: Map<String, String?>) {
    operator fun invoke(id: String?): String? {
        val seen = HashSet<String>()
        var current = id
        while (current != null && current in prepareOnly) {
            if (!seen.add(current)) return null
            current = prepareOnly[current]
        }
        return current
    }
}

private fun JsonObject.upgraded(resolve: Resolver): JsonObject {
    val recipe = recipe ?: return this
    val upgraded = when (recipe.type) {
        "keep_ready" -> JsonObject(
            mapOf(
                "type" to JsonPrimitive("save_for_later"),
                "sourceId" to JsonPrimitive(resolve(recipe.sourceId)),
                "save" to recipe["save"].orNull,
            ),
        )
        "combine" -> JsonObject(
            recipe + ("sourceIds" to JsonArray(recipe["sourceIds"]?.jsonArray.orEmpty().mapNotNull { resolve(it.jsonPrimitive.content)?.let(::JsonPrimitive) })),
        )
        else -> recipe
    }
    return JsonObject(this + ("recipe" to upgraded))
}

private fun JsonElement.feed(resolve: Resolver): JsonElement =
    if (this is JsonObject) JsonObject(this + ("sourceId" to JsonPrimitive(resolve(sourceId)))) else this

private val JsonObject.id: String? get() = get("id")?.jsonPrimitive?.contentOrNull
private val JsonObject.recipe: JsonObject? get() = get("recipe")?.jsonObject
private val JsonObject.type: String? get() = get("type")?.jsonPrimitive?.contentOrNull
private val JsonObject.sourceId: String? get() = get("sourceId")?.jsonPrimitive?.contentOrNull
private val JsonElement?.isNull: Boolean get() = this == null || this is JsonNull
private val JsonElement?.orNull: JsonElement get() = this ?: JsonNull
