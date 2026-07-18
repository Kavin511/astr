package com.astroveda.app.data

/**
 * An AI astrologer companion. Adopts AstroTalk's discovery-card shape but with
 * HONEST metadata only — specialties, languages, style, price. Deliberately NO
 * fabricated order counts / years of experience / human star ratings (that's the
 * deceptive pattern flagged in SCOPE.md). Personas are clearly labelled AI.
 */
data class Persona(
    val id: String,
    val name: String,
    val tagline: String,
    val specialties: List<String>,
    val languages: List<String>,
    val pricePerMin: Int,     // in rupees
    val freeMinutes: Int = 2,
    val accent: Long,          // avatar background (ARGB)
)

object Personas {
    val CATEGORIES = listOf("All", "Love", "Career", "Marriage", "Numerology", "Tarot", "Health")

    val ALL: List<Persona> = listOf(
        Persona("aarav", "Aarav", "Direct, practical guidance",
            listOf("Vedic", "Career"), listOf("Hindi", "English"), 19, accent = 0xFF6C4AB6),
        Persona("meera", "Meera", "Warm and reassuring",
            listOf("Love", "Vedic"), listOf("Hindi", "English", "Marathi"), 19, accent = 0xFFB5476A),
        Persona("rohan", "Rohan", "Clear answers on marriage",
            listOf("Marriage", "Vedic"), listOf("Hindi", "English"), 25, accent = 0xFF2E7D6B),
        Persona("diya", "Diya", "Numbers and life patterns",
            listOf("Numerology", "Career"), listOf("English", "Hindi"), 15, accent = 0xFFC77800),
        Persona("kabir", "Kabir", "Remedies and wellbeing",
            listOf("Health", "Vedic"), listOf("Hindi", "Bhojpuri"), 15, accent = 0xFF3A6EA5),
        Persona("ananya", "Ananya", "Tarot for love and choices",
            listOf("Tarot", "Love"), listOf("English", "Hindi"), 21, accent = 0xFF7A4E2D),
    )

    fun filter(category: String): List<Persona> =
        if (category == "All") ALL else ALL.filter { category in it.specialties }
}
