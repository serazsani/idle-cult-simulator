package com.example.idlecultsimulator.game

/**
 * Stages of settlement progression in the game, mapped to their backdrop asset key.
 */
enum class SettlementStage(val backdropAssetKey: String, val displayName: String) {
    VILLAGE("village", "Village"),
    TOWN("town", "Town"),
    CITY("city", "City"),
    METROPOLIS("metropolis", "Metro"),
    COUNTRY("country", "Country"),
    CONTINENT("continent", "Continent"),
    PLANET("planet", "Planet");

    companion object {
        /**
         * Determines the stage corresponding to the current settlement level.
         * Levels 3 Villages, 4 Towns, 5 Cities, 6 Metropolises, 7 Countries, then Continents
         */
        fun fromLevel(level: Int): SettlementStage {
            return when {
                level <= 5 -> VILLAGE
                level <= 10 -> TOWN
                level <= 15 -> CITY
                level <= 20 -> METROPOLIS
                level <= 25 -> COUNTRY
                level <= 30 -> CONTINENT
                else -> PLANET
            }
        }
    }
}
