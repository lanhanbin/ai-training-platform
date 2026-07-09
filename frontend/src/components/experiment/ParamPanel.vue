<template>
  <div class="param-panel">
    <div class="param-header">
      <h4 class="param-title">{{ title }}</h4>
      <div class="param-actions">
        <el-button size="small" text @click="resetAll">重置</el-button>
        <el-button size="small" text type="primary" @click="savePreset">保存预设</el-button>
      </div>
    </div>

    <div v-if="params.length === 0" class="param-empty">
      <el-empty description="暂无参数配置" :image-size="60" />
    </div>

    <el-collapse v-else v-model="activeGroups">
      <!-- 按 group 分组显示 -->
      <template v-for="group in groupedParams" :key="group.name">
        <el-collapse-item v-if="group.name !== '__default'" :name="group.name">
          <template #title>
            <span class="group-title">{{ group.label || group.name }}</span>
          </template>

          <div v-for="(param, idx) in group.items" :key="idx" class="param-item">
            <div class="param-label">
              <span>{{ param.label }}</span>
              <el-tooltip v-if="param.description" :content="param.description" placement="top">
                <el-icon class="param-help"><QuestionFilled /></el-icon>
              </el-tooltip>
            </div>

            <!-- Range 滑块 -->
            <div v-if="param.type === 'range'" class="param-control">
              <el-slider
                :model-value="modelValue[param.key] ?? param.default"
                :min="param.min ?? 0"
                :max="param.max ?? 100"
                :step="param.step ?? 1"
                :disabled="param.disabled"
                :show-input="param.showInput !== false"
                @update:model-value="(val: any) => updateParam(param.key, val)"
              />
            </div>

            <!-- Select 下拉 -->
            <div v-else-if="param.type === 'select'" class="param-control">
              <el-select
                :model-value="modelValue[param.key] ?? param.default"
                :disabled="param.disabled"
                @update:model-value="(val: any) => updateParam(param.key, val)"
                style="width: 100%"
              >
                <el-option
                  v-for="opt in param.options"
                  :key="opt.value"
                  :label="opt.label"
                  :value="opt.value"
                />
              </el-select>
            </div>

            <!-- Toggle 开关 -->
            <div v-else-if="param.type === 'toggle'" class="param-control">
              <el-switch
                :model-value="modelValue[param.key] ?? param.default ?? false"
                :disabled="param.disabled"
                :active-text="param.activeText"
                :inactive-text="param.inactiveText"
                @update:model-value="(val: any) => updateParam(param.key, val)"
              />
            </div>

            <!-- Input 输入框 -->
            <div v-else-if="param.type === 'input'" class="param-control">
              <el-input
                :model-value="modelValue[param.key] ?? param.default ?? ''"
                :type="param.inputType ?? 'text'"
                :placeholder="param.placeholder"
                :disabled="param.disabled"
                :min="param.min"
                :max="param.max"
                @update:model-value="(val: any) => updateParam(param.key, param.inputType === 'number' ? Number(val) : val)"
              />
            </div>

            <!-- 自定义 slot -->
            <div v-else class="param-control">
              <slot :name="param.key" :param="param" :value="modelValue[param.key]" :update="(v: any) => updateParam(param.key, v)" />
            </div>
          </div>
        </el-collapse-item>
      </template>
    </el-collapse>
  </div>
</template>

<script setup lang="ts">
import { ref, computed, watch } from 'vue'
import { QuestionFilled } from '@element-plus/icons-vue'

// ============ Types ============
export interface ParamDef {
  key: string
  label: string
  type: 'range' | 'select' | 'toggle' | 'input'
  default?: any
  description?: string
  disabled?: boolean
  group?: string

  // range
  min?: number
  max?: number
  step?: number
  showInput?: boolean

  // select
  options?: Array<{ label: string; value: any }>

  // toggle
  activeText?: string
  inactiveText?: string

  // input
  inputType?: string
  placeholder?: string
}

// ============ Props ============
const props = withDefaults(defineProps<{
  title?: string
  params: ParamDef[]
  modelValue: Record<string, any>
  presets?: Array<{ name: string; values: Record<string, any> }>
  collapsed?: boolean
}>(), {
  title: '实验参数',
  params: () => [],
  modelValue: () => ({}),
  presets: () => [],
})

// ============ Emits ============
const emit = defineEmits<{
  'update:modelValue': [values: Record<string, any>]
  change: [key: string, value: any, allValues: Record<string, any>]
  presetApply: [presetName: string]
}>()

// ============ State ============
const activeGroups = ref<string[]>(props.collapsed ? [] : ['__default'])

// ============ Computed ============
interface ParamGroup { name: string; label?: string; items: ParamDef[] }

const groupedParams = computed<ParamGroup[]>(() => {
  const map = new Map<string, ParamDef[]>()
  for (const p of props.params) {
    const g = p.group || '__default'
    if (!map.has(g)) map.set(g, [])
    map.get(g)!.push(p)
  }
  return Array.from(map.entries()).map(([name, items]) => ({
    name,
    label: name === '__default' ? '' : name,
    items,
  }))
})

// ============ Methods ============
function updateParam(key: string, value: any) {
  const newValues = { ...props.modelValue, [key]: value }
  emit('update:modelValue', newValues)
  emit('change', key, value, newValues)
}

function resetAll() {
  const defaults: Record<string, any> = {}
  for (const p of props.params) {
    defaults[p.key] = p.default
  }
  emit('update:modelValue', defaults)
}

function savePreset() {
  // 触发父组件保存预设逻辑
  emit('update:modelValue', { ...props.modelValue })
}
</script>

<style scoped>
.param-panel {
  background: #fff;
  border-radius: 8px;
  overflow: hidden;
}

.param-header {
  display: flex;
  align-items: center;
  justify-content: space-between;
  padding: 12px 16px;
  border-bottom: 1px solid #ebeef5;
}

.param-title {
  margin: 0;
  font-size: 15px;
  font-weight: 600;
  color: #303133;
}

.param-actions {
  display: flex;
  gap: 4px;
}

.param-empty {
  padding: 40px 16px;
}

.param-item {
  padding: 10px 0;
}

.param-item + .param-item {
  border-top: 1px solid #f2f3f5;
}

.param-label {
  display: flex;
  align-items: center;
  gap: 6px;
  margin-bottom: 8px;
  font-size: 13px;
  color: #606266;
  font-weight: 500;
}

.param-help {
  color: #c0c4cc;
  cursor: help;
  font-size: 14px;
}

.param-help:hover {
  color: #409eff;
}

.param-control {
  padding: 0 4px;
}

.group-title {
  font-size: 14px;
  font-weight: 600;
  color: #303133;
}

:deep(.el-collapse-item__header) {
  padding: 0 16px;
  font-size: 14px;
}

:deep(.el-collapse-item__content) {
  padding: 0 20px 8px;
}
</style>
