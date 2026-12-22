package com.astroveda.app.data

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore

/**
 * The single DataStore backing both the user's own saved birth (legacy keys
 * read/written by [ProfileStore] and [UserProfile]) and the list of other saved
 * people under the `others` key ([PeopleStore]). One delegate keeps one
 * DataStore instance for the file across the process.
 */
internal val Context.astrProfileStore by preferencesDataStore("astr_profile")
