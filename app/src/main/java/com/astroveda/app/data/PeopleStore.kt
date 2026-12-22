package com.astroveda.app.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The user's saved charts for family and friends. One JSON string under the
 * `others` key in the shared `astr_profile` DataStore.
 */
object PeopleStore {

    private val K_OTHERS = stringPreferencesKey("others")

    private lateinit var appContext: Context
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _people = MutableStateFlow<List<Person>>(emptyList())
    val people: StateFlow<List<Person>> = _people.asStateFlow()

    fun init(context: Context) {
        appContext = context.applicationContext
        scope.launch { restore() }
    }

    /** Observable count used by free-tier UI to show "X of 3 saved". */
    val count: Int get() = _people.value.size

    fun get(id: String): Person? = _people.value.firstOrNull { it.id == id }

    fun canAdd(isPremium: Boolean): Boolean = PeopleOps.canAdd(_people.value, isPremium)

    /** Append [person]; the caller supplies a fresh id via [PeopleOps.newId]. */
    suspend fun add(person: Person) {
        mutate { PeopleOps.add(it, person) }
    }

    suspend fun update(person: Person) {
        mutate { PeopleOps.update(it, person) }
        if (Viewing.personId == person.id) withContext(Dispatchers.Default) { Viewing.switchTo(person) }
    }

    suspend fun delete(id: String) {
        mutate { PeopleOps.delete(it, id) }
        if (Viewing.personId == id) Viewing.backToMe()
    }

    /** Called from account deletion so the in-memory list drops along with the DataStore wipe. */
    fun clearInMemory() {
        _people.value = emptyList()
    }

    private suspend fun mutate(op: (List<Person>) -> List<Person>) {
        if (!::appContext.isInitialized) return
        val stored = appContext.astrProfileStore.edit { it[K_OTHERS] = PeopleOps.encode(op(PeopleOps.decode(it[K_OTHERS]))) }
        _people.value = PeopleOps.decode(stored[K_OTHERS])
    }

    private suspend fun restore() {
        val encoded = appContext.astrProfileStore.data.first()[K_OTHERS]
        _people.value = PeopleOps.decode(encoded)
    }
}
