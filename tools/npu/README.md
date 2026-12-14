# SM8850 NPU 增强包

在 Windows 项目根目录运行。需要 Python 3.9 以上、Android NDK 28.0.13004108 与 Qualcomm QAIRT 2.42.0.251225。SDK 在本地准备。

~~~powershell
.\tools\npu\prepare.ps1 -QairtRoot $env:QAIRT_SDK_ROOT -NdkRoot $env:ANDROID_NDK_HOME
.\gradlew.bat "-PnpuBundle=build\failure-audit\anvil-sm8850\bundle" :app:assembleSmooth
~~~

产物：`jniLibs\arm64-v8a\libbilipai_npu.so`（含 QNN HTP 运行时依赖）与 `assets\npu\`（`cunny.fp16`、`hdrtvnet.fp16`、`libQnnHtpV81Skel.so`）。缺少 `hdrtvnet.fp16` 时只打包超分，NPU SDR→HDR 入口在设备上不出现。

两条推理链共用同一 HTP 会话队列：串行建图与执行，同一时刻只占用一个 graph。

## 超分 CuNNy 2×8

`prepare.ps1` 生成的 `cunny.fp16` 提供四层卷积权重，`libQnnHtpPrepare.so` 在运行时按当前输入尺寸构建 FP16 图。GL 负责亮度提取、边界扩展、数据传输、tanh 及像素重排合成，HTP 执行卷积和 ReLU。边缘采用输入扩展，和逐层钳位的 GPU 输出可能略有差异。建图期间使用 GPU，收到第一张 NPU 输出后切换，推理忙时沿用上一次增强结果。建图或执行失败自动回到 GPU。

## SDR 转 HDR（HDRTVNet++ / Ensemble_AGCM_LE）

`hdrtvnet.fp16` 提供 17³ AGCM（3D LUT）与三层 SFT U-Net 空间残差两路输出，输入固定为播放在设置里选定的推理分辨率档位（1280×720 ~ 480×272，默认按 NPU 负载自动升降）。GL 侧把源帧下采样到档位尺寸并异步读回，NPU 输出 `lut3d` 与 `delta2d` 两张纹理，最终显示着色器把 SDR 映射到 10-bit BT.2020 PQ，并按用户调节的强度、局部增强、广色域饱和度与高光增益融合。

空间残差只对产出它的那一帧有效，因此显示必须回到同源帧，否则运动画面会拖影。

## 日志

`adb logcat -s VideoEnhancement SpatialUpscaler CunnyNpu ItmHdr` 可查看状态与错误。面板每秒更新本播放器近一秒内已完成的 graphExecute 调用耗时占比，包含调用同步开销，不含建图、GL 和排队时间。暂停、移除表面或双关时重置统计。已提交的旧任务不会回填新窗口。该读数无法反映其他进程或整机 NPU 硬件利用率。

## GPU 超分路径

CuNNy 2×8 与 RAVU Zoom R2 在同一 GL 命令流中交替写入两张独立输出纹理，各自使用同步对象，无阻塞地检查最早的任务。以 1080p 输入的 CuNNy 为例，第二张 3840×2160 RGBA8 纹理增加约 32 MiB 显存。两槽均忙时重用同一模型最近的输出，可能短时重复画面。切换模型、跳转及关闭增强时清空队列。
