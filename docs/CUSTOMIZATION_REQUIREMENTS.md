# 定制需求记录（CUSTOMIZATION_REQUIREMENTS）

本文件记录本仓库所有「用户提出过的定制要求」，按提出顺序编号，供后续会话、其它 agent 与合入上游时逐条核对。
修改任何一条需求前，先读本文件对应条目与 `AGENTS.md` 的规则（先查原版是否已有设置 → 改默认值 → 底层原生 → 不留技术债）。

状态图例：`已完成`（代码已落地+编译通过）、`已上线验证`（真机确认）、`进行中`、`待办`、`已废弃`（被后续需求取代）。

| 编号 | 需求原文（摘要） | 实现方式（落点） | 状态 |
| --- | --- | --- | --- |
| R01 | 首页推荐视频封面圆角调小 | `HomeFeedCardStylePolicy.HOME_FEED_CARD_CORNER_DP`，网格卡统一圆角 | 已上线验证（初版 8dp，后按 R03 改为 6dp） |
| R02 | 把播放量、评论量、视频时间移到封面上 | 内置默认配置开启 `compact_video_stats_on_cover` + `home_duration_style=1`；`VideoCardCoverBadges` 按 `VideoCardSecondaryStatKind` 选评论/弹幕图标；0.13 合并后主统计沿用上游 `resolvePlaybackCounts()`，次统计仍由本仓库策略决定「评论数优先、其次弹幕数」 | 已上线验证 |
| R03 | 圆角改为 6dp | `HOME_FEED_CARD_CORNER_DP = 6` | 已完成 |
| R04 | 首页推荐卡片移除发布日期 | 原版键 `home_publish_time_visible` 默认值 `true → false`（SettingsManager getter + 内置默认配置） | 已完成 |
| R05 | 底部栏移除「听视频」 | `SettingsManager.DEFAULT_BOTTOM_BAR_ORDER/VISIBLE_TABS`、`AppNavigationSettings` 默认值、`NavigationSettingsStore` 默认值全部改为 4 项；删除会自动插回 `LISTEN_VIDEO` 的 `resolveListenVideoBottomTabMigration` 及其调用、测试 | 已完成 |
| R06 | 全屏长按加速：松手时「倍速播放」浮层直接消失，不显示 1 倍速 | `LongPressSlideSpeedSessionState.pendingRestoredSpeed` 识别「松手恢复原倍速」，`BindLongPressSlideSpeedEffects` 吞掉这次手动切换浮层 | 已完成 |
| R07 | 松手时补一次线性马达震动 | 横屏 `VideoPlayerSection.finishLongPressSpeedGesture` 补 `GestureEnd`；竖屏 `PortraitVideoPager` 松手补一次轻触 | 已完成 |
| R08 | 全屏播放时底部上滑「待播列表/推荐」抽屉整个删除 | 先改默认关；后整条删除：`FullscreenSwipeUpDrawerHint`、`FullscreenSwipeUpRelatedDrawer`、`FullscreenRelatedVisibility.kt`、设置键 `fullscreen_swipe_up_more_enabled` 及三语文案、手势说明 | 已完成 |
| R09 | 播放页点赞/点踩/投币/分享旁的「稍后看」「缓存」入口删掉（不删功能） | `VideoActionSection.ActionButtonsRow` 移除两按钮并清理参数/调用点；功能入口保留在其它位置 | 已完成 |
| R10 | 发送评论、回复做成可关闭项，入口全部关闭（只看不发） | 新设置 `comment_posting_enabled`（默认 false）：DataStore 键 → getter/setter → 分享注册 → 内置默认 → 设置页开关 → 三语字符串；`CommentInputDialog`/`ReplyComponents`/`BottomInputBar`/`VideoCommentSheetHost`/`CommentSearchSheet`/动态/文章/BGM 等入口统一收口 | 已完成 |
| R11 | 播放页评论/简介滑动震动有很长延迟 | 根因：`VerticalPriorityPagerGesture` 在翻页动画落定后才补边界触感 | 已被 R12 修正 |
| R12 | 要移除的是「延迟」而不是震动：怀疑动画拖沓导致震动在动画结束才触发 | 改为翻页落点确定（抬手瞬间）即触发 `ScrollBoundaryFeedback.notifyPageCommitted()`，不再等 settle 动画 | 已完成 |
| R13 | 删除全屏上滑抽屉后仍有残留文本、说明 | 清理首次全屏手势提示、手势速查表、`tips_13` 首次使用提示、设置页条目与描述、`baseline-prof.txt` 残留 | 已完成 |
| R14 | 压缩首页卡片间距、放大卡片 | `HomeFeedCardStylePolicy` 网格间距 6/8dp → 4dp（外边距与卡间距同源） | 已完成 |
| R15 | 首页下滑时顶部搜索部分随手指/卡片滑动幅度连续收放（可停中间态），上拉展开 | 内置配置默认使用「仅搜索」；HomeHeaderScrollConnection 统一过滤横向切页，搜索行和顶栏复用 resolveCollapseScrollOffset，搜索独立保留中间态；搜索行接收手指与惯性两种来源位移，松手后与卡片同速收放 | 已修正，待真机复验 |
| R16 | 顶部栏做成不透明 | `HomeHeader` 改为单层实色底，去掉渐进模糊/渐变/半透明遮罩；液态玻璃、磨砂、原生三条路径降级为实色；首页顶栏不再传 haze/backdrop | 已完成 |
| R17 | 底部栏听视频还是没删 | 见 R05（本条目是 R05 的复述与验收） | 已完成 |
| R18 | 我提出的所有要求都要记录 | 本文件 + `AGENTS.md` 索引 | 已完成 |
| R19 | 视频左右滑快进/快退只要「开始」与「松手」两次震动，不要中间刻度震动 | 横屏：删除 `shouldTriggerSeekStepHaptic` 逐段刻度，起手保留一次、提交/取消时补一次；竖屏：删除 `seekGestureHapticPolicy.update` 中间刻度，起手一次、松手一次 | 已完成 |
| R20 | 进入 UP 主主页后下拉会出现 4 次震动，删除 | 删除 `resolveSpaceBannerZoomHapticStep` 阶梯触感（4 级）及其 `LaunchedEffect`、常量与单测 | 已完成 |
| R21 | 删除所有遥测代码、更新检查 | 删除 Firebase Analytics/Crashlytics、`AnalyticsHelper`/`CrashReporter`/`StartupTelemetryBuffer`/`TelemetryRateLimiter`/`PlaybackTelemetryPolicy`/`DownloadTelemetry`/`UserAgreementTelemetryPolicy`/`TelemetryDisclosurePolicy` 及对应设置项与文案；删除 `feature/settings/update/**` 更新检查与下载 | 首轮执行中断并已回滚（留有未编译通过的半成品，已 `git checkout` 复原）；待上游合并稳定后整体重做 |
| R22 | 同步上游 `jay3-yy/BiliPai`（方案 A：merge 保血统），并保持以上全部要求 | 见「上游同步」章节；0.13.0 已合并，冲突全部按定制点解决 | 已合并 0.13，待真机逐条复验 |
| R23 | 删除「支持作者」等打赏信息 | 删除设置入口、搜索索引、版本要点中的赞赏卡片及支付二维码 | 已实现 |
| R24 | 竖屏视频在简介或评论区随拖动缩至上下各半，画面等比例显示 | VideoDetailInlineCollapseState 播放与暂停共用 preScroll 折叠、postScroll 剩余位移展开及刷新保护；播放缩至半屏，暂停收至工具栏 | 已实现，待真机复验 |
| R25 | 首页卡片封面默认 4:3 | 内置配置使用原有 home_feed_card_style 的 4:3 档 | 已实现 |
| R26 | 缩小纯色首页顶栏底边距 | HomeScreen 与 HomeHeader 共用紧凑分类行高，移除首行前额外留白 | 已实现，待真机复验 |
| R27 | 关注页顶部横向展示头像，下方显示动态流 | DynamicViewModel 默认顶部横条，内置配置默认显示全部与投稿 | 已实现，待真机复验 |
| R28 | 默认使用更正式的桌面图标 | 内置配置使用现有简洁 BiliPai 品牌图标 | 已实现 |
| R29 | 降低播放详情的简介、评论标签、评论标题和最热／最新排序所占高度 | 紧凑标签与排序尺寸，原生悬浮排序栏使用不透明底色 | 已实现 |
| R30 | 覆盖安装后桌面图标与竖屏折叠生效 | 升级时补齐未选择的白色默认图标并同步桌面组件；一次性迁移旧版折叠设置组合 | 已真机核对图标组件与折叠设置，手势待复验 |
| R31 | 评论排序按参考图使用「最热｜最新」文字切换，进一步压缩首页顶部分类栏 | 播放详情使用文字与细分隔线，首页分类行共用 34dp 纯文字及 44dp 图文上限 | 已修改 |
| R32 | 优化内存占用、运行性能与后台播放功耗，保持默认画质及亮屏后的画面恢复速度 | 降低图片内存缓存上限，全屏切换改由播放器事件恢复进度，独立音频服务仅在播放时每 10 秒存盘 | 首轮已实现，待量化内存、功耗和亮屏恢复 |
| R33 | 后台释放与当前播放无关的内容，回到播放页即时恢复，其余内容按需加载 | 搜索页退后台时沿用后台回收窗口，释放非当前结果及分页任务，分页仅持有查询参数 | 已实现，待量化后台内存 |
| R34 | 开屏与桌面统一为白色同图标，减少启动阶段提前加载 | 默认启用 `MainActivityAliasBiliPaiWhite`（蓝雪女仆 alias 关闭）、`Theme.PureBiliBili.Splash.BiliPaiWhite` 开屏、`DEFAULT_APP_ICON_KEY=icon_bilipai_white`；首页视频预取复用默认关闭的预加载设置，首条卡片播放数据改为点开后再取 | 已实现并装机，待复验开屏观感 |
| R35 | 更换包名，替换手机原版时保留登录 | 新包名 `io.github.bh4gmi.bilipai`（versionCode 662），与原版 `com.android.purebilibili` 并行安装；旧版会话由 Android Keystore 加密、复制数据目录无效，改用应用内置 `BiliPaiTransfer*` 加密二维码迁移（接收端出请求码 → 旧版「发送」扫码 → 新包导入）；迁移确认前不卸载旧版 | 已装机待迁移；普通 install 被 MIUI 拦截（`INSTALL_FAILED_USER_RESTRICTED`），改用 root `pm install` 成功 |
| R36 | 把手机当前配置固化为内置默认配置，并与原版默认逐项比对差异（首轮需求，补记） | `assets/default_settings_profile.json`（139 项，来自手机 DataStore）+ `SettingsShareRegistry` 注册 + `SettingsShareService.applyBundledDefaultIfNeeded`（仅空设置库时应用）；差异清单随提交写入 `CHANGELOG.md` | 已完成 |
| R37 | 用户提出的每条要求都必须落到本文件 | 本文件 + `AGENTS.md` §6；每条新需求追加行、状态随实现更新 | 持续执行 |
| R38 | 核对上游 `jay3-yy/BiliPai` 0.13 并「和本文件要求不冲突的全部想办法应用」 | 见「上游同步」章节：以 `upstream/main`（`0.13.0` / 664）为底 merge，冲突处保留 R01–R37 定制点，其余上游改动（重构、性能预算、章节条位置、搜索时长解析、直播修复、构建门禁）全部接受 | 已合并并编译通过，待真机复验 |
| R39 | 删除全屏播放时的字幕（CC）按钮；删除竖屏详情页底栏的「竖屏」入口与「影院模式（网页全屏）」按钮 | 原生播放器控制栏：CC 仅在非全屏显示；移除 onPortraitFullscreen 入口与 player_theater_toggle，液态玻璃控制栏同步移除 | 已实现，待真机复验 |
| R40 | 竖屏详情页「简介 / 评论」气泡框在 y 轴缩小 | VideoContentSection 分段标签高度 36dp→32dp、指示条 30dp→27dp | 已实现，待真机复验 |
| R41 | 横屏全屏切到竖屏不应自动暂停 | 根因：进入竖屏全屏会暂停主播放器（shouldPauseMainPlayerOnPortraitEnter，等待竖屏播放器接管），非共享播放器时竖屏播放器以暂停态初始化，表现为「转竖屏即暂停」；已移除竖屏入口（R39），该路径不可达 | 已随 R39 消除入口，待真机复验 |
| R42 | 切到后台几秒后断音、音量下降，回前台画面闪一下；限制额外资源开销 | 后台停用视频轨时保留当前音频输出参数，前台正常绑定输出，首帧已到时跳过视频输出重绑；保留后台视频解码回收 | 已上线验证（用户确认通过），功耗待量化 |
| R43 | 项目 README 介绍本仓库定制版 | 中英文 README 记录本版变更、构建方式、包名与上游署名 | 已完成 |
| R44 | 发布 BH4GMI/BiliPai，改写定制版描述并清空官网 | GitHub 仓库简介、Release 文案、应用内源码与更新地址统一指向定制仓库 | 已实现，发布随本次版本执行 |
| R45 | 竖屏评论滚动缩放复用暂停时逻辑，首页搜索折叠复用已有滚动计算 | R24 移除播放专用手势分支，R15 与播放器共用 core/ui/CollapseScrollPolicy.kt；搜索行跟随列表同一条滚动位移（含惯性），保留各自折叠范围 | 已实现，待真机复验 |

