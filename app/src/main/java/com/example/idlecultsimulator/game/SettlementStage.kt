package com.example.idlecultsimulator.game

/**
 * Stages of settlement progression in the game, mapped to their backdrop asset key.
 */
enum class SettlementStage(val backdropAssetKey: String, val displayName: String) {
    VILLAGE("village", "Village"),
    TOWN("town", "Town"),
    CITY("city", "City"),
    METROPOLIS("metropolis", "Metropolis"),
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
                level <= 3 -> VILLAGE
                level <= 6 -> TOWN
                level <= 9 -> CITY
                level <= 12 -> METROPOLIS
                level <= 15 -> COUNTRY
                level <= 18 -> CONTINENT
                else -> PLANET
            }
        }
    }
}
