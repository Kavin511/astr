package com.astroveda.app.data

import java.text.Normalizer
import java.util.Locale

/** Main cities of the countries where Indian families live abroad, with IANA zones so historical offsets and DST are right. */
object WorldCities {
    private val ALL: List<City> = listOf(
        City("Dubai", 25.2048, 55.2708, "Asia/Dubai", "United Arab Emirates"),
        City("Abu Dhabi", 24.4539, 54.3773, "Asia/Dubai", "United Arab Emirates"),
        City("Sharjah", 25.3463, 55.4209, "Asia/Dubai", "United Arab Emirates"),
        City("Ajman", 25.4052, 55.5136, "Asia/Dubai", "United Arab Emirates"),
        City("Riyadh", 24.7136, 46.6753, "Asia/Riyadh", "Saudi Arabia"),
        City("Jeddah", 21.4858, 39.1925, "Asia/Riyadh", "Saudi Arabia"),
        City("Mecca", 21.3891, 39.8579, "Asia/Riyadh", "Saudi Arabia"),
        City("Medina", 24.5247, 39.5692, "Asia/Riyadh", "Saudi Arabia"),
        City("Dammam", 26.4207, 50.0888, "Asia/Riyadh", "Saudi Arabia"),
        City("Doha", 25.2854, 51.5310, "Asia/Qatar", "Qatar"),
        City("Muscat", 23.5880, 58.3829, "Asia/Muscat", "Oman"),
        City("Salalah", 17.0151, 54.0924, "Asia/Muscat", "Oman"),
        City("Kuwait City", 29.3759, 47.9774, "Asia/Kuwait", "Kuwait"),
        City("Manama", 26.2285, 50.5860, "Asia/Bahrain", "Bahrain"),
        City("Singapore", 1.3521, 103.8198, "Asia/Singapore", "Singapore"),
        City("Kuala Lumpur", 3.1390, 101.6869, "Asia/Kuala_Lumpur", "Malaysia"),
        City("George Town", 5.4141, 100.3288, "Asia/Kuala_Lumpur", "Malaysia"),
        City("Johor Bahru", 1.4927, 103.7414, "Asia/Kuala_Lumpur", "Malaysia"),
        City("Ipoh", 4.5975, 101.0901, "Asia/Kuala_Lumpur", "Malaysia"),
        City("New York", 40.7128, -74.0060, "America/New_York", "United States"),
        City("Edison", 40.5187, -74.4121, "America/New_York", "United States"),
        City("Boston", 42.3601, -71.0589, "America/New_York", "United States"),
        City("Washington", 38.9072, -77.0369, "America/New_York", "United States"),
        City("Atlanta", 33.7490, -84.3880, "America/New_York", "United States"),
        City("Houston", 29.7604, -95.3698, "America/Chicago", "United States"),
        City("Dallas", 32.7767, -96.7970, "America/Chicago", "United States"),
        City("Austin", 30.2672, -97.7431, "America/Chicago", "United States"),
        City("Chicago", 41.8781, -87.6298, "America/Chicago", "United States"),
        City("Denver", 39.7392, -104.9903, "America/Denver", "United States"),
        City("Phoenix", 33.4484, -112.0740, "America/Phoenix", "United States"),
        City("Los Angeles", 34.0522, -118.2437, "America/Los_Angeles", "United States"),
        City("San Francisco", 37.7749, -122.4194, "America/Los_Angeles", "United States"),
        City("San Jose", 37.3382, -121.8863, "America/Los_Angeles", "United States"),
        City("Seattle", 47.6062, -122.3321, "America/Los_Angeles", "United States"),
        City("London", 51.5074, -0.1278, "Europe/London", "United Kingdom"),
        City("Birmingham", 52.4862, -1.8904, "Europe/London", "United Kingdom"),
        City("Manchester", 53.4808, -2.2426, "Europe/London", "United Kingdom"),
        City("Leicester", 52.6369, -1.1398, "Europe/London", "United Kingdom"),
        City("Leeds", 53.8008, -1.5491, "Europe/London", "United Kingdom"),
        City("Glasgow", 55.8642, -4.2518, "Europe/London", "United Kingdom"),
        City("Edinburgh", 55.9533, -3.1883, "Europe/London", "United Kingdom"),
        City("Toronto", 43.6532, -79.3832, "America/Toronto", "Canada"),
        City("Brampton", 43.7315, -79.7624, "America/Toronto", "Canada"),
        City("Montreal", 45.5017, -73.5673, "America/Toronto", "Canada"),
        City("Ottawa", 45.4215, -75.6972, "America/Toronto", "Canada"),
        City("Calgary", 51.0447, -114.0719, "America/Edmonton", "Canada"),
        City("Edmonton", 53.5461, -113.4938, "America/Edmonton", "Canada"),
        City("Vancouver", 49.2827, -123.1207, "America/Vancouver", "Canada"),
        City("Sydney", -33.8688, 151.2093, "Australia/Sydney", "Australia"),
        City("Melbourne", -37.8136, 144.9631, "Australia/Melbourne", "Australia"),
        City("Brisbane", -27.4698, 153.0251, "Australia/Brisbane", "Australia"),
        City("Perth", -31.9505, 115.8605, "Australia/Perth", "Australia"),
        City("Adelaide", -34.9285, 138.6007, "Australia/Adelaide", "Australia"),
        City("Colombo", 6.9271, 79.8612, "Asia/Colombo", "Sri Lanka"),
        City("Kandy", 7.2906, 80.6337, "Asia/Colombo", "Sri Lanka"),
        City("Jaffna", 9.6615, 80.0255, "Asia/Colombo", "Sri Lanka"),
        City("Kathmandu", 27.7172, 85.3240, "Asia/Kathmandu", "Nepal"),
        City("Pokhara", 28.2096, 83.9856, "Asia/Kathmandu", "Nepal"),
    )

    private val KEYED: List<Pair<List<String>, City>> = ALL.map { c -> words("${c.name} ${c.state}") to c }

    /** Cities where every token is a prefix of a word of the city or country name. */
    fun search(tokens: List<String>): List<City> {
        if (tokens.isEmpty()) return emptyList()
        return KEYED.filter { (ws, _) -> tokens.all { t -> ws.any { it.startsWith(t) } } }.map { it.second }
    }

    private fun words(s: String): List<String> =
        Normalizer.normalize(s.lowercase(Locale.ROOT), Normalizer.Form.NFKD)
            .replace("\\p{M}+".toRegex(), "")
            .split(Regex("[^a-z0-9]+"))
            .filter { it.isNotEmpty() }
}
