package com.janetseran.idlecultsimulator.game

import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Computes Money ($) and Faith (✧) yields from follower ticks.
 * Uses exact simulation for low follower counts (< 100) and Gaussian normal approximation
 * to Binomial(N, 0.5) for large follower counts (>= 100).
 */
object BinomialYieldCalculator {

    /**
     * Given [followers] and [yieldPerFollower], calculates (addedMoney, addedFaith).
     */
    fun calculateYield(
        followers: Long,
        yieldPerFollower: Double,
        globalMultiplier: Double = 1.0
    ): Pair<Double, Double> {
        if (followers <= 0L || yieldPerFollower <= 0.0) return Pair(0.0, 0.0)

        val moneyFollowersCount: Long = if (followers < 100L) {
            // Exact random flips for small counts
            var count = 0L
            val nInt = followers.toInt()
            repeat(nInt) {
                if (Random.nextBoolean()) count++
            }
            count
        } else {
            // Binomial normal approximation: mean = 0.5 * N, stdDev = sqrt(0.25 * N)
            val nDouble = followers.toDouble()
            val mean = 0.5 * nDouble
            val stdDev = sqrt(0.25 * nDouble)

            // Sample standard Gaussian using Box-Muller transformation
            val gaussian = nextGaussian()
            val sampledMoneyCount = mean + (gaussian * stdDev)

            sampledMoneyCount.coerceIn(0.0, nDouble).toLong()
        }

        val faithFollowersCount = followers - moneyFollowersCount
        val effectiveYield = yieldPerFollower * globalMultiplier

        val moneyYield = moneyFollowersCount * effectiveYield
        val faithYield = faithFollowersCount * effectiveYield

        return Pair(moneyYield, faithYield)
    }

    /**
     * Generates standard normal random variable ~ N(0, 1) via Box-Muller transform.
     */
    private fun nextGaussian(): Double {
        var u1 = Random.nextDouble()
        while (u1 <= 0.0) {
            u1 = Random.nextDouble()
        }
        val u2 = Random.nextDouble()
        return sqrt(-2.0 * Math.log(u1)) * Math.cos(2.0 * Math.PI * u2)
    }
}
