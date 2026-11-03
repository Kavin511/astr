package com.astroveda.app.ui.l10n

import com.astroveda.app.data.AstroSettings
import org.junit.Assert.fail
import java.lang.reflect.Modifier

/**
 * Completeness check for [Localized] string tables. For every non-English
 * language it walks the table (String properties, nested data classes, Lists
 * and Maps) against English and reports every leaf that:
 *  - is missing or blank,
 *  - still equals the English text (unless allowlisted),
 *  - has a different `{placeholder}` set from English, or
 *  - glues a letter straight onto a `{placeholder}` (suffixes must not attach
 *    to a slot; restructure the sentence instead).
 *
 * [allowlist] entries match a leaf path (e.g. `brand`, `tithiNames[3]`,
 * `labels[sunrise]`) or an English value (e.g. `Pushya`) that may legitimately
 * stay the same in every language.
 */
object L10nAssert {

    private val placeholder = Regex("""\{[A-Za-z_][A-Za-z0-9_]*\}""")
    private val gluedSuffix = Regex("""\{[A-Za-z_][A-Za-z0-9_]*\}[\p{L}\p{M}]""")

    fun assertComplete(vararg tables: Localized<*>, allowlist: Set<String> = emptySet()) {
        val problems = mutableListOf<String>()
        tables.forEachIndexed { i, table ->
            val tableName = table.en?.let { it::class.java.simpleName } ?: "table[$i]"
            for (lang in AstroSettings.Language.entries) {
                if (lang == AstroSettings.Language.ENGLISH) continue
                val translated = table.byLang[lang]
                if (translated == null) {
                    problems += "$tableName: no table for ${lang.code}"
                    continue
                }
                compare(table.en, translated, "", "$tableName/${lang.code}", allowlist, problems)
            }
        }
        if (problems.isNotEmpty()) {
            fail("${problems.size} localization problem(s):\n" + problems.joinToString("\n"))
        }
    }

    private fun compare(
        en: Any?,
        tr: Any?,
        path: String,
        where: String,
        allowlist: Set<String>,
        problems: MutableList<String>,
    ) {
        val at = "$where:${path.ifEmpty { "<root>" }}"
        when (en) {
            null -> Unit
            is String -> {
                if (tr !is String || tr.isBlank()) {
                    problems += "$at is missing or blank"
                    return
                }
                val allowed = path in allowlist || en in allowlist
                if (tr == en && en.any(Char::isLetter) && !allowed) problems += "$at is still English: \"$en\""
                val enSlots = placeholder.findAll(en).map { it.value }.toSet()
                val trSlots = placeholder.findAll(tr).map { it.value }.toSet()
                if (enSlots != trSlots) problems += "$at placeholders $trSlots differ from English $enSlots"
                if (gluedSuffix.containsMatchIn(tr)) problems += "$at attaches a suffix to a placeholder: \"$tr\""
            }
            is Map<*, *> -> {
                if (tr !is Map<*, *>) {
                    problems += "$at is not a map"
                    return
                }
                if (en.keys != tr.keys) problems += "$at keys ${tr.keys} differ from English ${en.keys}"
                en.forEach { (k, v) -> compare(v, tr[k], "$path[$k]", where, allowlist, problems) }
            }
            is List<*> -> {
                if (tr !is List<*> || tr.size != en.size) {
                    problems += "$at has ${(tr as? List<*>)?.size} entries, English has ${en.size}"
                    return
                }
                en.forEachIndexed { i, v -> compare(v, tr[i], "$path[$i]", where, allowlist, problems) }
            }
            else -> {
                if (!en::class.java.name.startsWith("com.astroveda")) return
                if (en::class.java.isEnum) return
                generateSequence<Class<*>>(en::class.java) { it.superclass }
                    .takeWhile { it != Any::class.java }
                    .flatMap { it.declaredFields.asSequence() }
                    .filterNot { Modifier.isStatic(it.modifiers) || it.isSynthetic }
                    .forEach { field ->
                        field.isAccessible = true
                        val child = if (path.isEmpty()) field.name else "$path.${field.name}"
                        compare(field.get(en), tr?.let(field::get), child, where, allowlist, problems)
                    }
            }
        }
    }
}
