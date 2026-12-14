#pragma once
#include "NpuSession.h"
#include <array>

inline void NpuSession::createHdrTvNet(uint32_t width, uint32_t height) {
    check(width % 8 != 0 || height % 8 != 0, "HDRTVNet size must be multiple of 8");
    check(qnn.contextCreate(backend, device, nullptr, &context), "HDRTVNet context");
    QnnHtpGraph_CustomConfig_t precision{};
    precision.option = QNN_HTP_GRAPH_CONFIG_OPTION_PRECISION;
    precision.precision = QNN_PRECISION_FLOAT16;
    QnnGraph_Config_t config = QNN_GRAPH_CONFIG_INIT;
    config.option = QNN_GRAPH_CONFIG_OPTION_CUSTOM;
    config.customConfig = &precision;
    const QnnGraph_Config_t* configs[] = {&config, nullptr};
    check(qnn.graphCreate(context, "hdrtvnet_agcm_le", configs, &graph), "HDRTVNet graph");

    auto makeTensor = [&](std::string name, Qnn_TensorType_t type, std::vector<uint32_t> dims,
                          void* data = nullptr, uint32_t size = 0) {
        Qnn_Tensor_t result = QNN_TENSOR_INIT;
        auto& t = result.v1;
        t.name = names.emplace_back(std::move(name)).c_str();
        t.type = type;
        t.dataType = QNN_DATATYPE_FLOAT_16;
        t.rank = dims.size();
        t.dimensions = shapes.emplace_back(std::move(dims)).data();
        t.memType = QNN_TENSORMEMTYPE_RAW;
        t.clientBuf = {data, size};
        check(qnn.tensorCreateGraphTensor(graph, &result), t.name);
        return result;
    };

    size_t offset = 0;
    auto consumeWeights = [&](const std::string& name, std::vector<uint32_t> dims) {
        uint32_t size = 2;
        for (auto d : dims) size *= d;
        check(offset + size > model.size(), "HDRTVNet weights");
        auto result = makeTensor(name, QNN_TENSOR_TYPE_STATIC, std::move(dims), model.data() + offset, size);
        offset += size;
        return result;
    };

    auto paramTensorU32 = [&](const std::string& pName, std::vector<uint32_t> dims, std::vector<uint32_t> vals) {
        auto& buf = u32Params.emplace_back(std::move(vals));
        Qnn_Param_t p = QNN_PARAM_INIT;
        p.paramType = QNN_PARAMTYPE_TENSOR;
        p.name = names.emplace_back(pName).c_str();
        p.tensorParam = QNN_TENSOR_INIT;
        auto& t = p.tensorParam.v1;
        t.name = names.emplace_back(pName + "_t_" + std::to_string(names.size())).c_str();
        t.type = QNN_TENSOR_TYPE_STATIC;
        t.dataType = QNN_DATATYPE_UINT_32;
        t.rank = dims.size();
        t.dimensions = shapes.emplace_back(std::move(dims)).data();
        t.memType = QNN_TENSORMEMTYPE_RAW;
        t.clientBuf = {buf.data(), static_cast<uint32_t>(buf.size() * sizeof(uint32_t))};
        check(qnn.tensorCreateGraphTensor(graph, &p.tensorParam), t.name);
        return p;
    };

    auto paramScalarU32 = [&](const std::string& pName, uint32_t val) {
        Qnn_Param_t p = QNN_PARAM_INIT;
        p.paramType = QNN_PARAMTYPE_SCALAR;
        p.name = names.emplace_back(pName).c_str();
        p.scalarParam.dataType = QNN_DATATYPE_UINT_32;
        p.scalarParam.uint32Value = val;
        return p;
    };

    auto paramScalarF32 = [&](const std::string& pName, float val) {
        Qnn_Param_t p = QNN_PARAM_INIT;
        p.paramType = QNN_PARAMTYPE_SCALAR;
        p.name = names.emplace_back(pName).c_str();
        p.scalarParam.dataType = QNN_DATATYPE_FLOAT_32;
        p.scalarParam.floatValue = val;
        return p;
    };

    auto paramScalarBool = [&](const std::string& pName, bool val) {
        Qnn_Param_t p = QNN_PARAM_INIT;
        p.paramType = QNN_PARAMTYPE_SCALAR;
        p.name = names.emplace_back(pName).c_str();
        p.scalarParam.dataType = QNN_DATATYPE_BOOL_8;
        p.scalarParam.bool8Value = val ? 1 : 0;
        return p;
    };

    auto addNode = [&](const std::string& name, const char* type,
                       std::vector<Qnn_Tensor_t> inputs, std::vector<Qnn_Tensor_t> outputs,
                       std::vector<Qnn_Param_t> params = {}) {
        auto& inArr = tensorBags.emplace_back(std::move(inputs));
        auto& outArr = tensorBags.emplace_back(std::move(outputs));
        auto& pArr = paramBags.emplace_back(std::move(params));
        Qnn_OpConfig_t op = QNN_OPCONFIG_INIT;
        op.v1.name = names.emplace_back(name).c_str();
        op.v1.packageName = QNN_OP_PACKAGE_NAME_QTI_AISW;
        op.v1.typeName = type;
        op.v1.numOfInputs = inArr.size();
        op.v1.inputTensors = inArr.data();
        op.v1.numOfOutputs = outArr.size();
        op.v1.outputTensors = outArr.data();
        op.v1.numOfParams = pArr.size();
        op.v1.params = pArr.empty() ? nullptr : pArr.data();
        check(qnn.graphAddNode(graph, op), name.c_str());
    };

    auto addConvWithWeights = [&](const std::string& name, Qnn_Tensor_t in,
                                  Qnn_Tensor_t wTensor, Qnn_Tensor_t bTensor,
                                  uint32_t outH, uint32_t outW, uint32_t outC,
                                  uint32_t stride, uint32_t pad) {
        auto out = makeTensor(name + "_out", QNN_TENSOR_TYPE_NATIVE, {1, outH, outW, outC});
        std::vector<Qnn_Param_t> params = {
            paramTensorU32(QNN_OP_CONV_2D_PARAM_STRIDE, {2}, {stride, stride}),
            paramTensorU32(QNN_OP_CONV_2D_PARAM_PAD_AMOUNT, {2, 2}, {pad, pad, pad, pad}),
            paramTensorU32(QNN_OP_CONV_2D_PARAM_DILATION, {2}, {1, 1}),
        };
        addNode(name, QNN_OP_CONV_2D, {in, wTensor, bTensor}, {out}, std::move(params));
        return out;
    };

    auto addConv = [&](const std::string& name, Qnn_Tensor_t in, uint32_t h, uint32_t w,
                       uint32_t inC, uint32_t outC, uint32_t k, uint32_t stride, uint32_t pad) {
        uint32_t oh = (h + 2 * pad - k) / stride + 1;
        uint32_t ow = (w + 2 * pad - k) / stride + 1;
        auto wT = consumeWeights(name + "_w", {k, k, inC, outC});
        auto bT = consumeWeights(name + "_b", {outC});
        return addConvWithWeights(name, in, wT, bT, oh, ow, outC, stride, pad);
    };

    auto addRelu = [&](const std::string& name, Qnn_Tensor_t in, uint32_t h, uint32_t w, uint32_t c) {
        auto out = makeTensor(name + "_out", QNN_TENSOR_TYPE_NATIVE, {1, h, w, c});
        addNode(name, QNN_OP_RELU, {in}, {out});
        return out;
    };

    auto addLeakyRelu = [&](const std::string& name, Qnn_Tensor_t in, uint32_t h, uint32_t w, uint32_t c, uint16_t slope) {
        auto& alphaVec = fp16Params.emplace_back(c, slope);
        auto alpha = makeTensor(name + "_a", QNN_TENSOR_TYPE_STATIC, {c}, alphaVec.data(), c * 2);
        auto out = makeTensor(name + "_out", QNN_TENSOR_TYPE_NATIVE, {1, h, w, c});
        addNode(name, QNN_OP_PRELU, {in, alpha}, {out});
        return out;
    };

    auto addBinary = [&](const std::string& name, const char* opType,
                         Qnn_Tensor_t a, Qnn_Tensor_t b, uint32_t h, uint32_t w, uint32_t c) {
        auto out = makeTensor(name + "_out", QNN_TENSOR_TYPE_NATIVE, {1, h, w, c});
        addNode(name, opType, {a, b}, {out});
        return out;
    };

    // 1. Input [1, H, W, 3]
    tensors[0] = makeTensor("in_sdr", QNN_TENSOR_TYPE_APP_WRITE, {1, height, width, 3});

    // 2. AGCM.classifier (Color_Condition)
    constexpr uint32_t cbIn[5] = {3, 16, 32, 64, 128};
    constexpr uint32_t cbOut[5] = {16, 32, 64, 128, 128};
    Qnn_Tensor_t condCur = tensors[0];
    uint32_t ch = height, cw = width;
    for (int i = 0; i < 5; ++i) {
        std::string p = "agcm_cb" + std::to_string(i);
        auto conv = addConv(p + "_c", condCur, ch, cw, cbIn[i], cbOut[i], 1, 1, 0);
        uint32_t nh = (ch - 1) / 2 + 1;
        uint32_t nw = (cw - 1) / 2 + 1;
        auto pool = makeTensor(p + "_p_out", QNN_TENSOR_TYPE_NATIVE, {1, nh, nw, cbOut[i]});
        std::vector<Qnn_Param_t> pparams = {
            paramTensorU32(QNN_OP_POOL_AVG_2D_PARAM_FILTER_SIZE, {2}, {3, 3}),
            paramTensorU32(QNN_OP_POOL_AVG_2D_PARAM_STRIDE, {2}, {2, 2}),
            paramTensorU32(QNN_OP_POOL_AVG_2D_PARAM_PAD_AMOUNT, {2, 2}, {1, 1, 1, 1}),
            paramScalarBool(QNN_OP_POOL_AVG_2D_PARAM_COUNT_PAD_FOR_EDGES, true),
            paramScalarU32(QNN_OP_POOL_AVG_2D_PARAM_ROUNDING_MODE, QNN_OP_POOL_AVG_2D_ROUNDING_MODE_FLOOR),
        };
        addNode(p + "_p", QNN_OP_POOL_AVG_2D, {conv}, {pool}, std::move(pparams));
        ch = nh;
        cw = nw;
        condCur = addLeakyRelu(p + "_lr", pool, ch, cw, cbOut[i], 0x3266 /*0.2*/);
        if (i < 4) {
            auto gamma = consumeWeights(p + "_g", {cbOut[i]});
            auto beta = consumeWeights(p + "_b", {cbOut[i]});
            auto normOut = makeTensor(p + "_in_out", QNN_TENSOR_TYPE_NATIVE, {1, ch, cw, cbOut[i]});
            std::vector<Qnn_Param_t> iparams = {
                paramScalarF32(QNN_OP_INSTANCE_NORM_PARAM_EPSILON, 1e-5f),
                paramScalarU32(QNN_OP_INSTANCE_NORM_PARAM_MODE, QNN_OP_INSTANCE_NORM_MODE_MU_SIGMA),
                paramScalarU32(QNN_OP_INSTANCE_NORM_PARAM_REGION, QNN_OP_INSTANCE_NORM_REGION_ACROSS_SPATIAL),
                paramScalarBool(QNN_OP_INSTANCE_NORM_PARAM_NORMALIZE_VARIANCE, true),
            };
            addNode(p + "_in", QNN_OP_INSTANCE_NORM, {condCur, gamma, beta}, {normOut}, std::move(iparams));
            condCur = normOut;
        }
    }
    auto condTail = addConv("agcm_tail", condCur, ch, cw, 128, 6, 1, 1, 0);
    auto condVec = makeTensor("agcm_vec", QNN_TENSOR_TYPE_NATIVE, {1, 1, 1, 6});
    {
        std::vector<Qnn_Param_t> rparams = {
            paramTensorU32(QNN_OP_REDUCE_MEAN_PARAM_AXES, {2}, {1, 2}),
            paramScalarBool(QNN_OP_REDUCE_MEAN_PARAM_KEEP_DIMS, true),
        };
        addNode("agcm_pool", QNN_OP_REDUCE_MEAN, {condTail}, {condVec}, std::move(rparams));
    }

    // 3. AGCM condition affine vectors (scale bias already +1)
    auto s1 = addConv("agcm_s1", condVec, 1, 1, 6, 64, 1, 1, 0);
    auto t1 = addConv("agcm_t1", condVec, 1, 1, 6, 64, 1, 1, 0);
    auto s2 = addConv("agcm_s2", condVec, 1, 1, 6, 64, 1, 1, 0);
    auto t2 = addConv("agcm_t2", condVec, 1, 1, 6, 64, 1, 1, 0);
    auto s3 = addConv("agcm_s3", condVec, 1, 1, 6, 3, 1, 1, 0);
    auto t3 = addConv("agcm_t3", condVec, 1, 1, 6, 3, 1, 1, 0);

    // 4. Shared AGCM pointwise MLP weights
    auto wFirst = consumeWeights("agcm_w0", {1, 1, 3, 64});
    auto bFirst = consumeWeights("agcm_b0", {64});
    auto wHr = consumeWeights("agcm_w1", {1, 1, 64, 64});
    auto bHr = consumeWeights("agcm_b1", {64});
    auto wLast = consumeWeights("agcm_w2", {1, 1, 64, 3});
    auto bLast = consumeWeights("agcm_b2", {3});

    auto applyAgcmMlp = [&](const std::string& p, Qnn_Tensor_t in, uint32_t th, uint32_t tw,
                            Qnn_Tensor_t* finalTensor = nullptr) {
        auto x = addConvWithWeights(p + "_c0", in, wFirst, bFirst, th, tw, 64, 1, 0);
        x = addBinary(p + "_m0", QNN_OP_ELEMENT_WISE_MULTIPLY, x, s1, th, tw, 64);
        x = addBinary(p + "_a0", QNN_OP_ELEMENT_WISE_ADD, x, t1, th, tw, 64);
        x = addRelu(p + "_r0", x, th, tw, 64);

        x = addConvWithWeights(p + "_c1", x, wHr, bHr, th, tw, 64, 1, 0);
        x = addBinary(p + "_m1", QNN_OP_ELEMENT_WISE_MULTIPLY, x, s2, th, tw, 64);
        x = addBinary(p + "_a1", QNN_OP_ELEMENT_WISE_ADD, x, t2, th, tw, 64);
        x = addRelu(p + "_r1", x, th, tw, 64);

        x = addConvWithWeights(p + "_c2", x, wLast, bLast, th, tw, 3, 1, 0);
        x = addBinary(p + "_m2", QNN_OP_ELEMENT_WISE_MULTIPLY, x, s3, th, tw, 3);
        if (finalTensor) {
            addNode(p + "_a2", QNN_OP_ELEMENT_WISE_ADD, {x, t3}, {*finalTensor});
            return *finalTensor;
        }
        return addBinary(p + "_a2", QNN_OP_ELEMENT_WISE_ADD, x, t3, th, tw, 3);
    };

    // Output 0: 17x17x17 3D LUT [1, 17, 289, 3]
    auto& grid = fp16Params.emplace_back();
    grid.reserve(17 * 17 * 17 * 3);
    for (int b = 0; b < 17; ++b) {
        for (int g = 0; g < 17; ++g) {
            for (int r = 0; r < 17; ++r) {
                grid.push_back(static_cast<uint16_t>(0)); // placeholder overwritten below
                grid.pop_back();
                __fp16 rf = static_cast<__fp16>(r / 16.0f);
                __fp16 gf = static_cast<__fp16>(g / 16.0f);
                __fp16 bf = static_cast<__fp16>(b / 16.0f);
                uint16_t ru, gu, bu;
                std::memcpy(&ru, &rf, 2);
                std::memcpy(&gu, &gf, 2);
                std::memcpy(&bu, &bf, 2);
                grid.push_back(ru);
                grid.push_back(gu);
                grid.push_back(bu);
            }
        }
    }
    auto lutGrid = makeTensor("identity_lut", QNN_TENSOR_TYPE_STATIC, {1, 17, 289, 3},
                              grid.data(), static_cast<uint32_t>(grid.size() * 2));
    tensors[1] = makeTensor("out_lut", QNN_TENSOR_TYPE_APP_READ, {1, 17, 289, 3});
    applyAgcmMlp("lut", lutGrid, 17, 289, &tensors[1]);

    // Low-res AGCM output feeding LE
    auto agcmLow = applyAgcmMlp("low", tensors[0], height, width);

    // 5. LE (HDRUNet3T1, nf=32) condition branches
    constexpr uint32_t nf = 32;
    constexpr uint32_t half = nf / 2;
    uint32_t h2 = height / 2, w2 = width / 2;
    uint32_t h4 = height / 4, w4 = width / 4;
    uint32_t h8 = height / 8, w8 = width / 8;

    auto cf = addLeakyRelu("le_cf0a", addConv("le_cf0", agcmLow, height, width, 3, 64, 3, 1, 1), height, width, 64, 0x2e66);
    cf = addLeakyRelu("le_cf1a", addConv("le_cf1", cf, height, width, 64, 64, 1, 1, 0), height, width, 64, 0x2e66);
    cf = addLeakyRelu("le_cf2a", addConv("le_cf2", cf, height, width, 64, 64, 1, 1, 0), height, width, 64, 0x2e66);

    auto c1 = addLeakyRelu("le_cn1_0a", addConv("le_cn1_0", cf, height, width, 64, 64, 1, 1, 0), height, width, 64, 0x2e66);
    c1 = addLeakyRelu("le_cn1_1a", addConv("le_cn1_1", c1, height, width, 64, 64, 1, 1, 0), height, width, 64, 0x2e66);
    c1 = addConv("le_cn1_2", c1, height, width, 64, half, 1, 1, 0);

    auto c2 = addLeakyRelu("le_cn2_0a", addConv("le_cn2_0", cf, height, width, 64, 64, 3, 2, 1), h2, w2, 64, 0x2e66);
    c2 = addLeakyRelu("le_cn2_1a", addConv("le_cn2_1", c2, h2, w2, 64, 64, 1, 1, 0), h2, w2, 64, 0x2e66);
    c2 = addConv("le_cn2_2", c2, h2, w2, 64, half, 1, 1, 0);

    auto c3 = addLeakyRelu("le_cn3_0a", addConv("le_cn3_0", cf, height, width, 64, 64, 3, 2, 1), h2, w2, 64, 0x2e66);
    c3 = addLeakyRelu("le_cn3_1a", addConv("le_cn3_1", c3, h2, w2, 64, 64, 3, 2, 1), h4, w4, 64, 0x2e66);
    c3 = addConv("le_cn3_2", c3, h4, w4, 64, half, 1, 1, 0);

    auto c4 = addLeakyRelu("le_cn4_0a", addConv("le_cn4_0", cf, height, width, 64, 64, 3, 2, 1), h2, w2, 64, 0x2e66);
    c4 = addLeakyRelu("le_cn4_1a", addConv("le_cn4_1", c4, h2, w2, 64, 64, 3, 2, 1), h4, w4, 64, 0x2e66);
    c4 = addConv("le_cn4_2", c4, h4, w4, 64, half, 3, 2, 1);

    auto addSft = [&](const std::string& name, Qnn_Tensor_t fea, Qnn_Tensor_t cond, uint32_t th, uint32_t tw) {
        auto sc0 = addLeakyRelu(name + "_sc0a", addConv(name + "_sc0", cond, th, tw, half, half, 1, 1, 0), th, tw, half, 0x2e66);
        auto sc1 = addConv(name + "_sc1", sc0, th, tw, half, nf, 1, 1, 0);
        auto sh0 = addLeakyRelu(name + "_sh0a", addConv(name + "_sh0", cond, th, tw, half, half, 1, 1, 0), th, tw, half, 0x2e66);
        auto sh1 = addConv(name + "_sh1", sh0, th, tw, half, nf, 1, 1, 0);
        auto mul = addBinary(name + "_mul", QNN_OP_ELEMENT_WISE_MULTIPLY, fea, sc1, th, tw, nf);
        return addBinary(name + "_add", QNN_OP_ELEMENT_WISE_ADD, mul, sh1, th, tw, nf);
    };

    auto addResSft = [&](const std::string& name, Qnn_Tensor_t x, Qnn_Tensor_t cond, uint32_t th, uint32_t tw) {
        auto f = addSft(name + "_sft1", x, cond, th, tw);
        f = addRelu(name + "_r1", addConv(name + "_c1", f, th, tw, nf, nf, 3, 1, 1), th, tw, nf);
        f = addSft(name + "_sft2", f, cond, th, tw);
        f = addConv(name + "_c2", f, th, tw, nf, nf, 3, 1, 1);
        return addBinary(name + "_res", QNN_OP_ELEMENT_WISE_ADD, x, f, th, tw, nf);
    };

    auto addUpConv = [&](const std::string& name, Qnn_Tensor_t x, uint32_t th, uint32_t tw) {
        auto c = addConv(name + "_c", x, th, tw, nf, nf * 4, 3, 1, 1);
        auto ps = makeTensor(name + "_ps_out", QNN_TENSOR_TYPE_NATIVE, {1, th * 2, tw * 2, nf});
        std::vector<Qnn_Param_t> params = {
            paramTensorU32(QNN_OP_DEPTH_TO_SPACE_PARAM_BLOCK_SIZE, {2}, {2, 2}),
            paramScalarU32(QNN_OP_DEPTH_TO_SPACE_PARAM_MODE, QNN_OP_DEPTH_TO_SPACE_MODE_CRD),
        };
        addNode(name + "_ps", QNN_OP_DEPTH_TO_SPACE, {c}, {ps}, std::move(params));
        return addRelu(name + "_relu", ps, th * 2, tw * 2, nf);
    };

    // 6. LE UNet trunk -> Output 1: spatial residual delta [1, H, W, 3]
    auto fea0 = addRelu("le_cf_r", addConv("le_cf", agcmLow, height, width, 3, nf, 3, 1, 1), height, width, nf);
    fea0 = addSft("le_sft1", fea0, c1, height, width);
    fea0 = addRelu("le_hr1_r", addConv("le_hr1", fea0, height, width, nf, nf, 3, 1, 1), height, width, nf);

    auto fea1 = addRelu("le_d1_r", addConv("le_d1", fea0, height, width, nf, nf, 3, 2, 1), h2, w2, nf);
    fea1 = addResSft("le_t1_0", fea1, c2, h2, w2);

    auto fea2 = addRelu("le_d2_r", addConv("le_d2", fea1, h2, w2, nf, nf, 3, 2, 1), h4, w4, nf);
    fea2 = addResSft("le_t2_0", fea2, c3, h4, w4);

    auto fea3 = addRelu("le_d3_r", addConv("le_d3", fea2, h4, w4, nf, nf, 3, 2, 1), h8, w8, nf);
    auto out = fea3;
    for (int i = 0; i < 4; ++i) out = addResSft("le_t3_" + std::to_string(i), out, c4, h8, w8);
    out = addBinary("le_t3_skip", QNN_OP_ELEMENT_WISE_ADD, out, fea3, h8, w8, nf);

    out = addBinary("le_u1_skip", QNN_OP_ELEMENT_WISE_ADD, addUpConv("le_u1", out, h8, w8), fea2, h4, w4, nf);
    out = addResSft("le_t4_0", out, c3, h4, w4);

    out = addBinary("le_u2_skip", QNN_OP_ELEMENT_WISE_ADD, addUpConv("le_u2", out, h4, w4), fea1, h2, w2, nf);
    out = addResSft("le_t5_0", out, c2, h2, w2);

    out = addBinary("le_u3_skip", QNN_OP_ELEMENT_WISE_ADD, addUpConv("le_u3", out, h2, w2), fea0, height, width, nf);
    out = addSft("le_sft2", out, c1, height, width);
    out = addRelu("le_hr2_r", addConv("le_hr2", out, height, width, nf, nf, 3, 1, 1), height, width, nf);

    // 输出补到 4 通道：RGBA16F 让 Adreno 直接按 64-bit 像素上传，
    // 避免 GL_RGB16F 由驱动在 CPU 上重排成 RGBA 造成 GL 线程卡顿。
    auto padChannels = [&](const std::string& name, std::vector<uint32_t> dims, uint32_t sourceChannels,
                           uint32_t targetChannels) {
        uint32_t targetElements = 1;
        for (auto d : dims) targetElements *= d;
        const uint32_t sourceElements = targetElements / targetChannels * sourceChannels;
        const size_t bytes = static_cast<size_t>(sourceElements) * 2;
        check(offset + bytes > model.size(), "HDRTVNet weights");
        auto& padded = fp16Params.emplace_back(targetElements, 0);
        const auto* source = reinterpret_cast<const uint16_t*>(model.data() + offset);
        const uint32_t groups = sourceElements / sourceChannels;
        for (uint32_t g = 0; g < groups; ++g) {
            for (uint32_t c = 0; c < sourceChannels; ++c) {
                padded[g * targetChannels + c] = source[g * sourceChannels + c];
            }
        }
        offset += bytes;
        return makeTensor(name, QNN_TENSOR_TYPE_STATIC, std::move(dims), padded.data(),
                          static_cast<uint32_t>(padded.size() * 2));
    };
    auto wConvLast = padChannels("le_clast_w", {3, 3, nf, 4}, 3, 4);
    auto bConvLast = padChannels("le_clast_b", {4}, 3, 4);
    tensors[2] = makeTensor("out_delta", QNN_TENSOR_TYPE_APP_READ, {1, height, width, 4});
    {
        std::vector<Qnn_Param_t> params = {
            paramTensorU32(QNN_OP_CONV_2D_PARAM_STRIDE, {2}, {1, 1}),
            paramTensorU32(QNN_OP_CONV_2D_PARAM_PAD_AMOUNT, {2, 2}, {1, 1, 1, 1}),
            paramTensorU32(QNN_OP_CONV_2D_PARAM_DILATION, {2}, {1, 1}),
        };
        addNode("le_clast", QNN_OP_CONV_2D, {out, wConvLast, bConvLast}, {tensors[2]}, std::move(params));
    }

    check(offset != model.size(), "HDRTVNet unexpected weight size");
    check(qnn.graphFinalize(graph, nullptr, nullptr), "HDRTVNet finalize");
}
