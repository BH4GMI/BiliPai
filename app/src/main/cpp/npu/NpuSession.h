#pragma once
#include <QnnInterface.h>
#include <HTP/QnnHtpDevice.h>
#include <android/log.h>
#include <chrono>
#include <cstdio>
#include <cstring>
#include <dlfcn.h>
#include <stdexcept>
#include <string>
#include <vector>
#include <QnnOpDef.h>
#include <HTP/QnnHtpGraph.h>
#include <deque>

inline void check(uint64_t error, const char* operation) {
    if (error) throw std::runtime_error(std::string(operation) + ": " + std::to_string(error));
}

// QNN 图编译（graphFinalize）单次耗时以秒计，把编译结果序列化成 context binary 落盘，
// 后续同一档位直接反序列化重建，可把首帧 HDR 等待从数秒降到几百毫秒。
// 头部同时记录输入/输出张量的 id、名字与形状，反序列化后无需再建图就能直接绑定共享内存。
struct QnnCacheHeader {
    static constexpr uint32_t MAGIC = 0x4250514Eu; // 'BPQN'
    static constexpr uint32_t VERSION = 1u;
    static constexpr int MAX_TENSORS = 3;
    static constexpr int NAME_BYTES = 32;

    uint32_t magic = MAGIC;
    uint32_t version = VERSION;
    uint32_t width = 0;
    uint32_t height = 0;
    uint32_t mode = 0;
    uint32_t numTensors = 0;
    uint32_t tensorIds[MAX_TENSORS]{};
    uint32_t tensorDims[MAX_TENSORS][4]{};
    char tensorNames[MAX_TENSORS][NAME_BYTES]{};
    uint64_t modelSize = 0;
    uint64_t binarySize = 0;
};

// The inference worker owns QNN handles. GL accesses the registered buffers only between executions.
class NpuSession {
    QNN_INTERFACE_VER_TYPE qnn{};
    Qnn_BackendHandle_t backend = nullptr;
    Qnn_DeviceHandle_t device = nullptr;
    Qnn_ContextHandle_t context = nullptr;
    Qnn_GraphHandle_t graph = nullptr;
    Qnn_Tensor_t tensors[3]{};
    void* rpc = nullptr;
    void (*release)(void*) = nullptr;
    QnnHtpDevice_PerfInfrastructure_t perf{};
    uint32_t id = 0;
    bool powerActive = false;
    int registered = 0;
    int numOutputs = 1;
    std::vector<char> model;

public:
    void* buffers[3]{};
    size_t sizes[3]{};
    NpuSession() = default;
    NpuSession(const NpuSession&) = delete;
    NpuSession& operator=(const NpuSession&) = delete;

    enum class Mode { CUNNY, HDRTVNET };

    void init(std::vector<char> bytes, uint32_t width = 0, uint32_t height = 0, Mode mode = Mode::CUNNY,
              const std::string& cacheDir = {}) {
        const auto started = std::chrono::steady_clock::now();
        const QnnInterface_t** providers = nullptr;
        uint32_t count = 0;
        check(QnnInterface_getProviders(&providers, &count), "HTP provider");
        check(!count, "missing HTP provider");
        qnn = providers[0]->QNN_INTERFACE_VER_NAME;
        check(qnn.backendCreate(nullptr, nullptr, &backend), "backend");
        check(qnn.deviceCreate(nullptr, nullptr, &device), "device");
        model = std::move(bytes);
        numOutputs = mode == Mode::HDRTVNET ? 2 : 1;
        const std::string cachePath = cacheDir.empty() ? std::string() : cacheFile(cacheDir, width, height, mode);
        bool cached = false;
        if (!cachePath.empty()) cached = loadBinary(cachePath, width, height, mode);
        if (!cached) {
            if (mode == Mode::CUNNY) {
                createCunny(width, height);
            } else {
                createHdrTvNet(width, height);
            }
            if (!cachePath.empty()) saveBinary(cachePath, width, height, mode);
        }
        registerBuffers(width, height, mode);
        configurePower();
        const auto elapsedMs = std::chrono::duration_cast<std::chrono::milliseconds>(
            std::chrono::steady_clock::now() - started).count();
        __android_log_print(
            ANDROID_LOG_INFO, "BiliPaiNpu", "%s %ux%u %s in %lldms",
            mode == Mode::HDRTVNET ? "hdrtvnet" : "cunny", width, height,
            cached ? "context-binary" : "graph-build", static_cast<long long>(elapsedMs));
    }

private:
    std::deque<std::vector<uint32_t>> shapes;
    std::deque<std::string> names;
    std::deque<std::vector<uint32_t>> u32Params;
    std::deque<std::vector<uint16_t>> fp16Params;
    std::deque<std::vector<Qnn_Tensor_t>> tensorBags;
    std::deque<std::vector<Qnn_Param_t>> paramBags;
    void createCunny(uint32_t width, uint32_t height);
    void createHdrTvNet(uint32_t width, uint32_t height);

