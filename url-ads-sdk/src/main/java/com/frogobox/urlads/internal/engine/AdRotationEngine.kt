package com.frogobox.urlads.internal.engine

import com.frogobox.urlads.model.RotationStrategy
import com.frogobox.urlads.model.UrlAdItem
import kotlin.random.Random

/**
 * Thread-safe, pure-Kotlin candidate rotation engine supporting
 * [RotationStrategy.SEQUENTIAL], [RotationStrategy.RANDOM], and [RotationStrategy.WEIGHTED].
 */
internal class AdRotationEngine(
    private val random: Random = Random.Default
) {
    private val lock = Any()
    private var sequentialCursor: Int = 0
    private var lastSelectedId: String? = null

    fun selectNext(
        items: List<UrlAdItem>,
        strategy: RotationStrategy,
        excludeIds: Set<String> = emptySet()
    ): UrlAdItem? = synchronized(lock) {
        if (items.isEmpty()) return null

        val selected = when (strategy) {
            RotationStrategy.SEQUENTIAL -> selectSequential(items, excludeIds)
            RotationStrategy.RANDOM -> selectRandom(items, excludeIds)
            RotationStrategy.WEIGHTED -> selectWeighted(items, excludeIds)
        }

        if (selected != null) {
            lastSelectedId = selected.id
        }
        selected
    }

    fun reset() = synchronized(lock) {
        sequentialCursor = 0
        lastSelectedId = null
    }

    private fun selectSequential(items: List<UrlAdItem>, excludeIds: Set<String>): UrlAdItem? {
        val size = items.size
        val start = ((sequentialCursor % size) + size) % size
        for (offset in 0 until size) {
            val index = (start + offset) % size
            val candidate = items[index]
            if (candidate.id !in excludeIds) {
                sequentialCursor = (index + 1) % size
                return candidate
            }
        }
        return null
    }

    private fun selectRandom(items: List<UrlAdItem>, excludeIds: Set<String>): UrlAdItem? {
        val eligible = items.filterNot { it.id in excludeIds }
        if (eligible.isEmpty()) return null
        if (eligible.size == 1) return eligible[0]

        val nonRepeating = eligible.filterNot { it.id == lastSelectedId }
        val pool = if (nonRepeating.isNotEmpty()) nonRepeating else eligible
        return pool[random.nextInt(pool.size)]
    }

    private fun selectWeighted(items: List<UrlAdItem>, excludeIds: Set<String>): UrlAdItem? {
        val eligible = items.filterNot { it.id in excludeIds }
        if (eligible.isEmpty()) return null
        if (eligible.size == 1) return eligible[0]

        var totalWeight = 0L
        for (item in eligible) {
            totalWeight += item.weight.coerceAtLeast(1).toLong()
        }
        if (totalWeight <= 0L) {
            return eligible[0]
        }

        val target = random.nextLong(totalWeight)
        var cumulative = 0L
        for (item in eligible) {
            cumulative += item.weight.coerceAtLeast(1).toLong()
            if (cumulative > target) {
                return item
            }
        }
        return eligible.last()
    }
}
