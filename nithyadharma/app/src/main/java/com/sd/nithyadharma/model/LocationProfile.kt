package com.sd.nithyadharma.model

import java.time.ZoneId

data class LocationProfile(
    val countryCode: String,
    val city: String,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double,
    val zoneId: ZoneId
) {
    val key: String
        get() = "$countryCode-$city"

    fun getGeoPosition(): DoubleArray =
        doubleArrayOf(longitude, latitude, altitude)

}

val LOCATION_PROFILES = listOf(

    // India – Tamil Nadu
    LocationProfile("IN", "Chennai", 13.0827, 80.2707, 7.0, ZoneId.of("Asia/Kolkata")),
//    LocationProfile("IN", "Salem", 11.6643, 78.1460, 278.0, ZoneId.of("Asia/Kolkata")),
//    LocationProfile("IN", "Coimbatore", 11.0168, 76.9558, 411.0, ZoneId.of("Asia/Kolkata")),
//    LocationProfile("IN", "Madurai", 9.9252, 78.1198, 101.0, ZoneId.of("Asia/Kolkata")),
//    LocationProfile("IN", "Tiruchirappalli", 10.7905, 78.7047, 85.0, ZoneId.of("Asia/Kolkata")),
//    LocationProfile("IN", "Thanjavur", 10.7870, 79.1378, 57.0, ZoneId.of("Asia/Kolkata")),
//    LocationProfile("IN", "Kanchipuram", 12.8185, 79.6947, 83.0, ZoneId.of("Asia/Kolkata")),
//    LocationProfile("IN", "Tirunelveli", 8.7139, 77.7567, 47.0, ZoneId.of("Asia/Kolkata")),
//    LocationProfile("IN", "Rameswaram", 9.2881, 79.3129, 10.0, ZoneId.of("Asia/Kolkata")),
//    LocationProfile("IN", "Kanyakumari", 8.0883, 77.5385, 30.0, ZoneId.of("Asia/Kolkata")),
//    LocationProfile("IN", "Chidambaram", 11.3993, 79.6936, 5.0, ZoneId.of("Asia/Kolkata")),
//    LocationProfile("IN", "Kumbakonam", 10.9602, 79.3845, 24.0, ZoneId.of("Asia/Kolkata")),

    // India – Major cities
    LocationProfile("IN", "Bengaluru", 12.9716, 77.5946, 920.0, ZoneId.of("Asia/Kolkata")),
    LocationProfile("IN", "Mumbai", 19.0760, 72.8777, 14.0, ZoneId.of("Asia/Kolkata")),
    LocationProfile("IN", "Delhi", 28.6139, 77.2090, 216.0, ZoneId.of("Asia/Kolkata")),
    LocationProfile("IN", "Kolkata", 22.5726, 88.3639, 9.0, ZoneId.of("Asia/Kolkata")),
//    LocationProfile("IN", "Hyderabad", 17.3850, 78.4867, 542.0, ZoneId.of("Asia/Kolkata")),
//    LocationProfile("IN", "Pune", 18.5204, 73.8567, 560.0, ZoneId.of("Asia/Kolkata")),
//    LocationProfile("IN", "Ahmedabad", 23.0225, 72.5714, 53.0, ZoneId.of("Asia/Kolkata")),
//    LocationProfile("IN", "Varanasi", 25.3176, 82.9739, 80.0, ZoneId.of("Asia/Kolkata")),
//    LocationProfile("IN", "Ayodhya", 26.7922, 82.1998, 93.0, ZoneId.of("Asia/Kolkata")),
//    LocationProfile("IN", "Haridwar", 29.9457, 78.1642, 314.0, ZoneId.of("Asia/Kolkata")),
//    LocationProfile("IN", "Ujjain", 23.1765, 75.7885, 494.0, ZoneId.of("Asia/Kolkata")),
//    LocationProfile("IN", "Tirupati", 13.6288, 79.4192, 161.0, ZoneId.of("Asia/Kolkata")),

    // International
    LocationProfile("US", "New York", 40.7128, -74.0060, 10.0, ZoneId.of("America/New_York")),
    LocationProfile("US", "Denver", 39.7392, -104.9903, 1609.0, ZoneId.of("America/Denver")),
    LocationProfile("US", "Los Angeles", 34.0522, -118.2437, 71.0, ZoneId.of("America/Los_Angeles")),
    LocationProfile("US", "Chicago", 41.8781, -87.6298, 181.0, ZoneId.of("America/Chicago")),
    LocationProfile("GB", "London", 51.5072, -0.1276, 11.0, ZoneId.of("Europe/London")),
    LocationProfile("SG", "Singapore", 1.3521, 103.8198, 15.0, ZoneId.of("Asia/Singapore")),
    LocationProfile("AE", "Dubai", 25.2048, 55.2708, 5.0, ZoneId.of("Asia/Dubai")),
    LocationProfile("AU", "Sydney", -33.8688, 151.2093, 58.0, ZoneId.of("Australia/Sydney")),
//    LocationProfile("MY", "Kuala Lumpur", 3.1390, 101.6869, 56.0, ZoneId.of("Asia/Kuala_Lumpur")),
    LocationProfile("CA", "Toronto", 43.6532, -79.3832, 76.0, ZoneId.of("America/Toronto")),
    LocationProfile("JP", "Tokyo", 35.6762, 139.6503, 40.0, ZoneId.of("Asia/Tokyo"))
).associateBy { it.key }