package com.astroveda.app.data

import com.astroveda.core.BirthInput
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.UUID

/**
 * Serializable copy of [BirthInput] — [BirthInput] lives in the shared engine
 * module (no kotlinx.serialization dependency), so persisted people keep their
 * own stable shape here.
 */
@Serializable
data class SavedBirth(
    val year: Int,
    val month: Int,
    val day: Int,
    val hour: Int,
    val minute: Int,
    val second: Int,
    val tz: String,
    val lat: Double,
    val lon: Double,
    val name: String = "",
)

fun SavedBirth.toBirthInput(): BirthInput = BirthInput(
    year = year, month = month, day = day,
    hour = hour, minute = minute, second = second,
    tz = tz, lat = lat, lon = lon, name = name,
)

fun BirthInput.toSavedBirth(): SavedBirth = SavedBirth(
    year = year, month = month, day = day,
    hour = hour, minute = minute, second = second,
    tz = tz, lat = lat, lon = lon, name = name,
)

/** A saved chart for someone other than the user. */
@Serializable
data class Person(
    val id: String,
    val birth: SavedBirth,
    val ayanamsa: String,
    val cityLabel: String? = null,
    val relation: String? = null,
)

/**
 * Pure list/limit/JSON logic for the people list, kept free of Android types so
 * every rule is exercised from JVM tests.
 */
object PeopleOps {

    /** Free users keep themselves plus up to two others. */
    const val FREE_LIMIT_OTHERS: Int = 2

    private val json = Json { ignoreUnknownKeys = true }
    private val listSerializer = ListSerializer(Person.serializer())

    fun newId(): String = UUID.randomUUID().toString()

    /** Append [person] (no identity check — callers ensure the id is unique). */
    fun add(list: List<Person>, person: Person): List<Person> = list + person

    /** Replace the entry with [person]'s id, or return [list] unchanged when no match. */
    fun update(list: List<Person>, person: Person): List<Person> =
        list.map { if (it.id == person.id) person else it }

    fun delete(list: List<Person>, id: String): List<Person> =
        list.filterNot { it.id == id }

    /**
     * True when the free user may add one more person (Premium is unbounded).
     * Lapsed Premium is handled by the caller — they keep everyone, only new
     * adds are blocked, so this still answers "may I add" correctly.
     */
    fun canAdd(list: List<Person>, isPremium: Boolean): Boolean =
        isPremium || list.size < FREE_LIMIT_OTHERS

    fun encode(list: List<Person>): String = json.encodeToString(listSerializer, list)

    fun decode(text: String?): List<Person> {
        if (text.isNullOrBlank()) return emptyList()
        return runCatching { json.decodeFromString(listSerializer, text) }.getOrNull().orEmpty()
    }
}
