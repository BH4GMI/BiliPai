package com.android.purebilibili.feature.home

import com.android.purebilibili.testutil.SourceTextAssertions
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FeedContentTokenAdoptionTest {
    private val cardFiles = listOf(
        "HomeStyleSingleColumnVideoCard.kt",
        "HorizontalVideoCardStats.kt",
        "StoryVideoCard.kt",
        "VideoCard.kt",
    )

    @Test
    fun feedCardCompositions_readSharedSemanticTypography() {
        val sources = cardFiles.associateWith { name ->
            SourceTextAssertions.read("$CARDS_DIR/$name")
        }

        sources.forEach { (name, source) ->
            val typographyReader = when (name) {
                // 单卡走横向卡排版装配器，它内部仍调用 feedContentTypography（Standard 层级）。
                "HomeStyleSingleColumnVideoCard.kt" -> "horizontalVideoCardTypography()"
                // 统计行直接内联读取共享角色。
                "HorizontalVideoCardStats.kt" -> "feedContentTypography()"
                else -> "feedContentTypography("
            }
            assertTrue(source.contains(typographyReader), "$name 未读取共享信息流排版")
            if (name == "HomeStyleSingleColumnVideoCard.kt") {
                assertTrue(
                    SourceTextAssertions.read(HORIZONTAL_TYPOGRAPHY_POLICY)
                        .contains("horizontalVideoCardTypography() = com.android.purebilibili.core.ui.feedContentTypography("),
                    "$name 的排版装配器不再复用共享信息流排版",
                )
            }
            val requiredRoles = if (name == "HorizontalVideoCardStats.kt") {
                listOf("statistic")
            } else if (name == "HomeStyleSingleColumnVideoCard.kt") {
                listOf("title", "author", "coverBadge")
            } else {
                listOf("title", "author", "statistic", "coverBadge")
            }
            requiredRoles.forEach { role ->
                val roleMarker = if (name == "HorizontalVideoCardStats.kt") {
                    "feedContentTypography().$role"
                } else {
                    "contentTypography.$role"
                }
                assertTrue(
                    source.contains(roleMarker),
                    "$name 没有使用信息流排版角色 $role",
                )
            }
        }

        val sharedRowSource = SourceTextAssertions.read("$CARDS_DIR/VideoCard.kt")
        assertTrue(!sharedRowSource.contains("topSpacingDp"), "卡片间距不能通过裸整数绕过 token 扫描")
        assertTrue(sharedRowSource.contains("topSpacing: Dp"), "共享元数据行应接收已解析的 Dp")
    }

    @Test
    fun large_card_compositions_preserve_title_hierarchy_through_shared_roles() {
        val tokens = SourceTextAssertions.read(FEED_CONTENT_TOKENS)
        val roles = SourceTextAssertions.read(FEED_CONTENT_TEXT_ROLES)
        val story = SourceTextAssertions.read("$CARDS_DIR/StoryVideoCard.kt")

        assertTrue(tokens.contains("enum class FeedTitleHierarchy"))
        assertTrue(tokens.contains("MaterialTheme.typography.bodyMedium"))
        assertTrue(
            SourceTextAssertions.compact(tokens)
                .contains("FeedTitleHierarchy.Standard -> FeedContentTextRoles.titleStandard(bodyMedium)"),
            "Standard 标题层级必须委托给 design-tokens 的共享排版规则",
        )
        assertTrue(SourceTextAssertions.compact(roles).contains("fun titleStandard(base: TextStyle): TextStyle"))
        assertTrue(roles.contains("lineHeight = base.fontSize * 1.42f"))
        assertTrue(roles.contains("letterSpacing = 0.3.sp"))
        assertFalse(tokens.contains("MaterialTheme.typography.titleLarge"))
        assertFalse(roles.contains("MaterialTheme.typography.titleLarge"))
        assertTrue(story.contains("FeedTitleHierarchy.Standard"))
    }

    @Test
    fun feed_statistic_and_cover_badge_styles_use_tabular_numerals() {
        val roles = SourceTextAssertions.read(FEED_CONTENT_TEXT_ROLES)

        assertTrue(roles.contains("const val TabularNumerals = \"tnum\""))
        assertTrue(
            roles.contains("fontFeatureSettings = AppTypographyTokens.TabularNumerals"),
            "统计数与封面时长必须启用等宽数字",
        )
    }

    private companion object {
        const val CARDS_DIR =
            "app/src/main/java/com/android/purebilibili/feature/home/components/cards"
        const val HORIZONTAL_TYPOGRAPHY_POLICY = "$CARDS_DIR/HorizontalVideoCardLayoutPolicy.kt"
        const val FEED_CONTENT_TOKENS =
            "design-system/src/main/java/com/android/purebilibili/core/ui/FeedContentTokens.kt"
        const val FEED_CONTENT_TEXT_ROLES =
            "design-tokens/src/main/java/com/android/purebilibili/core/ui/FeedContentTextRoles.kt"
    }
}
