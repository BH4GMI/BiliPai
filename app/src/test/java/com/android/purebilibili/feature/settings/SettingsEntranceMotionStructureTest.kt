package com.android.purebilibili.feature.settings

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test

class SettingsEntranceMotionStructureTest {

    @Test
    fun bottomPagerHostBypassesSettingsRootEntrance() {
        val navigationSource = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/navigation/AppNavigation.kt",
        )
        val destinationsSource = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/navigation/AppNavigationSettingsDestinations.kt",
        )

        SourceTextAssertions.assertContains(navigationSource, "isBottomPagerHosted = true")
        SourceTextAssertions.assertContains(destinationsSource, "rootEntranceEnabled = !isBottomPagerHosted")
    }

    @Test
    fun settingsRootWaitsForNavigationAndBypassesGroupWhenDisabled() {
        val settingsSource = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/settings/screen/SettingsScreen.kt",
        )

        SourceTextAssertions.assertContains(settingsSource, "shouldStartSettingsEntrance(")
        SourceTextAssertions.assertContains(settingsSource, "entranceEnabled = rootEntranceEnabled")
        SourceTextAssertions.assertContains(
            settingsSource,
            "navigationTransitionRunning = navigationTransitionRunning",
        )
        val entranceBranch = SourceTextAssertions.slice(
            settingsSource,
            "if (rootEntranceEnabled) {",
            "val miuixAbout =",
        )
        SourceTextAssertions.assertContains(entranceBranch, "EntranceGroup(startWhen = rootEntranceStartWhen)")
        SourceTextAssertions.assertContains(entranceBranch, "SettingsRootContent(")
    }

    @Test
    fun settingsSearchUsesSameNavigationGate() {
        val searchSource = SourceTextAssertions.read(
            "app/src/main/java/com/android/purebilibili/feature/settings/screen/SettingsSearchScreen.kt",
        )

        SourceTextAssertions.assertContains(searchSource, "shouldStartSettingsEntrance(")
        SourceTextAssertions.assertContains(searchSource, "navigationTransitionRunning = navigationTransitionRunning")
        SourceTextAssertions.assertContains(searchSource, "EntranceGroup(startWhen = rootEntranceStartWhen)")
    }
}
