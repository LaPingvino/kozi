package com.kozi.app.location

import com.google.openlocationcode.OpenLocationCode

object LocationHelper {
    
    /**
     * Translates latitude and longitude coordinates into a standard Open Location Code (Plus Code).
     */
    fun getPlusCode(latitude: Double, longitude: Double): String {
        return try {
            OpenLocationCode(latitude, longitude).code
        } catch (e: Exception) {
            "UNKNOWN"
        }
    }

    /**
     * Extracts a coarse prefix of the Plus Code.
     * An 8-character prefix represents roughly a 250m x 250m square grid (good for coffee/immediate proximity).
     * A 6-character prefix represents roughly a 5km x 5km square grid (good for general neighborhood check).
     */
    fun getPrefix(plusCode: String, length: Int = 8): String {
        val sanitized = plusCode.replace("+", "")
        return if (sanitized.length >= length) {
            sanitized.substring(0, length)
        } else {
            sanitized
        }
    }
}
