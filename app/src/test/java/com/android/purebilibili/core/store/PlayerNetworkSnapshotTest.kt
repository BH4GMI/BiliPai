package com.android.purebilibili.core.store

import android.content.Context
import android.content.SharedPreferences
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Handler
import io.mockk.Runs
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import io.mockk.verify
import org.junit.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 纯 JVM 快照测试：DataSaverState 只依赖 SharedPreferences、ConnectivityManager 与 Handler，
 * 全部用 mockk 注入，避免为单测下载 Robolectric android-all 构件。
 */
class PlayerNetworkSnapshotTest {
    @Test
    fun `network handoff and disconnect update player snapshot without repeating system queries`() {
        val wifi = mockk<Network>()
        val mobile = mockk<Network>()
        // NetworkCapabilities.Builder 是 @TestApi，公开 android.jar 不导出；stub 传输类型即可。
        val wifiCapabilities = mockk<NetworkCapabilities>()
        val mobileCapabilities = mockk<NetworkCapabilities>()
        every { wifiCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) } returns true
        every { wifiCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) } returns false
        every { mobileCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) } returns false
        every { mobileCapabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) } returns true
        val preferences = mockk<SharedPreferences>()
        every { preferences.getInt("mode", any()) } returns SettingsManager.DataSaverMode.MOBILE_ONLY.value
        every { preferences.registerOnSharedPreferenceChangeListener(any()) } just Runs
        val callback = slot<ConnectivityManager.NetworkCallback>()
        val connectivity = mockk<ConnectivityManager>()
        every { connectivity.activeNetwork } returns wifi
        every { connectivity.getNetworkCapabilities(wifi) } returns wifiCapabilities
        every { connectivity.registerDefaultNetworkCallback(capture(callback), any<Handler>()) } just Runs
        val context = mockk<Context>()
        every { context.applicationContext } returns context
        every { context.getSharedPreferences("data_saver", Context.MODE_PRIVATE) } returns preferences
        every { context.getSystemService(ConnectivityManager::class.java) } returns connectivity

        val state = DataSaverState.get(context)
        assertTrue(state.isOnWifi)
        assertFalse(state.active.value)

        callback.captured.onAvailable(mobile)
        callback.captured.onCapabilitiesChanged(mobile, mobileCapabilities)
        assertFalse(state.isOnWifi)
        assertTrue(state.active.value)
        // 旧默认网络迟到的断开通知不能清掉当前移动网络。
        callback.captured.onLost(wifi)
        assertTrue(state.active.value)

        callback.captured.onAvailable(wifi)
        callback.captured.onCapabilitiesChanged(wifi, wifiCapabilities)
        assertTrue(state.isOnWifi)
        assertFalse(state.active.value)
        callback.captured.onLost(wifi)
        assertFalse(state.isOnWifi)
        assertFalse(state.active.value)
        verify(exactly = 1) { connectivity.activeNetwork }
        verify(exactly = 1) { connectivity.getNetworkCapabilities(any()) }
    }
}
