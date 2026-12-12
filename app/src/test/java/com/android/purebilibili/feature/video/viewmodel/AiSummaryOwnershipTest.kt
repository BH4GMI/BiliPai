package com.android.purebilibili.feature.video.viewmodel

import com.android.purebilibili.core.store.AccountSessionIdentity
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class AiSummaryOwnershipTest {
    private val accounts = MutableStateFlow(AccountSessionIdentity(1L, 1L))

    @Test fun accountSwitchCancelsHiddenWorkAndQueuedRetry() = runTest {
        var retries = 0
        var resets = 0
        val queued = launchAiSummary(accounts, { resets++ }) {
            delay(3_000)
            retries++
        }
        val hidden = launchAiSummary(accounts, { resets++ }) { awaitCancellation() }
        runCurrent()
        accounts.value = AccountSessionIdentity(2L, 2L)
        runCurrent()
        assertTrue(queued.isCompleted && hidden.isCompleted)
        assertEquals(2, resets)
        assertEquals(0, retries)
    }

    @Test fun returningResponseCannotPublishForNewGeneration() = runTest {
        val response = CompletableDeferred<String>()
        val results = mutableListOf<String>()
        val request = launchAiSummary(accounts, { results.add("reset") }) { account ->
            val text = response.await()
            if (accounts.value == account) results.add(text)
        }
        runCurrent()
        response.complete("old")
        accounts.value = AccountSessionIdentity(1L, 2L)
        request.join()
        launchAiSummary(accounts, { results.add("unexpected") }) { results.add("fresh") }.join()
        assertEquals(listOf("reset", "fresh"), results)
    }

    @Test fun replacementAndScreenExitDoNotResetNewPrompt() = runTest {
        var resets = 0
        repeat(2) {
            val request = launchAiSummary(accounts, { resets++ }) { awaitCancellation() }
            runCurrent()
            request.cancelAndJoin()
        }
        accounts.value = AccountSessionIdentity(2L, 2L)
        runCurrent()
        assertEquals(0, resets)
    }
}
