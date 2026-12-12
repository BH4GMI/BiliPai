package com.android.purebilibili.feature.video.viewmodel

import com.android.purebilibili.core.store.AccountSessionIdentity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Account changes interrupt suspended requests, including visibility waits and retry delays. */
internal fun CoroutineScope.launchAiSummary(
    accounts: StateFlow<AccountSessionIdentity>,
    onAccountChanged: () -> Unit,
    work: suspend CoroutineScope.(AccountSessionIdentity) -> Unit,
): Job {
    val owner = accounts.value
    return launch {
        val request = launch {
            if (accounts.value == owner) work(owner)
        }
        val observer = launch {
            accounts.first { it != owner }
            request.cancel()
        }
        try {
            request.join()
            ensureActive()
            if (accounts.value != owner) onAccountChanged()
        } finally {
            observer.cancel()
        }
    }
}