    static std::string cacheFile(const std::string& dir, uint32_t width, uint32_t height, Mode mode) {
        return dir + "/" + (mode == Mode::HDRTVNET ? "itm_" : "cunny_") +
            std::to_string(width) + "x" + std::to_string(height) + "_v1.qnnbin";
    }

    // 反序列化缓存：失败一律清理并回退到正常建图，绝不让缓存问题影响推理可用性。
    bool loadBinary(const std::string& path, uint32_t width, uint32_t height, Mode mode) {
        if (!qnn.contextCreateFromBinary || !qnn.graphRetrieve) return false;
        std::FILE* file = std::fopen(path.c_str(), "rb");
        if (!file) return false;
        QnnCacheHeader header{};
        const bool headerOk = std::fread(&header, sizeof(header), 1, file) == 1;
        if (!headerOk || header.magic != QnnCacheHeader::MAGIC || header.version != QnnCacheHeader::VERSION ||
            header.width != width || header.height != height ||
            header.mode != static_cast<uint32_t>(mode) ||
            header.numTensors != static_cast<uint32_t>(1 + numOutputs) ||
            header.modelSize != model.size() || header.binarySize == 0) {
            std::fclose(file);
            return false;
        }
        std::vector<char> binary(static_cast<size_t>(header.binarySize));
        const bool binaryOk = std::fread(binary.data(), 1, binary.size(), file) == binary.size();
        std::fclose(file);
        if (!binaryOk) return false;

        Qnn_ContextHandle_t created = nullptr;
        if (qnn.contextCreateFromBinary(backend, device, nullptr, binary.data(), binary.size(),
                                       &created, nullptr) || !created) {
            if (created) qnn.contextFree(created, nullptr);
            std::remove(path.c_str());
            return false;
        }
        context = created;
        const char* graphName = mode == Mode::HDRTVNET ? "hdrtvnet_agcm_le" : "cunny";
        if (qnn.graphRetrieve(context, graphName, &graph) || !graph) {
            qnn.contextFree(context, nullptr);
            context = nullptr;
            graph = nullptr;
            std::remove(path.c_str());
            return false;
        }
        for (uint32_t i = 0; i < header.numTensors; ++i) {
            Qnn_Tensor_t& tensor = tensors[i];
            tensor = QNN_TENSOR_INIT;
            auto& t = tensor.v1;
            t.id = header.tensorIds[i];
            t.name = names.emplace_back(header.tensorNames[i]).c_str();
            t.type = i == 0 ? QNN_TENSOR_TYPE_APP_WRITE : QNN_TENSOR_TYPE_APP_READ;
            t.dataType = QNN_DATATYPE_FLOAT_16;
            t.rank = 4;
            t.dimensions = shapes.emplace_back(std::vector<uint32_t>(
                header.tensorDims[i], header.tensorDims[i] + 4)).data();
            t.memType = QNN_TENSORMEMTYPE_RAW;
            t.clientBuf = {nullptr, 0u};
        }
        return true;
    }

    void saveBinary(const std::string& path, uint32_t width, uint32_t height, Mode mode) {
        if (!qnn.contextGetBinarySize || !qnn.contextGetBinary) return;
        Qnn_ContextBinarySize_t size = 0;
        if (qnn.contextGetBinarySize(context, &size) || size == 0) return;
        std::vector<char> binary(static_cast<size_t>(size));
        Qnn_ContextBinarySize_t written = 0;
        if (qnn.contextGetBinary(context, binary.data(), size, &written) || written == 0) return;

        QnnCacheHeader header{};
        header.width = width;
        header.height = height;
        header.mode = static_cast<uint32_t>(mode);
        header.numTensors = static_cast<uint32_t>(1 + numOutputs);
        header.modelSize = model.size();
        header.binarySize = written;
        for (uint32_t i = 0; i < header.numTensors; ++i) {
            const auto& t = tensors[i].v1;
            header.tensorIds[i] = t.id;
            for (uint32_t d = 0; d < 4; ++d) header.tensorDims[i][d] = t.dimensions[d];
            std::snprintf(header.tensorNames[i], sizeof(header.tensorNames[i]), "%s", t.name ? t.name : "");
        }
        const std::string temp = path + ".tmp";
        std::FILE* file = std::fopen(temp.c_str(), "wb");
        if (!file) return;
        bool ok = std::fwrite(&header, sizeof(header), 1, file) == 1;
        ok = ok && std::fwrite(binary.data(), 1, written, file) == written;
        ok = std::fflush(file) == 0 && ok;
        ok = std::fclose(file) == 0 && ok;
        if (!ok) {
            std::remove(temp.c_str());
            return;
        }
        // 只有完整写完才替换正式缓存，写一半的进程被杀也不会留下坏文件。
        std::remove(path.c_str());
        if (std::rename(temp.c_str(), path.c_str()) != 0) std::remove(temp.c_str());
    }

