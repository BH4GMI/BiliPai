# BiliPai 定制版

基于 [jay3-yy/BiliPai](https://github.com/jay3-yy/BiliPai) 的第三方哔哩哔哩 Android 客户端。本仓库维护独立安装包与本地定制，当前基线为上游 0.13.0（664）。

[简体中文](README.md) · [English](README_EN.md)

## 本版定制

- 首页采用 4:3 封面，将播放量、评论量和时长集中到封面，默认隐藏发布日期。底栏保留推荐、动态、历史和我的四项。
- 播放页精简全屏控件和简介、评论布局。保留播放手势的起止震动，评论区可浏览。
- 视频退后台后继续使用当前音频输出，并按原时机释放视频解码资源。回到前台时，画面已恢复就跳过额外的输出重绑。

完整记录见 [定制需求](docs/CUSTOMIZATION_REQUIREMENTS.md) 和 [更新日志](CHANGELOG.md)。

## 构建与安装

需要 Android SDK 和 JDK 21。Windows 下运行：

- 调试构建：`.\gradlew.bat :app:assembleDebug`
- 本地装机版：`.\gradlew.bat :app:assembleSmooth`

装机版支持 Android 8.0 及以上，包名为 `io.github.bh4gmi.bilipai`。覆盖安装需要使用与设备现有版本相同的签名证书。旧包 `com.android.purebilibili` 可与本版并存，登录状态按应用隔离。

上游贡献与授权见 [原项目](https://github.com/jay3-yy/BiliPai) 和 [GPL-3.0 许可证](LICENSE)。
