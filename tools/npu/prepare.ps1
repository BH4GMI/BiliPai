param(
    [Parameter(Mandatory)][string]$QairtRoot,
    [Parameter(Mandatory)][string]$NdkRoot,
    [string]$HdrTvNetWeights = ''
)
$ErrorActionPreference = 'Stop'
$repo = (Resolve-Path (Join-Path $PSScriptRoot '..\..')).Path
$bundle = Join-Path $repo 'build\failure-audit\anvil-sm8850\bundle'
$libs = Join-Path $bundle 'jniLibs\arm64-v8a'
$assets = Join-Path $bundle 'assets\npu'
$runtime = Join-Path $QairtRoot 'lib\aarch64-android'
$include = Join-Path $QairtRoot 'include\QNN'
$compiler = Join-Path $NdkRoot 'toolchains\llvm\prebuilt\windows-x86_64\bin\clang++.exe'
$source = Join-Path $repo 'app\src\main\cpp\npu\NpuJni.cpp'
New-Item -ItemType Directory -Force -Path $libs,$assets | Out-Null
& $compiler --target=aarch64-linux-android28 -std=c++17 -O3 '-march=armv8.2-a+fp16' -static-libstdc++ "-I$include" -fPIC -shared $source -lGLESv3 '-Wl,-z,max-page-size=16384' "-L$runtime" -lQnnHtp -ldl -o (Join-Path $libs 'libbilipai_npu.so')
if ($LASTEXITCODE -ne 0) { throw 'NPU JNI compilation failed' }
& python (Join-Path $PSScriptRoot 'cunny_weights.py') (Join-Path $assets 'cunny.fp16')
if ($LASTEXITCODE -ne 0) { throw 'CuNNy weights export failed' }
if (-not $HdrTvNetWeights) {
    $HdrTvNetWeights = Join-Path $repo 'build\failure-audit\anvil-sm8850\hdrtvnet_agcm_le.pth'
}
if (Test-Path -LiteralPath $HdrTvNetWeights) {
    & python (Join-Path $PSScriptRoot 'hdrtvnet_weights.py') $HdrTvNetWeights (Join-Path $assets 'hdrtvnet.fp16')
    if ($LASTEXITCODE -ne 0) { throw 'HDRTVNet++ weights export failed' }
}
foreach ($library in 'libQnnHtp.so','libQnnHtpPrepare.so','libQnnHtpV81Stub.so') {
    Copy-Item -LiteralPath (Join-Path $runtime $library) -Destination $libs
}
Copy-Item -LiteralPath (Join-Path $QairtRoot 'lib\hexagon-v81\unsigned\libQnnHtpV81Skel.so') -Destination $assets
