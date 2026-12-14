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
| R46 | 内置 ANVIL 补帧，优先骁龙 8 Elite Gen 5 的 NPU；30→60 和可单独关闭的 60→120，按主屏实际画面适配，排除背屏 | SettingsManager、AnvilPlayback、AnvilRenderer、AnvilSession、AnvilJni；SM8850 / V81 实验包，默认关闭，复用播放器 GL 输出 | 真机合成帧通过，待视频实测 |
| R47 | CuNNy 2×8、RAVU Zoom R2 可替代 Anime4K 和 FSR，并能与 ANVIL 同时使用 | SpatialUpscaler 共用帧后处理，播放器快捷菜单和画质增强算法选择 | 真机 GLES 计算链通过，待实际播放验证 |
| R48 | 播放页打开画质增强时恢复播放区域、面板半透明便于直观看效果；设置搜索里能看到补帧但页内找不到；搜索点击应直达条目位置 | shell VideoSettingsPanel 以 previewMode 传入 PlayerNativeSettingsPanel：`reservePlayerViewport=false` 不再挤压视频，Surface 用 0.62 alpha；AnvilNative 改为按 `System.loadLibrary` + 模型资源判断（包内 `extractNativeLibs=false`，旧判断读空的 nativeLibraryDir 恒为 false）；搜索侧用 `unavailableSettingsSearchSettingIds` 与页面渲染条件对齐，条目定位复用既有 SettingsItemAnchor 高亮滚动 | 真机已验证补帧开关可见、搜索结果直达并高亮；面板半透明待用户实机确认 |
| R49 | 补帧不再识别帧率，直接按 x2 / x4 倍率插帧；控制项放进全屏播放设置；删除 FSR 与 Anime4K 选项 | 设置项 `anvil_scale` 取代 `anvil_120`；`AnvilPolicy.anvilSyntheticCount`/`clampAnvilScale`（超过屏幕刷新自动降档）；`AnvilRenderer` 改为合成帧队列（x4 用 M=mid(A,B)、Q1=mid(A,M)、Q3=mid(M,B) 三次推理）；全屏「更多操作 → 画质增强」内嵌补帧开关与倍率；`SelectableEnhancementAlgorithms` 只保留 CuNNy 2×8 / RAVU Zoom R2，历史配置迁移到 CuNNy | 倍率策略已由 R50 取代；旧算法已退出播放渲染链路 |
| R50 | 修复超分和补帧同开时的尺寸切换与长按快进异常，固定 2 倍，超过 47 fps 停补并显示实时处理状态 | `AnvilPolicy` 按源帧率、实际倍速与到帧间隔判定；`AnvilRenderer` 只合成一个中间帧；`Anime4KPipelineRenderer` 重绘真实帧、按时间预算旁路，NPU 补帧后 GPU 超分；`PlayerEnhancementStatus` 显示状态与采样耗时 | Smooth 构建、签名安装及 4 项帧率策略测试通过；真机同开和快进待复验 |
| R51 | 修复同开超分和补帧时均提示跟不上 | `Anime4KPipelineRenderer` 检查未完成的 GPU 操作并自动恢复超分，满两个源帧间隔才报告超预算；`AnvilRenderer` 连续三次超时才暂停补帧，JNI 日志分别记录打包与回读、HTP 推理、上传与合成提交耗时 | Smooth 构建和签名安装通过，待播放日志测量 |
| R52 | 允许画面和声音一起延后播放，为补帧留出计算时间 | 需要解码后的前视队列、音画统一起播和处理吞吐验证；当前补帧样本 35–53 ms，30 fps 每对真实帧的间隔为 33.3 ms | R54 实现一帧前视，单独的自动音画补偿仍待验证 |
| R53 | 蓝牙耳机可手动设置音画延迟补偿 | 复用原有播放器音量面板的音画同步补偿，`PiliPlayerMenuStore` 按设备保存，`HiResCompatibleRenderersFactory` 按当前音频路由调整画面调度 | 原版已实现，±300 ms，25 ms 步进 |
| R54 | 解决补帧跟不上，明确 GPU/NPU 分工并移除误导性的 GPU 提交 0 ms | ANVIL 初始化和 HTP 推理移到单线程执行器。GPU 打包、合成和超分；保留一帧前视与单个在途任务。超分面板显示运行状态，日志记录补帧分段耗时 | Smooth 构建、签名安装及 5 项策略测试通过，待同开播放日志验证 |
| R55 | 优化补帧算法：提前处理，不要因为一帧跟不上就暂停 | `AnvilPolicy` 增加 `ANVIL_PIPELINE_DELAY_FRAMES=2` 与 `anvilDisplayOrdinal`；`AnvilRenderer` 改为提前两帧的流水线：到帧只显示两帧前的真实画面，打包、NPU 推理与合成放到随后的空闲渲染，推理完成即合成，合成帧插在下一真实帧之后；呈现窗口改用实际到帧间隔并提前一个提交余量唤醒；删除连续三次超时关闭 QNN 会话的 BUDGET 旁路，改为只丢弃当次合成帧并继续下一对；`Anime4KPipelineRenderer` 接入 `onRenderPass` 与延迟唤醒，`takeMidpoint` 退出 | 已构建、签名、装机 R55（2026-12-13），6 项策略单测通过；按用户要求未做真机测试 |
| R56 | 前视流水线从 2 秒改为半秒，后改为六帧 | 以 R63 最新要求为准 | 已由 R63 取代 |
| R57 | 修复补帧全程等待 | AnvilRenderer 区分帧对清理与时钟重置，首帧和跳帧保留时间基准，合成超时单独提示 | 已构建、签名并覆盖安装 R59，按要求未测试 |
| R58 | 修复画质增强开启后无变化 | Anime4KPipelineRenderer 根据实际纹理选择超分或限幅亮度锐化，状态区分 GPU 忙与实际处理 | 已构建、签名并覆盖安装 R59，按要求未测试 |
| R59 | 详情页切换横屏全屏时播放连续，避免重新加载、闪烁和卡顿 | VideoDetailPhoneInlineLayout 原位扩展，旋转沿用原布局类型，播放中跳过同步截图，视口变化保留解码输出与补帧队列 | 已构建、签名并覆盖安装 R59，按要求未测试 |
| R60 | 补帧面板在合成与超时之间反复闪烁 | AnvilRenderer 每秒统计已提交合成帧占比，整秒无成功帧才提示超时，单帧丢弃不关闭推理 | R63 已构建、签名并覆盖安装，按要求未测试 |
| R61 | 只开画质增强能否用 NPU，注意切换 | 核对 prepare.ps1、AnvilJni 和 upscale 资源，当前 HTP 上下文仅支持 ANVIL 双帧补帧，单开增强时释放补帧会话，CuNNy 和 RAVU 仍用 GPU | 初步调研，后续 CuNNy 迁移见 R65 |
| R62 | 画质增强开启后切换模型生效 | SpatialUpscaler 对不超过 1080p 的输入执行所选算法，再适配视口。切换时复用当前输入，不清补帧队列，PlayerSpatialStatus 显示实际执行算法 | R63 已构建、签名并覆盖安装，按要求未测试 |
| R63 | 补帧改为六帧前视 | AnvilRenderer 七张原帧与六张合成帧循环复用，GL 事件队列执行打包和合成，NPU 串行推理，过期只丢当前中间帧 | R63 已构建、签名并覆盖安装，按要求未测试 |
| R64 | 修复 CuNNy 2×8 高负载闪烁，RAVU Zoom R2 同样增加缓冲 | SpatialUpscaler 两张输出纹理交替使用，按槽检查 GPU 完成信号。双槽满时沿用同模型最近的增强画面，避免原图和增强画面交替。切模型、跳转、关闭增强时清队列。AnvilRenderer 排除未提交的合成帧 | R64 已构建、签名并覆盖安装，按要求未测试 |
| R65 | 优先适配单独超分的 NPU 路径 | CunnyGraph 从 CuNNy 2×8 原权重构建 HTP FP16 卷积图。CunnyNpuRenderer 异步推理并保留对应原帧。模型准备、失败或补帧启用时使用 GPU，RAVU 仍用 GPU | R65 已构建、签名并覆盖安装，按要求未测试 |
| R66 | 画质增强页显示 NPU 占用率 | PlayerNpuUsage 按秒显示当前播放器近一秒已完成 HTP 推理耗时占比，两个面板共用。非整机硬件计数器 | R65 已构建、签名并覆盖安装，按要求未测试 |
| R67 | 排查 NPU 利用率与双关后残留 34% | R65 日志确认单开 CuNNy 使用 HTP，双开后 HTP 仅处理补帧。PlayerNpuUsage 在双关或无表面时立即显示 0%，切换表面重建采集。NpuInference 重置统计并忽略旧任务回写 | R68 已构建、签名并覆盖安装，按要求未测试 |
| R68 | 补帧降至三帧前视，优化调度提高 NPU 利用率 | AnvilPolicy 与 AnvilRenderer 改为四张原帧和三张合成帧，AnvilJni 通过三槽 PBO 提前发起异步回读，按顺序检查完成信号并提交 HTP。取代 R63 的六帧延迟 | R68 已构建、签名并覆盖安装，按要求未测试 |
| R69 | 开关画质增强时视觉差异不明显 | R68 日志确认 CuNNy 已启用，1080p 输入在 1220 像素高的视口缩回显示。Anime4KPipelineRenderer 和 Anime4KShaders 在 CuNNy 双后端、RAVU 及超尺寸路径的最终显示阶段按屏幕像素增强亮度细节，平坦区域与高反差边缘减弱增益。关闭、倍速和温控旁路保持直接输出 | R69 已构建、签名并覆盖安装，按要求未测试 |
| R70 | 查明并修复番剧恢复播放黑屏，增强输出恢复健壮性 | 日志显示播放源恢复后解码器仍向占位 Surface 输出。BangumiPlayerComponents 在前台恢复或播放错误清除时通过 VideoOutputRouter 重新指定当前输出，等待可见视频和有效增强输入，释放旧视图并忽略其迟到回调。正常全屏切换不触发该恢复逻辑 | R70 已构建、签名并覆盖安装，按要求未测试 |
| R71 | 番剧仍在播放却被上滑折叠 | BangumiPlayerScreen 与 PortraitDetailPresentationPolicy 共用视频方向、暂停条件。片源尺寸或设置未就绪时不折叠，仅暂停模式恢复播放时展开，缓冲期间按播放意图处理。不改个人折叠与自动暂停偏好 | R71 已构建、签名并覆盖安装，按要求未测试 |
| R72 | 恢复番剧长按 2.5 倍速播放提示 | BangumiPlayerComponents 复用 PlayerLongPressSpeedHint，按实际速度显示，遵循隐藏、缩放和透明度设置。松手或取消时恢复原播放参数，退场不显示 1 倍速 | R72 已构建、签名并覆盖安装，按要求未测试 |
| R73 | 不支持 NPU/ANVIL 的设备隐藏所有 NPU 与补帧相关 UI 和文案 | 播放设置、设置搜索与播放器增强面板已由 AnvilNative.available 门控；Anime4KPlugin.description 同步改为按能力切换文案，不支持设备仅展示通用超分描述 | 已完成编译验证 |
| R74 | 接入 NPU SDR 转 HDR（ITMLUT + 10-bit BT.2020 PQ 真 HDR 输出） | 已由 R75 替换为 HDRTVNet++ | 已由 R75 取代 |
| R75 | 将 NPU SDR 转 HDR 升级为 HDRTVNet++（AGCM+LE）并消除开关及首帧黑屏 | HdrTvNetGraph 单图双输出 3D LUT 与空间残差，AnvilJni 异步 PBO 回读，ItmHdrRenderer 按 NPU 负载在 960×544/768×432/640×360/480×272 四档间无感切换；Anime4KGLSurfaceView 使用 RGBA_1010102 + EGL_EXT_gl_colorspace_bt2020_pq，DISPLAY_COPY 解决 sampler 单元冲突并支持首帧/关闭时 Rec.709→BT.2020 PQ 直通，开关不重建 SurfaceView | R75 已构建、签名并覆盖安装，按要求未测试 |
| R76 | 扩展 NPU 超 HDR 满载调度与实时画质微调选项 | ItmHdrConfig 与 SettingsManager/SettingsShareRegistry 接入分辨率档位（自动满载/1280×720~480×272 七档）、HDR 映射强度、局部增强强度、广色域饱和度、高光峰值增益与一键恢复默认；ItmHdrRenderer 根据帧间隔实时估算帧率，目标 NPU 负载拉高至 72%~92%；播放器增强面板与播放设置页同步暴露微调项并遵循 R73 门控 | R76 已构建、签名并覆盖安装，按要求未测试 |
| R77 | HDR 映射残影、暂停时无法预览微调、全屏动画偏慢 | ItmHdrRenderer 记录打包 / 推理 / 已产出三帧源纹理并对外暴露 matchedSource 与 protectedTextures，Anime4KPipelineRenderer 用与残差图同源的帧作为显示基帧（ANVIL 关闭时），换档首轮读回丢弃并自唤醒，暂停时也能完成一次刷新；AppSliderPreference 新增 onValueChangeFinished，ItmHdrTuningSection 拖动期间只走 GPU 实时预览、松手才落盘；PLAYER_GLASS_VISIBILITY_DURATION_MS 300→140、控制栏淡入淡出 140ms、详情面板滑入 130ms / 滑出 110ms | R77 已构建、签名并覆盖安装，按要求未测试 |
| R78 | 清理技术债与死代码：删除补帧（ANVIL）与 Anime4K / FSR 残留，只保留超分与 NPU SDR 转 HDR，并把散落的增强开关收拢到统一的画质增强分区 | 删除 `Anime4KPlugin.kt`、`Anime4KSettingsUi.kt`、`res/values/anvil.xml`、旧 `feature/anime4k` 测试与 `KEY_ANVIL_ENABLED`（含内置默认配置 `anvil_enabled`），全仓改名为 `feature.enhancement` / `NpuEnhancementNative` / `VideoEnhancement*`，`VideoEnhancementPlugin` 取代旧插件，baseline/startup profile 同步清理；`PlaybackSettingsScreen` 新增独立的 `SettingsSearchFocusIds.PLAYBACK_ENHANCEMENT` 分区与快捷跳转，内部复用 `VideoEnhancementSettingsSection(showPluginToggle = true)` 统一管理超分开关、算法、跨视频记忆与 NPU SDR→HDR 开关及微调；播放器面板与 `PlaybackSettingDirectory` / `SettingsSearchAvailabilityPolicy` 同步收敛，不再单独暴露补帧或 FSR | 已完成编译验证 |
| R79 | NPU SDR→HDR 在 4K 60fps 下卡顿（音频正常） | 日志定位为 Adreno 对 `GL_RGB16F` 残差图的 CPU 重排与 GL 线程逐像素 FP16 转换：单帧 `glTexSubImage2D` 耗时 13~16ms 并让 `packItm` 抢占 GL 线程。HDRTVNet++ 末层权重/偏置补到 4 通道，`registerBuffers` 期望 4 通道输出，`packItm` 只做 `memcpy` 到 staging，新增 `inferItm` 在 HTP 线程用 NEON 完成 RGBA8→RGB FP16 取样后才执行图推理；`uploadItm` 改用 `GL_RGBA`；`ItmHdrRenderer` 残差图改双缓冲乒乓写入，并把 GL 提交耗时 EMA 纳入自动升降档（超出帧预算 55% 降档、低于 35% 才升档）；第二轮：`createItm` 建图挪到独立 `BiliPai-HTP-Init` 线程（不再阻塞逐帧推理，消除 4~6 秒冻结）；`packItm` 改双 PBO 乒乓，LUT/残差图统一 `GL_RGBA` 直传；自动档位改为「推理耗时 vs 帧预算」判定并记录 `minAllowedTierIndex` 算力下限，避免 `npu.percent()` 在单帧超预算时误判导致升档震荡 | R79 已真机验证通过（用户确认不卡） |
| R80 | 静止与微动画面（人物嘴部、字幕）减少计算量 | 16×9 分块差分（NEON `vabdq_u8`，行步进 4 像素）与双参考（上次推理帧 + 上一帧）在 `NpuJni.cpp` 完成，运行在 `BiliPai-HTP` 推理线程的 `inferItm(force)` 内；`packItm` 只做单次 RGBA8 拷贝（GL 线程零差分），跳过推理时返回负数位编码「motion + 脏块范围」，`ItmHdrRenderer` 据此不上传 LUT、只推进显示基帧并统计 `skip`；整帧静止跳过推理，嘴部/字幕微动每 4 帧推理一次（中间帧复用旧 LUT/残差图），首帧与换档后强制完整推理；`FrameMotionDetector`（128×72 缩略图 + 双 PBO）给纯超分模式用；`cunny0..3.comp` / `ravu.comp` 增加 `uOffset`/`uLimit`，`SpatialUpscaler` 支持脏矩形局部重算（CuNNy 逐层 halo 3/2/1/0，RAVU 输出域 ±4 像素）；`VideoEnhancementPipelineRenderer` 只在开了超分且画面静止时复用上一帧结果，未开超分新帧一律直通显示；`CunnyNpuRenderer` 建图改到 `npuBuildWorker`；固定档位也每秒输出 `tier/inferMs/glMs/skip/motion` 诊断 | R80 已构建、签名并覆盖安装，待真机复测 |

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
