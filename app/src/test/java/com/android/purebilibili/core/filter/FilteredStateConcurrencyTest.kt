package com.android.purebilibili.core.filter

import com.android.purebilibili.core.store.ContentFilterSnapshot
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.jupiter.api.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class FilteredStateConcurrencyTest {
    @Test
    fun synchronousReaderAndTwoCollectorsShareOneProjection() = runTest {
        val raw = MutableStateFlow("A")
        val rules = MutableStateFlow(ContentFilterSnapshot.PASSTHROUGH)
        val calls = AtomicInteger()
        val entered = CountDownLatch(1)
        val release = CountDownLatch(1)
        val filtered = raw.contentFilteredState(backgroundScope, rules, Dispatchers.Default) { value, _ ->
            calls.incrementAndGet()
            entered.countDown()
            check(release.await(10, TimeUnit.SECONDS))
            "filtered-$value"
        }
        val first = async(Dispatchers.Default) { filtered.first() }
        try {
            withContext(Dispatchers.IO) { assertTrue(entered.await(10, TimeUnit.SECONDS)) }
            val reader = async(Dispatchers.IO) { filtered.value }
            val second = async(Dispatchers.Default) { filtered.first() }
            release.countDown()
            assertEquals("filtered-A", reader.await())
            assertEquals("filtered-A", second.await())
            assertEquals("filtered-A", first.await())
            assertEquals(1, calls.get())
            raw.value = "B"
            assertEquals("filtered-B", filtered.value)
            assertEquals("filtered-B", filtered.first())
            assertEquals(2, calls.get())
        } finally {
            release.countDown()
        }
    }
}
