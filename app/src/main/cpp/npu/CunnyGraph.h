#pragma once
#include "NpuSession.h"

// Same four HWIO convolutions as the GLSL path. The GL passes handle luminance,
// edge extension, tanh and the final 2x pixel shuffle.
inline void NpuSession::createCunny(uint32_t width, uint32_t height) {
    check(qnn.contextCreate(backend, device, nullptr, &context), "CuNNy context");
    QnnHtpGraph_CustomConfig_t precision{};
    precision.option = QNN_HTP_GRAPH_CONFIG_OPTION_PRECISION;
    precision.precision = QNN_PRECISION_FLOAT16;
    QnnGraph_Config_t config = QNN_GRAPH_CONFIG_INIT;
    config.option = QNN_GRAPH_CONFIG_OPTION_CUSTOM;
    config.customConfig = &precision;
    const QnnGraph_Config_t* configs[] = {&config, nullptr};
    check(qnn.graphCreate(context, "cunny", configs, &graph), "CuNNy graph");

    auto tensor = [&](std::string name, Qnn_TensorType_t type, std::vector<uint32_t> dims,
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
    auto weights = [&](std::string name, std::vector<uint32_t> dims) {
        uint32_t size = 2;
        for (auto d : dims) size *= d;
        check(offset + size > model.size(), "CuNNy weights");
        auto result = tensor(name, QNN_TENSOR_TYPE_STATIC, dims, model.data() + offset, size);
        offset += size;
        return result;
    };
    auto node = [&](const std::string& name, const char* type, Qnn_Tensor_t* inputs,
                    uint32_t count, Qnn_Tensor_t& output, Qnn_Param_t* params = nullptr) {
        Qnn_OpConfig_t op = QNN_OPCONFIG_INIT;
        op.v1.name = name.c_str();
        op.v1.packageName = QNN_OP_PACKAGE_NAME_QTI_AISW;
        op.v1.typeName = type;
        op.v1.numOfInputs = count;
        op.v1.inputTensors = inputs;
        op.v1.numOfOutputs = 1;
        op.v1.outputTensors = &output;
        op.v1.numOfParams = params ? 3 : 0;
        op.v1.params = params;
        check(qnn.graphAddNode(graph, op), name.c_str());
    };
    uint32_t ones[] = {1, 1, 1, 1};
    uint32_t dims[] = {2, 2};
    tensors[0] = tensor("luma", QNN_TENSOR_TYPE_APP_WRITE, {1,height,width,1});
    auto current = tensors[0];
    for (int layer = 0; layer < 4; ++layer) {
        const auto suffix = std::to_string(layer);
        Qnn_Param_t params[3]{};
        const char* keys[] = {QNN_OP_CONV_2D_PARAM_STRIDE, QNN_OP_CONV_2D_PARAM_PAD_AMOUNT,
                              QNN_OP_CONV_2D_PARAM_DILATION};
        for (int i = 0; i < 3; ++i) {
            auto& param = params[i];
            param.paramType = QNN_PARAMTYPE_TENSOR;
            param.name = keys[i];
            param.tensorParam = QNN_TENSOR_INIT;
            auto& t = param.tensorParam.v1;
            t.name = names.emplace_back(keys[i] + suffix).c_str();
            t.type = QNN_TENSOR_TYPE_STATIC;
            t.dataType = QNN_DATATYPE_UINT_32;
            t.rank = i == 1 ? 2 : 1;
            t.dimensions = dims;
            t.memType = QNN_TENSORMEMTYPE_RAW;
            t.clientBuf = {ones, i == 1 ? 16u : 8u};
            check(qnn.tensorCreateGraphTensor(graph, &param.tensorParam), t.name);
        }
        const uint32_t channels = layer == 3 ? 4 : 8;
        Qnn_Tensor_t inputs[] = {current, weights("w"+suffix, {3,3,layer ? 8u : 1u,channels}),
                                 weights("b"+suffix, {channels})};
        auto conv = tensor("features"+suffix, layer == 3 ? QNN_TENSOR_TYPE_APP_READ :
                           QNN_TENSOR_TYPE_NATIVE, {1,height,width,channels});
        node("conv"+suffix, QNN_OP_CONV_2D, inputs, 3, conv, params);
        if (layer == 3) {
            tensors[1] = conv;
        } else {
            current = tensor("positive"+suffix, QNN_TENSOR_TYPE_NATIVE, {1,height,width,channels});
            node("relu"+suffix, QNN_OP_RELU, &conv, 1, current);
        }
    }
    check(offset != model.size(), "CuNNy unexpected weight size");
    check(qnn.graphFinalize(graph, nullptr, nullptr), "CuNNy finalize");
}
