package com.astroveda.core

enum class Gana { DEVA, MANUSHYA, RAKSHASA }

enum class Nadi { AADI, MADHYA, ANTYA }

/** Varna in ascending Guna Milan rank (Shudra 1 … Brahmin 4). */
enum class Varna { SHUDRA, VAISHYA, KSHATRIYA, BRAHMIN }

enum class Yoni {
    HORSE, ELEPHANT, SHEEP, SERPENT, DOG, CAT, RAT,
    COW, BUFFALO, TIGER, DEER, MONKEY, MONGOOSE, LION,
}

enum class Relation { FRIEND, NEUTRAL, ENEMY }

/**
 * Natal temperament attributes read from the Moon's nakshatra (gana, yoni,
 * nadi) or sign (varna) — the same tables [GunaMilan] scores with.
 */
object NatalAttributes {

    fun gana(nakshatraIndex: Int): Gana = Gana.entries[GunaMilan.GANA_BY_NAKSHATRA[nakshatraIndex]]

    fun yoni(nakshatraIndex: Int): Yoni = Yoni.entries[GunaMilan.YONI_BY_NAKSHATRA[nakshatraIndex]]

    fun nadi(nakshatraIndex: Int): Nadi = Nadi.entries[GunaMilan.NADI_BY_NAKSHATRA[nakshatraIndex]]

    fun varna(signIndex: Int): Varna = Varna.entries[GunaMilan.VARNA_BY_SIGN.getValue(signIndex) - 1]
}

/** Natural (naisargika) planetary friendship among the seven classical planets. */
object PlanetRelations {

    /** How [a] regards [b]; not symmetric (e.g. Moon → Mercury is FRIEND, Mercury → Moon is ENEMY). */
    fun relation(a: String, b: String): Relation =
        when (GunaMilan.FRIENDSHIP.getValue(a).getValue(b)) {
            "F" -> Relation.FRIEND
            "N" -> Relation.NEUTRAL
            else -> Relation.ENEMY
        }
}
