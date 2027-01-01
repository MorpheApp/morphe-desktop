/*
 * Copyright 2026 Morphe.
 * https://github.com/MorpheApp/morphe-desktop
 */

package app.morphe.engine.options

import app.morphe.patcher.patch.Patch
import app.morphe.patcher.patch.coerceOptionValue
import kotlin.reflect.KType
import kotlin.reflect.typeOf
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull

/** Serializes an option value into a [JsonElement]. */
fun optionValueToJson(value: Any?): JsonElement = when (value) {
    null -> JsonNull
    is JsonElement -> value
    is Boolean -> JsonPrimitive(value)
    is Number -> JsonPrimitive(value)
    is String -> JsonPrimitive(value)
    is List<*> -> buildJsonArray { value.forEach { add(optionValueToJson(it)) } }
    is Iterable<*> -> buildJsonArray { value.forEach { add(optionValueToJson(it)) } }
    is Array<*> -> buildJsonArray { value.forEach { add(optionValueToJson(it)) } }
    is Map<*, *> -> buildJsonObject {
        value.forEach { [k, v] ->
            require(k is String) {
                "Map keys must be of type String for serialization, but found: ${k?.let { it::class }}"
            }
            put(k, optionValueToJson(v))
        }
    }
    else -> JsonPrimitive(value.toString())
}

/** Converts a stored [JsonElement] into a display string for editing. */
fun optionValueFromJson(element: JsonElement): String = when (element) {
    is JsonNull -> ""
    is JsonArray -> element.joinToString(", ") { optionValueFromJson(it) }
    is JsonPrimitive -> element.content
    else -> element.toString()
}

/**
 * Deserializes a [JsonElement] to a typed value based on the option's [KType].
 */
fun deserializeOptionValue(element: JsonElement, type: KType): Any? {
    if (element is JsonNull) return null

    if (element is JsonPrimitive) {
        val classifier = type.classifier
        return when (classifier) {
            Boolean::class -> element.booleanOrNull
                ?: throw IllegalArgumentException("Expected Boolean, got: $element")
            Int::class -> element.intOrNull
                ?: throw IllegalArgumentException("Expected Int, got: $element")
            Long::class -> element.longOrNull
                ?: throw IllegalArgumentException("Expected Long, got: $element")
            Float::class -> element.floatOrNull
                ?: throw IllegalArgumentException("Expected Float, got: $element")
            Double::class -> element.doubleOrNull
                ?: throw IllegalArgumentException("Expected Double, got: $element")
            String::class -> element.content
            else -> element.content
        }
    }

    if (element is JsonArray) {
        val elementType = type.arguments.firstOrNull()?.type ?: typeOf<String>()
        return element.map { deserializeOptionValue(it, elementType) }
    }

    return element.toString()
}

/**
 * Converts `"patchName.optionKey" -> String` entries into nested option maps,
 * coercing values to their declared [KType].
 */
fun resolveFlatPatchOptions(
    patches: Set<Patch>,
    enabledPatches: Iterable<String>,
    flatOptions: Map<String, String>,
): Map<String, Map<String, Any?>> {
    val patchOptionTypes: Map<String, Map<String, KType>> = patches
        .filter { it.name != null }
        .associate { patch ->
            patch.name!! to patch.options.mapValues { [_, opt] -> opt.type }
        }

    return enabledPatches.associateWith { patchName ->
        flatOptions.filterKeys { it.startsWith("$patchName.") }
            .mapKeys { it.key.removePrefix("$patchName.") }
            .map { [optKey, strValue] ->
                val kType = patchOptionTypes[patchName]?.get(optKey)
                val coerced = if (kType != null) {
                    coerceOptionValue(kType, strValue) ?: strValue
                } else {
                    strValue
                }
                optKey to coerced
            }.toMap()
    }.filter { it.value.isNotEmpty() }
}

/**
 * Groups `"patchName.optionKey" -> rawString` entries into nested JSON objects for storage.
 */
fun groupFlatOptionsToJson(
    flatOptions: Map<String, String>,
    declaredTypes: Map<String, Map<String, KType?>> = emptyMap(),
): Map<String, Map<String, JsonElement>> {
    val grouped = mutableMapOf<String, MutableMap<String, JsonElement>>()
    for ([compoundKey, value] in flatOptions) {
        val dotIdx = compoundKey.indexOf('.')
        if (dotIdx <= 0) continue
        val patchName = compoundKey.substring(0, dotIdx)
        val optKey = compoundKey.substring(dotIdx + 1)
        val type = declaredTypes[patchName]?.get(optKey)
        val typed = type?.let { coerceOptionValue(it, value) }
        grouped.getOrPut(patchName) { mutableMapOf() }[optKey] =
            if (typed == null) JsonPrimitive(value) else optionValueToJson(typed)
    }
    return grouped
}

/** Parses CLI option strings (`-O`) into primitives, lists, or strings. */
fun parseCliOptionValue(value: String?): Any? {
    value ?: return null

    return when {
        value.startsWith("[") && value.endsWith("]") -> {
            val innerValue = value.substring(1, value.length - 1)

            buildList {
                var nestLevel = 0
                var insideQuote = false
                var escaped = false

                val item = buildString {
                    for (char in innerValue) {
                        when (char) {
                            '\\' -> {
                                if (escaped || nestLevel != 0) {
                                    append(char)
                                }

                                escaped = !escaped
                            }

                            '"', '\'' -> {
                                if (!escaped) {
                                    insideQuote = !insideQuote
                                } else {
                                    escaped = false
                                }

                                append(char)
                            }

                            '[' -> {
                                if (!insideQuote) {
                                    nestLevel++
                                }

                                append(char)
                            }

                            ']' -> {
                                if (!insideQuote) {
                                    nestLevel--

                                    if (nestLevel == -1) {
                                        return value
                                    }
                                }

                                append(char)
                            }

                            ',' -> if (nestLevel == 0) {
                                if (insideQuote) {
                                    append(char)
                                } else {
                                    add(parseCliOptionValue(toString()))
                                    setLength(0)
                                }
                            } else {
                                append(char)
                            }

                            else -> append(char)
                        }
                    }
                }

                if (item.isNotEmpty()) {
                    add(parseCliOptionValue(item))
                }
            }
        }

        value.startsWith("\"") && value.endsWith("\"") -> value.substring(1, value.length - 1)
        value.startsWith("'") && value.endsWith("'") -> value.substring(1, value.length - 1)
        value.endsWith("f") -> value.dropLast(1).toFloatOrNull() ?: value
        value.endsWith("L") -> value.dropLast(1).toLongOrNull() ?: value
        value.equals("true", ignoreCase = true) -> true
        value.equals("false", ignoreCase = true) -> false
        // A number written differently, such as 1.10 or 007, stays text until the option type is known
        value.toIntOrNull()?.toString() == value -> value.toInt()
        value.toLongOrNull()?.toString() == value -> value.toLong()
        value.toDoubleOrNull()?.toString() == value -> value.toDouble()
        value == "null" -> null
        value == "int[]" -> emptyList<Int>()
        value == "long[]" -> emptyList<Long>()
        value == "double[]" -> emptyList<Double>()
        value == "float[]" -> emptyList<Float>()
        value == "boolean[]" -> emptyList<Boolean>()
        value == "string[]" -> emptyList<String>()
        else -> value
    }
}