    void registerBuffers(uint32_t width, uint32_t height, Mode mode) {
        rpc = dlopen("libcdsprpc.so", RTLD_NOW);
        check(!rpc, "CDSP");
        auto alloc = reinterpret_cast<void* (*)(int, unsigned, int)>(dlsym(rpc, "rpcmem_alloc"));
        release = reinterpret_cast<void (*)(void*)>(dlsym(rpc, "rpcmem_free"));
        auto fileDescriptor = reinterpret_cast<int (*)(void*)>(dlsym(rpc, "rpcmem_to_fd"));
        check(!alloc || !release || !fileDescriptor, "RPC memory API");
        const int totalTensors = 1 + numOutputs;
        for (int i = 0; i < totalTensors; ++i) {
            check(tensors[i].version != QNN_TENSOR_VERSION_1, "tensor version");
            auto& tensor = tensors[i].v1;
            auto dims = tensor.dimensions;
            uint32_t expH = height, expW = width, expC = 3;
            Qnn_DataType_t expType = QNN_DATATYPE_FLOAT_16;
            if (mode == Mode::CUNNY) {
                expC = i ? 4 : 1;
            } else if (i == 1) {
                expH = 17; expW = 289; expC = 3;
            } else if (i == 2) {
                expC = 4;
            }
            check(tensor.rank != 4 || dims[0] != 1 || dims[3] != expC ||
                  tensor.dataType != expType || dims[1] != expH || dims[2] != expW, "NHWC layout");
            sizes[i] = dims[1] * dims[2] * dims[3] * 2;
            buffers[i] = alloc(25, 1, sizes[i]);
            check(!buffers[i], "shared allocation");
            Qnn_MemDescriptor_t mem = QNN_MEM_DESCRIPTOR_INIT;
            mem.memShape.numDim = tensor.rank;
            mem.memShape.dimSize = dims;
            mem.dataType = tensor.dataType;
            mem.memType = QNN_MEM_TYPE_ION;
            mem.ionInfo.fd = fileDescriptor(buffers[i]);
            tensor.memType = QNN_TENSORMEMTYPE_MEMHANDLE;
            check(qnn.memRegister(context, &mem, 1, &tensor.memHandle), "register");
            ++registered;
        }
    }

    void configurePower() {
        QnnDevice_Infrastructure_t infrastructure = nullptr;
        check(qnn.deviceGetInfrastructure(&infrastructure), "HTP infrastructure");
        perf = reinterpret_cast<QnnHtpDevice_Infrastructure_t*>(infrastructure)->perfInfra;
        check(perf.createPowerConfigId(0, 0, &id), "power id");
        powerActive = true;
        QnnHtpPerfInfrastructure_PowerConfig_t power{};
        power.option = QNN_HTP_PERF_INFRASTRUCTURE_POWER_CONFIGOPTION_DCVS_V3;
        auto& dcvs = power.dcvsV3Config;
        dcvs.contextId = id;
        dcvs.setDcvsEnable = 1;
        dcvs.dcvsEnable = 0;
        dcvs.powerMode = QNN_HTP_PERF_INFRASTRUCTURE_POWERMODE_PERFORMANCE_MODE;
        dcvs.setBusParams = dcvs.setCoreParams = 1;
        dcvs.busVoltageCornerMin = dcvs.busVoltageCornerTarget = dcvs.busVoltageCornerMax =
            DCVS_VOLTAGE_VCORNER_MAX_VOLTAGE_CORNER;
        dcvs.coreVoltageCornerMin = dcvs.coreVoltageCornerTarget = dcvs.coreVoltageCornerMax =
            DCVS_VOLTAGE_VCORNER_MAX_VOLTAGE_CORNER;
        const QnnHtpPerfInfrastructure_PowerConfig_t* configs[] = {&power, nullptr};
        check(perf.setPowerConfig(id, configs), "HTP performance vote");
    }

public:
    void execute() {
        check(qnn.graphExecute(graph, tensors, 1, tensors + 1, numOutputs, nullptr, nullptr), "execute");
    }

    ~NpuSession() {
        if (powerActive) perf.destroyPowerConfigId(id);
        for (int i = 0; i < registered; i++) qnn.memDeRegister(&tensors[i].v1.memHandle, 1);
        for (auto buffer : buffers) if (buffer) release(buffer);
        if (rpc) dlclose(rpc);
        if (context) qnn.contextFree(context, nullptr);
        if (device) qnn.deviceFree(device);
        if (backend) qnn.backendFree(backend);
    }
};
