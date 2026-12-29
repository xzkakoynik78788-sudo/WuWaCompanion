package com.wuwa.companion.domain

import com.wuwa.companion.data.PointEntity
import com.wuwa.companion.data.RegionEntity
import kotlin.math.hypot

data class RoutePlanResult(
    val points: List<PointEntity>,
    val totalAstrites: Int,
    val targetAstrites: Int,
    val isTargetReached: Boolean
)

object RoutePlanner {
    fun buildRoute(
        targetAstrites: Int,
        starterMode: Boolean,
        regions: List<RegionEntity>,
        points: List<PointEntity>
    ): RoutePlanResult {
        val starterRegionIds = regions
            .filter { it.isStarterFriendly }
            .map { it.id }
            .toSet()

        val candidates = points
            .filter { !it.isCollected }
            .filter { point ->
                if (!starterMode) true
                else !point.requiresStory && point.regionId in starterRegionIds
            }
            .sortedWith(
                compareByDescending<PointEntity> { it.astriteReward }
                    .thenBy { it.regionId }
                    .thenBy { it.id }
            )

        val selected = mutableListOf<PointEntity>()
        var accumulated = 0
        var lastX = 0.5f
        var lastY = 0.5f

        val remaining = candidates.toMutableList()
        while (remaining.isNotEmpty() && accumulated < targetAstrites) {
            val next = remaining.minWithOrNull(
                compareBy<PointEntity> { hypot(it.x - lastX, it.y - lastY) }
                    .thenByDescending { it.astriteReward }
            ) ?: break

            selected.add(next)
            accumulated += next.astriteReward
            lastX = next.x
            lastY = next.y
            remaining.remove(next)
        }

        return RoutePlanResult(
            points = selected,
            totalAstrites = accumulated,
            targetAstrites = targetAstrites,
            isTargetReached = accumulated >= targetAstrites
        )
    }
}
