package com.astroveda.app.data

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.astroveda.core.Ayanamsa
import com.astroveda.core.ChartConfig

/**
 * App-wide, Compose-observable user preferences for how charts are calculated
 * and drawn. Persisted with SharedPreferences so selections survive restarts;
 * reads happen through Compose state so the UI recomposes on change. Read by the
 * Kundli, Predictions and Settings screens; written by Settings and the Kundli chart tab.
 *
 * Call [init] once at app startup (see AstrApp).
 */
object AstroSettings {

    /** Visual layout of the chart — same data, different regional convention. */
    enum class ChartStyle { NORTH, SOUTH, EAST }

    /**
     * App/content language. [nativeLabel] is shown in the language picker in its
     * own script; [promptName] tells the AI which language to write readings in.
     * [code] is the ISO 639-1 code the astrocore phrase packs are keyed by.
     * ENGLISH is the default and needs no instruction.
     */
    enum class Language(val label: String, val nativeLabel: String, val promptName: String, val code: String) {
        ENGLISH("English", "English", "English", "en"),
        HINDI("Hindi", "हिन्दी", "Hindi", "hi"),
        BENGALI("Bengali", "বাংলা", "Bengali", "bn"),
        TELUGU("Telugu", "తెలుగు", "Telugu", "te"),
        MARATHI("Marathi", "मराठी", "Marathi", "mr"),
        TAMIL("Tamil", "தமிழ்", "Tamil", "ta"),
        GUJARATI("Gujarati", "ગુજરાતી", "Gujarati", "gu"),
        KANNADA("Kannada", "ಕನ್ನಡ", "Kannada", "kn"),
        MALAYALAM("Malayalam", "മലയാളം", "Malayalam", "ml"),
        PUNJABI("Punjabi", "ਪੰਜਾਬੀ", "Punjabi", "pa"),
        ODIA("Odia", "ଓଡ଼ିଆ", "Odia", "or"),
    }

    private const val PREFS = "astro_settings"
    private const val KEY_AYANAMSA = "ayanamsa"
    private const val KEY_STYLE = "chart_style"
    private const val KEY_LANGUAGE = "language"
    private const val KEY_LANG_CHOSEN = "language_chosen"

    private const val KEY_WALKTHROUGH_PENDING = "walkthrough_pending"

    private var prefs: SharedPreferences? = null

    private var ayanamsaState by mutableStateOf(Ayanamsa.LAHIRI)
    private var chartStyleState by mutableStateOf<ChartStyle?>(null)
    private var languageState by mutableStateOf(Language.ENGLISH)
    private var languageChosenState by mutableStateOf(false)
    private var walkthroughPendingState by mutableStateOf(false)

    /** Ayanamsa (sidereal zero-point). Changing it re-casts with a new config. */
    var ayanamsa: Ayanamsa
        get() = ayanamsaState
        set(value) {
            ayanamsaState = value
            prefs?.edit()?.putString(KEY_AYANAMSA, value.name)?.apply()
        }

    /** Preferred chart rendering style; follows the language until the user picks one. */
    var chartStyle: ChartStyle
        get() = chartStyleState ?: when (language) {
            Language.TAMIL, Language.TELUGU, Language.KANNADA, Language.MALAYALAM -> ChartStyle.SOUTH
            else -> ChartStyle.NORTH
        }
        set(value) {
            chartStyleState = value
            prefs?.edit()?.putString(KEY_STYLE, value.name)?.apply()
        }

    /** Language for AI-generated readings, chat and predictions. */
    var language: Language
        get() = languageState
        set(value) {
            languageState = value
            prefs?.edit()?.putString(KEY_LANGUAGE, value.name)?.apply()
        }

    /** True once the user has picked a language in first-run onboarding. */
    val languageChosen: Boolean get() = languageChosenState

    fun markLanguageChosen() {
        languageChosenState = true
        walkthroughPendingState = true
        prefs?.edit()
            ?.putBoolean(KEY_LANG_CHOSEN, true)
            ?.putBoolean(KEY_WALKTHROUGH_PENDING, true)
            ?.apply()
    }

    /** True from a new user's language choice until they finish or skip the walkthrough. */
    val walkthroughPending: Boolean get() = walkthroughPendingState

    fun markWalkthroughSeen() {
        walkthroughPendingState = false
        prefs?.edit()?.putBoolean(KEY_WALKTHROUGH_PENDING, false)?.apply()
    }

    /**
     * Instruction appended to AI prompts so readings/chat come back in the user's
     * language. Empty for English (the model's default). Kept here so every AI
     * client (chat, predictions, readings) stays consistent.
     */
    fun languageInstruction(): String =
        if (language == Language.ENGLISH) ""
        else "\n\nIMPORTANT: Write your entire reply in ${language.promptName} " +
            "(${language.nativeLabel}), in simple everyday language a non-expert can follow. " +
            "Keep proper nouns/planet names understandable to a ${language.promptName} speaker."

    /** Load saved preferences. Safe to call once at startup. */
    fun init(context: Context) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        prefs = p
        p.getString(KEY_AYANAMSA, null)?.let { runCatching { ayanamsaState = Ayanamsa.valueOf(it) } }
        p.getString(KEY_STYLE, null)?.let { runCatching { chartStyleState = ChartStyle.valueOf(it) } }
        p.getString(KEY_LANGUAGE, null)?.let { runCatching { languageState = Language.valueOf(it) } }
        languageChosenState = p.getBoolean(KEY_LANG_CHOSEN, false)
        walkthroughPendingState = p.getBoolean(KEY_WALKTHROUGH_PENDING, false)
    }

    /** Calculation config derived from the current settings. */
    fun chartConfig(): ChartConfig = ChartConfig(ayanamsa = ayanamsa)
}
