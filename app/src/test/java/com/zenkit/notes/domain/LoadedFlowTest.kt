package com.zenkit.notes.domain

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class LoadedFlowTest {
    @Test
    fun `healthy emissions are tagged as not failed`() = runBlocking {
        val result = flowOf(listOf("a"), listOf("a", "b")).asLoaded(emptyList()).toList()

        assertEquals(2, result.size)
        assertFalse(result[0].failed)
        assertEquals(listOf("a"), result[0].value)
        assertFalse(result[1].failed)
        assertEquals(listOf("a", "b"), result[1].value)
    }

    @Test
    fun `empty source completes without a failure emission`() = runBlocking {
        val result = emptyFlow<List<String>>().asLoaded(emptyList()).toList()

        assertTrue(result.isEmpty())
    }

    @Test
    fun `failure emits the fallback once after earlier values`() = runBlocking {
        val source = flow {
            emit(listOf("a"))
            throw IllegalStateException("database closed")
        }

        val result = source.asLoaded(emptyList()).toList()

        assertEquals(
            listOf(Loaded(listOf("a"), failed = false), Loaded(emptyList(), failed = true)),
            result,
        )
    }

    @Test
    fun `immediate failure emits only the fallback`() = runBlocking {
        val source = flow<Int> { throw RuntimeException("io error") }

        val result = source.asLoaded(-1).toList()

        assertEquals(listOf(Loaded(-1, failed = true)), result)
    }

    @Test
    fun `cancellation is rethrown instead of becoming a fallback`() = runBlocking {
        val source = flow<List<String>> { throw CancellationException("cancelled") }
        var caught: Throwable? = null

        try {
            source.asLoaded(emptyList()).toList()
        } catch (error: CancellationException) {
            caught = error
        }

        assertTrue(caught is CancellationException)
        assertEquals("cancelled", caught?.message)
    }
}
