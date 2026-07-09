<template>
  <div class="deploy-wizard">
    <el-steps :active="step" align-center style="margin-bottom:32px">
      <el-step title="选择模型" description="选择要部署的模型" />
      <el-step title="GPU 配置" description="分配 GPU 资源" />
      <el-step title="参数设置" description="推理参数配置" />
      <el-step title="确认部署" description="review & launch" />
    </el-steps>

    <!-- Step 1: 选择模型 -->
    <el-card v-if="step === 0">
      <el-form label-width="120px">
        <el-form-item label="模型来源">
          <el-radio-group v-model="deploy.source">
            <el-radio label="hub">模型 Hub</el-radio>
            <el-radio label="upload">本地上传</el-radio>
            <el-radio label="registry">私有镜像仓库</el-radio>
          </el-radio-group>
        </el-form-item>
        <el-form-item v-if="deploy.source === 'hub'" label="模型名称">
          <el-select v-model="deploy.modelName" placeholder="搜索模型..." filterable style="width:400px">
            <el-option label="Qwen2.5-7B-Instruct" value="Qwen/Qwen2.5-7B-Instruct" />
            <el-option label="Qwen2.5-72B-Instruct" value="Qwen/Qwen2.5-72B-Instruct" />
            <el-option label="DeepSeek-V3" value="deepseek-ai/DeepSeek-V3" />
            <el-option label="ChatGLM3-6B" value="THUDM/chatglm3-6b" />
            <el-option label="Yi-1.5-34B" value="01-ai/Yi-1.5-34B" />
            <el-option label="Llama-3.1-8B" value="meta-llama/Llama-3.1-8B" />
          </el-select>
        </el-form-item>
        <el-form-item v-if="deploy.source === 'upload'" label="模型路径">
          <el-input v-model="deploy.modelPath" placeholder="/models/custom-model/" style="width:400px" />
        </el-form-item>
        <el-form-item v-if="deploy.source === 'registry'" label="镜像地址">
          <el-input v-model="deploy.imageUrl" placeholder="registry.example.com/model:v1.0" style="width:400px" />
        </el-form-item>
        <el-form-item label="部署名称">
          <el-input v-model="deploy.deployName" placeholder="自动生成" style="width:300px" />
        </el-form-item>
      </el-form>
    </el-card>

    <!-- Step 2: GPU 配置 -->
    <el-card v-if="step === 1">
      <el-form label-width="120px">
        <el-form-item label="GPU 厂商">
          <el-select v-model="deploy.gpuVendor" style="width:200px">
            <el-option label="NVIDIA (CUDA)" value="NVIDIA" />
            <el-option label="华为昇腾 (CANN)" value="ASCEND" />
            <el-option label="壁仞 (SUPA)" value="BIREN" />
            <el-option label="寒武纪 (Neuware)" value="CAMBRICON" />
          </el-select>
        </el-form-item>
        <el-form-item label="GPU 数量">
          <el-input-number v-model="deploy.gpuCount" :min="1" :max="8" />
        </el-form-item>
        <el-form-item label="节点选择">
          <el-select v-model="deploy.nodeId" placeholder="自动分配 (可选)" clearable style="width:300px">
            <el-option label="gpu-node-01 (A100×8)" :value="1" />
            <el-option label="gpu-node-02 (A100×8)" :value="2" />
            <el-option label="ascend-node-01 (910B×8)" :value="3" />
          </el-select>
        </el-form-item>
        <el-form-item label="显存限制(GB)">
          <el-input-number v-model="deploy.memoryGb" :min="8" :max="320" :step="8" />
        </el-form-item>
      </el-form>
    </el-card>

    <!-- Step 3: 参数设置 -->
    <el-card v-if="step === 2">
      <el-form label-width="140px">
        <el-form-item label="最大序列长度">
          <el-input-number v-model="deploy.maxSeqLen" :min="1024" :max="32768" :step="1024" />
        </el-form-item>
        <el-form-item label="最大并发请求">
          <el-input-number v-model="deploy.maxConcurrency" :min="1" :max="256" />
        </el-form-item>
        <el-form-item label="Tensor Parallel">
          <el-input-number v-model="deploy.tensorParallel" :min="1" :max="8" />
          <span class="hint">张量并行度，通常等于 GPU 数量</span>
        </el-form-item>
        <el-form-item label="量化方式">
          <el-select v-model="deploy.quantization" style="width:200px">
            <el-option label="无量化 (FP16)" value="none" />
            <el-option label="AWQ 4-bit" value="awq" />
            <el-option label="GPTQ 4-bit" value="gptq" />
            <el-option label="FP8" value="fp8" />
          </el-select>
        </el-form-item>
        <el-form-item label="Trust Remote Code">
          <el-switch v-model="deploy.trustRemoteCode" />
        </el-form-item>
        <el-form-item label="环境变量">
          <el-input v-model="deploy.envVars" type="textarea" :rows="3" placeholder="KEY1=value1&#10;KEY2=value2" />
        </el-form-item>
      </el-form>
    </el-card>

    <!-- Step 4: 确认 -->
    <el-card v-if="step === 3">
      <el-descriptions :column="2" border>
        <el-descriptions-item label="模型">{{ deploy.modelName || deploy.modelPath || deploy.imageUrl }}</el-descriptions-item>
        <el-descriptions-item label="部署名">{{ deploy.deployName || '(自动)' }}</el-descriptions-item>
        <el-descriptions-item label="GPU">{{ deploy.gpuVendor }} ×{{ deploy.gpuCount }}</el-descriptions-item>
        <el-descriptions-item label="显存">{{ deploy.memoryGb }} GB</el-descriptions-item>
        <el-descriptions-item label="最大长度">{{ deploy.maxSeqLen }}</el-descriptions-item>
        <el-descriptions-item label="并发">{{ deploy.maxConcurrency }}</el-descriptions-item>
        <el-descriptions-item label="并行度">{{ deploy.tensorParallel }}</el-descriptions-item>
        <el-descriptions-item label="量化">{{ deploy.quantization === 'none' ? 'FP16' : deploy.quantization.toUpperCase() }}</el-descriptions-item>
        <el-descriptions-item label="来源">{{ deploy.source === 'hub' ? '模型Hub' : deploy.source === 'upload' ? '本地上传' : '镜像仓库' }}</el-descriptions-item>
        <el-descriptions-item label="节点">{{ deploy.nodeId ? `节点 #${deploy.nodeId}` : '自动分配' }}</el-descriptions-item>
      </el-descriptions>
    </el-card>

    <div style="margin-top:24px;display:flex;justify-content:center;gap:12px">
      <el-button v-if="step > 0" @click="step--">上一步</el-button>
      <el-button v-if="step < 3" type="primary" @click="step++">下一步</el-button>
      <el-button v-if="step === 3" type="primary" @click="submitDeploy">确认部署</el-button>
    </div>
  </div>
</template>

<script setup lang="ts">
import { reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'

const step = ref(0)

const deploy = reactive({
  source: 'hub',
  modelName: '',
  modelPath: '',
  imageUrl: '',
  deployName: '',
  gpuVendor: 'NVIDIA',
  gpuCount: 1,
  nodeId: undefined as number | undefined,
  memoryGb: 16,
  maxSeqLen: 4096,
  maxConcurrency: 4,
  tensorParallel: 1,
  quantization: 'none',
  trustRemoteCode: false,
  envVars: '',
})

function submitDeploy() {
  ElMessage.success('部署任务已提交，请在 GPU 资源池查看部署进度')
  // 重置
  step.value = 0
}
</script>

<style scoped>
.deploy-wizard { padding: 20px; }
.hint { font-size: 12px; color: #909399; margin-left: 8px; }
</style>