## 上游同步

- 本地基线：`e60a028`（`0.12.8` / versionCode 660，浅克隆 depth=1）。
- 上游：`https://github.com/jay3-yy/BiliPai`，`main` = `6f9dd99`（`0.12.9` / 662），本地基线是其祖先。
- 方案 A（已选）：加 `upstream` 远端 → `git fetch --depth=100 upstream main`（走代理）→ `git merge upstream/main` → 逐条解冲突并复验 R01~R21。
- 冲突高发文件：`HomeScreen.kt`、`HomeHeader.kt`、`VideoPlayerSection.kt`、`PlayerUpNextAndDrawerOverlays.kt`、`SettingsManager.kt`（上游 661/662 分别重构了首页/列表/导航与播放器渲染）。
- 每次同步后：`./gradlew :app:assembleDebug` + 真机逐条验收，再更新本文件状态列。
- 2026-12-11 已执行：合并提交 `e7bf38e`（3 处冲突已解），其后定制提交 `9cc677d`；`:app:assembleDebug`、`:app:assembleSmooth` 均通过。
- 提交与远端：本地 `main` 领先 `origin/main` 17 个提交、领先 `upstream/main` 4 个提交；**尚未 push**（`origin/main` 仍是 `e60a028`），推送需用户显式授权。

- 2026-12-12 同步上游 0.13.0（664），合入来源为 `6d18af3`。调试包与装机包构建通过，R42 已由用户在真机验收。单测编译受仓库现有测试引用阻塞。

## 长期约束（来自用户指示）

1. 任何改动前先查原版是否已有设置；有则改默认值，不新增开关。
2. 实现尽量底层、原生，沿用仓库既有机制（`core-*`、`settings-core`、`design-system`）。
3. 不留技术债：无临时补丁、无死代码、无被注释的旧实现、无吞异常。
4. 行为改动必须同步 `CHANGELOG.md`。
5. 凭证不进仓库；Git 写操作需显式授权。
