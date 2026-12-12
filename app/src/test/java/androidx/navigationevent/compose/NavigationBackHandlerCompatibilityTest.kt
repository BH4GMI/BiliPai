package androidx.navigationevent.compose

import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * `LocalNavigationBackHandler` 依赖的具体重载守护。
 *
 * androidx.navigationevent:navigationevent-compose 1.2.0 已移除旧的 6 参数
 * `NavigationBackHandler(NavigationEventState, Function0, Function0, Composer, int, int)`，
 * 工程内所有调用都走带 `isBackEnabled` 的 7 参数版本，旧 ABI 已无被测对象，故断言一并删除。
 * 剩下这条是唯一的 ABI 守护：升级依赖时若签名再变，`LocalNavigationBackHandler` 的调用点
 * 会先在这里失败，而不是在运行期抛 `NoSuchMethodError`。
 */
class NavigationBackHandlerCompatibilityTest {

    @Test
    fun retainsMiuixShortCallbackBackHandlerAbi() {
        val miuixParameterTypes = listOf(
            "androidx.navigationevent.compose.NavigationEventState",
            "boolean",
            "kotlin.jvm.functions.Function0",
            "kotlin.jvm.functions.Function0",
            "androidx.compose.runtime.Composer",
            "int",
            "int",
        )

        val hasMiuixBridge = Class.forName(
            "androidx.navigationevent.compose.NavigationEventHandlerKt"
        ).declaredMethods.any { method ->
            method.name == "NavigationBackHandler" &&
                method.parameterTypes.map { it.name } == miuixParameterTypes
        }

        assertTrue(hasMiuixBridge)
    }
}
