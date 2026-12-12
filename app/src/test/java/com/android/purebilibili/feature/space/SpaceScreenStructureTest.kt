package com.android.purebilibili.feature.space

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SpaceScreenStructureTest {

    private fun source(): String = SourceTextAssertions.read(SCREEN_PATH)

    @Test
    fun contentShortcutsKeepTheirTabSelectionCallbacks() {
        val source = source()
        val call = SourceTextAssertions.slice(source, "SpaceContent(", "DynamicCommentOverlayHost(")
        val declaration = SourceTextAssertions.slice(source, "private fun SpaceContent(", ") {")

        assertTrue(call.contains("onMainTabSelected = viewModel::selectMainTab"))
        assertTrue(call.contains("onContributionTabSelected = viewModel::selectContributionTab"))
        assertTrue(declaration.contains("onMainTabSelected: (SpaceMainTab) -> Unit"))
        assertTrue(declaration.contains("onContributionTabSelected: (String) -> Unit"))
    }

    @Test
    fun `progressive blur keeps full viewport capture while disabled mode pins content tabs`() {
        val source = source()
        val chrome = SourceTextAssertions.slice(source, "topBar = {", ") { scaffoldPadding ->")
        assertFalse(chrome.contains("SpaceContentTabs("))
        assertTrue(source.contains("progressiveTopBlurEnabled = spaceThemeConfig.progressiveTopBlurEnabled"))
        assertTrue(source.contains("headerBlurEnabled = spaceThemeConfig.headerBlurEnabled"))
        assertTrue(source.contains("if (pinContentTabs) {"))
        assertFalse(source.contains("stickyHeader("))
        assertTrue(source.contains("item(key = \"space_tabs\", contentType = \"space_tabs\", span = StaggeredGridItemSpan.FullLine)"))
        assertTrue(source.contains("shouldShowSpacePinnedTabs("))
        assertTrue(source.contains("if (tabsPinned) {"))
        assertTrue(source.contains("pinnedTabsContent()"))
        assertTrue(source.contains("fusionEnabled = !collapseAsUnit"))
        assertFalse(chrome.contains("spaceChromeSource?.modifier"))
        val capture = source.indexOf(".then(spaceChromeSource?.modifier ?: Modifier)")
        // Anchor on the SpaceContent call itself: `loadVisibleSpaceContent()` earlier in the file
        // also contains the "SpaceContent(" substring, so a bare indexOf would pick the wrong site.
        val content = source.indexOf("SpaceContent(\n")
        assertTrue(content >= 0, "SpaceContent call site is missing")
        assertTrue(capture >= 0 && capture < content)
        assertTrue(source.substring(capture, content).contains("globalWallpaperAwareBackground"))
        assertFalse(source.contains("pinnedTabHeight"))
        assertTrue(source.contains("chromeTopInset = scaffoldPadding.calculateTopPadding()"))
    }

    @Test
    fun `space chrome uses liquid tab rows and piliplus actions`() {
        val source = source()

        assertTrue(source.contains("AppNativeTabRow("))
        assertTrue(source.contains("BiliPaiImmersiveTopBar("))
        assertTrue(source.contains("spaceChromeSource?.modifier"))
        assertTrue(source.contains("top = chromeTopInset"))
        assertFalse(source.contains("onPinnedChromeHeightChanged"))
        assertFalse(source.contains("val tabPinned = gridState.firstVisibleItemIndex > 0"))
        assertFalse(source.contains("BottomBarLiquidSegmentedControl("))
        assertTrue(source.contains("AppThemeAdaptiveTabRow("))
        assertTrue(source.contains("scrollable = spec.scrollable"))
        assertTrue(source.contains("private fun SpaceSectionEmptyState("))
        assertTrue(source.contains("isMiuixNonGlassEnabled()"))
        assertTrue(source.contains("AppSpacingTokens.ExtraLarge"))
        assertFalse(source.contains("forceLiquidChrome = true"))
        assertTrue(source.contains("SpaceSecondarySwitchRow("))
        assertTrue(source.contains("resolveSpacePrimaryTab(selectedMainTab)"))
        // The old showTabRail flag was removed together with the standalone rotating tab rail;
        // the secondary switch row is the only chrome owner for hidden primary tabs now.
        assertFalse(source.contains("showTabRail"))
        assertTrue(source.contains("onFollowingClick"))
        assertTrue(source.contains("onFansClick"))
        assertTrue(source.contains("Intent.ACTION_SEND"))
        assertFalse(source.contains("暂不支持私信"))
        assertFalse(source.contains("AppFilterChip("))
    }

    @Test
    fun `contribution videos render as grid cards instead of full width rows`() {
        val source = source()

        assertTrue(source.contains("columns = StaggeredGridCells.Fixed("))
        assertTrue(source.contains("resolveSpaceContentGridColumnCount("))
        assertTrue(source.contains("SpaceContributionVideoLayoutMode.GRID"))
        assertTrue(source.contains("SpaceHomeVideoCard("))
        assertTrue(source.contains("resolveSpaceContributionVideoItemKey("))
        assertFalse(source.contains("SpaceVideoListItemRow("))
    }

    @Test
    fun `space grid video card follows the home cover overlay treatment`() {
        val source = source()
        val cardSource = SourceTextAssertions.slice(
            source,
            "private fun SpaceHomeVideoCard(",
            "private fun SpaceAggregateMediaCard(",
        )

        assertTrue(cardSource.contains("Brush.verticalGradient"))
        assertTrue(cardSource.contains("resolveVideoCardCoverOverlayTextShadow"))
        assertTrue(cardSource.contains("HorizontalVideoStatRow("))
        assertFalse(cardSource.contains("color = Color.Black.copy(alpha = 0.72f)"))
        assertTrue(source.contains("VideoCardCoverDurationText("))
        assertFalse(source.contains("color = Color.Black.copy(alpha = 0.72f)"))
    }

    @Test
    fun `contribution videos switch layout without dual placing lazy grid content`() {
        val source = source()
        val contributionVideoItems = SourceTextAssertions.slice(
            source,
            "itemsIndexed(\n                                state.videos,",
            "if (state.isLoadingMore)",
        )

        assertTrue(source.contains("showContributionVideoMenuActions"))
        assertTrue(source.contains("showContributionLayoutToggle"))
        assertTrue(source.contains("defaultSpaceContributionVideoLayoutMode()"))
        assertTrue(source.contains("toggleSpaceContributionVideoLayoutMode"))
        // Grid span is decided inline per item: single lane for the grid, full line for the row.
        assertTrue(
            source.contains(
                "span = { _, _ -> if (contributionVideoLayoutMode == SpaceContributionVideoLayoutMode.GRID) " +
                    "StaggeredGridItemSpan.SingleLane else StaggeredGridItemSpan.FullLine }"
            )
        )
        assertTrue(source.contains("resolveSpaceContributionVideoItemKey("))
        assertTrue(source.contains("SpaceContributionVideoLayoutMode.SINGLE_COLUMN"))
        assertFalse(source.contains("mutableStateOf(SpaceContributionVideoLayoutMode.SINGLE_COLUMN)"))
        assertTrue(source.contains("SpaceArchiveListItemRow("))
        assertTrue(contributionVideoItems.contains("renderContributionVideo(index, videoListItemModifier(enabled = homeSettings.cardAnimationEnabled))"))
        assertTrue(source.contains("AnimatedVideoListItem(modifier = cardModifier, enabled = homeSettings.cardAnimationEnabled)"))
        assertFalse(contributionVideoItems.contains("Modifier.animateItem()"))
        assertFalse(contributionVideoItems.contains("AnimatedContent("))
        assertFalse(contributionVideoItems.contains("SizeTransform("))
    }



    @Test
    fun `space video cards freeze native pixels for return morph`() {
        val source = source()
        val homeCard = SourceTextAssertions.slice(
            source,
            "private fun SpaceHomeVideoCard(",
            "private fun SpaceAggregateMediaCard(",
        )
        val aggregateCard = SourceTextAssertions.slice(
            source,
            "private fun SpaceAggregateMediaCard(",
            "private fun SpaceAggregatePosterCard(",
        )
        val archiveCard = SourceTextAssertions.slice(
            source,
            "private fun SpaceArchiveListItemRow(",
            "private fun SpaceAudioListItem(",
        )

        listOf(homeCard, aggregateCard, archiveCard).forEach { card ->
            assertTrue(card.contains("rememberNativeVideoCardSnapshotController("))
            assertTrue(card.contains("nativeCardSnapshot.modifier"))
            assertTrue(card.contains("nativeCardSnapshot.captureThen("))
        }
        assertTrue(homeCard.contains("nativeCardSnapshot.coverOverlayModifier"))
        // The pinned video card now reuses the archive row, so the snapshot controller lives
        // in the shared row instead of being duplicated in SpaceTopVideoCard.
        val topCard = SourceTextAssertions.slice(
            source,
            "private fun SpaceTopVideoCard(",
            "private fun SpaceNoticeCard(",
        )
        assertTrue(topCard.contains("SpaceArchiveListItemRow("))
        assertTrue(topCard.contains("badgeLabel = stringResource(R.string.pm_msg_pinned_badge)"))
    }

    @Test
    fun `contribution video actions live in the top overflow menu`() {
        val source = source()

        assertTrue(source.contains("AppWindowActionMenu("))
                assertTrue(source.contains("R.string.pm_spc_switch_grid"))
        assertTrue(source.contains("R.string.pm_spc_switch_list"))
        assertTrue(source.contains("R.string.pm_spc_sort_prefix"))
        assertTrue(source.contains("children = VideoSortOrder.entries.map"))
        assertTrue(source.contains("selected = currentSuccessState?.sortOrder == order"))
        assertFalse(source.contains("showVideoSortMenu"))
        assertFalse(source.contains("SpaceContributionToolbar("))
        assertFalse(source.contains("SpaceContributionVideoToolbarActions("))
        assertFalse(source.contains("SpaceContributionTabRow("))
        assertFalse(source.contains("SpaceContributionVideoActions("))
    }


    @Test
    fun `space media library uses card semantic corners`() {
        val source = source()
        val mediaCard = SourceTextAssertions.slice(
            source,
            "private fun SpaceAggregateMediaCard(",
            "private fun SpaceAggregatePosterCard(",
        )

        assertTrue(source.contains("AppShapes.container(ContainerLevel.Card)"))
        assertTrue(mediaCard.contains("AppShapes.containerCornerDp(ContainerLevel.Card)"))
        // Scope the raw-corner check to the media card: other space components legitimately
        // use RoundedCornerShape for pills/badges, so a file-wide assertion is meaningless.
        assertFalse(mediaCard.contains("RoundedCornerShape("))
        assertFalse(source.contains("ContainerLevel.Dialog"))
        assertFalse(source.contains("sourceCornerDp = 12"))
        assertFalse(source.contains("sourceCornerDp = 14"))
    }

    @Test
    fun `space search action scrolls to focused search bar and dynamic body opens comments`() {
        val source = source()

        assertTrue(source.contains("resolveSpaceSearchBarGridItemIndex("))
        assertTrue(source.contains("resolveSpaceSearchBarRevealScrollOffsetPx("))
        assertTrue(source.contains("else searchBarRevealScrollOffsetPx"))
        assertTrue(source.contains("val searchFocusRequester = remember { FocusRequester() }"))
        assertTrue(source.contains(".focusRequester(searchFocusRequester)"))
        assertTrue(source.contains("SpaceSearchEntryChip("))
        assertTrue(source.contains("onSearchEntryClick = { viewModel.setSearchMode(true) }"))
        // The focused row delegates to the shared liquid-aware search field; the screen must not
        // assemble its own bordered Field container (that caused the iOS-style chamfer).
        assertTrue(source.contains("AppLiquidAwareSearchField("))
        assertFalse(source.contains("AppShapes.borderedContainer(ContainerLevel.Field)"))
        // The dynamic card body no longer takes a primary-click override: the card's comment
        // action is routed to the dynamic detail destination instead.
        assertFalse(source.contains("onPrimaryClickOverride ="))
        assertTrue(source.contains("onCommentClick = { onDynamicDetailClick(dynamic.id_str) }"))
    }

    @Test
    fun `space profile exposes copy actions for its identifying text`() {
        val source = source()

        assertTrue(source.contains("copyOnLongPress(userInfo.name, stringResource(R.string.pm_spc_up_name))"))
        assertTrue(source.contains("copyOnLongPress(userInfo.sign, stringResource(R.string.pm_spc_up_bio))"))
        assertTrue(source.contains("copyOnLongPress(userInfo.mid.toString(), \"UID\")"))
        assertTrue(source.contains("R.string.pm_spc_copy_url"))
        assertTrue(source.contains("R.string.pm_spc_copy_uid"))
        assertTrue(source.contains("R.string.common_share"))
        assertTrue(source.contains("R.string.pm_msg_report"))
        assertTrue(source.contains("https://space.bilibili.com/${'$'}mid"))
    }

    @Test
    fun `space official verify follows piliplus multiline badge presentation`() {
        val source = source()
        val officialTag = SourceTextAssertions.slice(
            source,
            "private fun SpaceOfficialTag(",
            "private fun SpaceBadgeChip(",
        )

        assertTrue(source.contains("userInfo.official.spliceTitle.ifBlank"))
        assertTrue(officialTag.contains("Icons.Outlined.Bolt"))
        assertTrue(officialTag.contains("Color(0xFFFFCC00)"))
        // The badge label uses the shared typography token instead of a raw sp value.
        assertTrue(officialTag.contains("style = MaterialTheme.typography.labelSmall.copy("))
        assertFalse(officialTag.contains("maxLines = 1"))
        assertFalse(officialTag.contains("TextOverflow.Ellipsis"))
        assertFalse(officialTag.contains("widthIn("))
    }

    @Test
    fun `space follow actions follow piliplus header layout next to avatar`() {
        val source = source()

        assertTrue(source.contains("SpaceHeaderRelationActions("))
        assertTrue(source.contains("R.string.pm_spc_dm_desc"))
        assertTrue(source.contains("onMessageClick = onMessageClick"))
        assertTrue(source.contains("if (!isOwner)"))
        assertTrue(
            source.contains("PiliPlus 风格头部结构"),
            "relation actions should follow piliplus header layout next to avatar"
        )
        assertFalse(source.contains("resolveSpaceHeaderActionTopPaddingDp("))
        assertFalse(source.contains("topChromeInset = scaffoldPadding.calculateTopPadding()"))
    }

    @Test
    fun `space back button and up name stay in the pinned top bar`() {
        val source = source()
        val header = SourceTextAssertions.slice(
            source,
            "private fun SpaceHeader(",
            "private fun SpaceMainTabRow(",
        )

        assertTrue(source.contains("resolveSpacePinnedTopChromeScrim("))
        assertFalse(source.contains("nestedScroll(scrollBehavior.nestedScrollConnection)"))
        assertFalse(source.contains("scrollBehavior = scrollBehavior"))
        assertFalse(
            header.contains(".alpha(contentAlpha)"),
            "header name must not fade/slide with the collapsing banner"
        )
        assertFalse(
            header.contains("IntOffset(0, -translateYPx)"),
            "header must not translate the name row under the pinned chrome"
        )
    }

    @Test
    fun `space wide layout uses container geometry and content specific widths`() {
        val source = source()
        val header = SourceTextAssertions.slice(
            source,
            "private fun SpaceHeader(",
            "private fun SpaceHeaderIdentityInfo(",
        )
        val dynamicItems = SourceTextAssertions.slice(
            source,
            "items = dynamicCardItems",
            ") { dynamic ->",
        )

        assertTrue(source.contains("resolveSpaceAdaptiveLayoutSpec("))
        assertTrue(source.contains("windowSizeClass.widthDp.value.roundToInt()"))
        assertTrue(source.contains("adaptiveLayoutSpec.contentMaxWidthDp.dp"))
        assertTrue(source.contains("adaptiveLayoutSpec.dynamicColumns"))
        assertTrue(source.contains("maxWidth = adaptiveLayoutSpec.listContentMaxWidthDp.dp"))
        assertTrue(source.contains("useExpandedLayout = adaptiveLayoutSpec.useExpandedHeader"))
        assertTrue(header.contains("BoxWithConstraints("))
        assertTrue(header.contains("val renderedBannerWidth = maxWidth + outerPadding"))
        assertTrue(header.contains("resolveSpaceBannerMetrics("))
        assertFalse(header.contains("LocalConfiguration.current"))
        assertTrue(header.contains(".widthIn(max = 480.dp)"))
        assertTrue(dynamicItems.contains("span = { StaggeredGridItemSpan.SingleLane }"))
        assertTrue(source.contains("modifier = boundedListModifier"))
    }

    @Test
    fun `space screen includes liquid glass back to top button`() {
        val source = source()

        assertTrue(source.contains("AppLiquidGlassBackToTopButton("))
        assertTrue(source.contains("rememberBackToTopButtonEnabled()"))
        assertTrue(source.contains("gridState.animateScrollToTop()"))
        assertTrue(source.contains("shouldShowScrollToTop("))
    }

    @Test
    fun `space recent liked videos section provides view all action to open user liked list`() {
        val source = source()
        val likeSection = SourceTextAssertions.slice(
            source,
            "state.homeLikeVideos.isNotEmpty()",
            "itemsIndexed(",
        )

        assertTrue(likeSection.contains("R.string.pm_spc_recent_likes"))
        assertTrue(likeSection.contains("R.string.pm_spc_view_all"))
        assertTrue(likeSection.contains("onLikedVideosClick(state.userInfo.mid, state.userInfo.name)"))
        assertTrue(likeSection.contains("onViewAllClick("))
        assertTrue(source.contains("onLikedVideosClick: ((Long, String) -> Unit)? = null"))
    }

    private companion object {
        const val SCREEN_PATH = "app/src/main/java/com/android/purebilibili/feature/space/SpaceScreen.kt"
    }
}
