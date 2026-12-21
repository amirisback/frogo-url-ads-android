package com.frogobox.urlads.internal.engine

import com.frogobox.urlads.model.RotationStrategy
import com.frogobox.urlads.model.UrlAdItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class AdRotationEngineTest {

    private val itemA = UrlAdItem(id = "A", url = "https://example.com/a", weight = 1)
    private val itemB = UrlAdItem(id = "B", url = "https://example.com/b", weight = 1)
    private val itemC = UrlAdItem(id = "C", url = "https://example.com/c", weight = 8)

    @Test
    fun sequentialWrapsAroundInExactOrder() {
        val engine = AdRotationEngine()
        val pool = listOf(itemA, itemB, itemC)

        val picks = List(5) { engine.selectNext(pool, RotationStrategy.SEQUENTIAL)?.id }
        assertEquals(listOf("A", "B", "C", "A", "B"), picks)
    }

    @Test
    fun sequentialHandlesResetAndSmallerPoolWithoutIndexOutOfBounds() {
        val engine = AdRotationEngine()
        val largePool = listOf(itemA, itemB, itemC)
        assertEquals("A", engine.selectNext(largePool, RotationStrategy.SEQUENTIAL)?.id)
        assertEquals("B", engine.selectNext(largePool, RotationStrategy.SEQUENTIAL)?.id)

        // Shrinking pool without crash
        val smallerPool = listOf(itemA)
        assertEquals("A", engine.selectNext(smallerPool, RotationStrategy.SEQUENTIAL)?.id)

        engine.reset()
        assertEquals("A", engine.selectNext(largePool, RotationStrategy.SEQUENTIAL)?.id)
    }

    @Test
    fun randomAvoidsConsecutiveDuplicatesWhenPoolHasMultipleItems() {
        val engine = AdRotationEngine(Random(42))
        val pool = listOf(itemA, itemB)

        var previousId: String? = null
        repeat(100) {
            val picked = engine.selectNext(pool, RotationStrategy.RANDOM)
            assertNotNull(picked)
            if (previousId != null) {
                assertNotEquals("RANDOM repeated consecutive item $previousId", previousId, picked?.id)
            }
            previousId = picked?.id
        }
    }

    @Test
    fun randomReturnsSingleItemWithoutInfiniteLoop() {
        val engine = AdRotationEngine(Random(7))
        val singlePool = listOf(itemA)

        repeat(5) {
            assertEquals("A", engine.selectNext(singlePool, RotationStrategy.RANDOM)?.id)
        }
    }

    @Test
    fun weightedDistributionMatchesWeightsStatistically() {
        val engine = AdRotationEngine(Random(42))
        val pool = listOf(itemA, itemB, itemC) // weights 1, 1, 8 => C should be ~80%

        var countC = 0
        val iterations = 10_000
        repeat(iterations) {
            if (engine.selectNext(pool, RotationStrategy.WEIGHTED)?.id == "C") {
                countC++
            }
        }

        val ratioC = countC.toDouble() / iterations.toDouble()
        assertTrue("Expected C ratio near 0.80, got $ratioC", ratioC in 0.78..0.82)
    }

    @Test
    fun weightedDoesNotOverflowIntMaxValueWeights() {
        val engine = AdRotationEngine(Random(123))
        val heavyA = UrlAdItem(id = "HA", url = "https://example.com/ha", weight = Int.MAX_VALUE)
        val heavyB = UrlAdItem(id = "HB", url = "https://example.com/hb", weight = Int.MAX_VALUE)

        val picked = engine.selectNext(listOf(heavyA, heavyB), RotationStrategy.WEIGHTED)
        assertNotNull(picked)
        assertTrue(picked?.id == "HA" || picked?.id == "HB")
    }

    @Test
    fun excludeIdsSkipsFailedCandidatesAndReturnsNullWhenExhausted() {
        val engine = AdRotationEngine(Random(99))
        val pool = listOf(itemA, itemB, itemC)

        val first = engine.selectNext(pool, RotationStrategy.SEQUENTIAL, excludeIds = setOf("A"))
        assertEquals("B", first?.id)

        val onlyC = engine.selectNext(pool, RotationStrategy.WEIGHTED, excludeIds = setOf("A", "B"))
        assertEquals("C", onlyC?.id)

        val exhausted = engine.selectNext(pool, RotationStrategy.RANDOM, excludeIds = setOf("A", "B", "C"))
        assertNull(exhausted)
    }

    @Test
    fun emptyPoolReturnsNull() {
        val engine = AdRotationEngine()
        assertNull(engine.selectNext(emptyList(), RotationStrategy.SEQUENTIAL))
        assertNull(engine.selectNext(emptyList(), RotationStrategy.RANDOM))
        assertNull(engine.selectNext(emptyList(), RotationStrategy.WEIGHTED))
    }
}
