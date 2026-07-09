/**
 * P13 游乐场实验 — 4种预置数据集生成器
 *
 * 每种数据集生成 500 个点，标签 0/1（蓝/橙）
 * 数据范围：x, y ∈ [-6, 6]，可视化时映射到 Canvas
 */

export interface DataPoint {
  x: number
  y: number
  label: number // 0 = 蓝色, 1 = 橙色
}

export interface DatasetInfo {
  id: string
  name: string
  description: string
  generate: () => DataPoint[]
}

// ---- Helper: 生成随机种子可复现数据 ----
function seededRandom(seed: number): () => number {
  let s = seed
  return () => {
    s = (s * 16807) % 2147483647
    return (s - 1) / 2147483646
  }
}

// Generate evenly-spaced radial pairs for better distribution
function range(start: number, end: number, steps: number): number[] {
  const arr: number[] = []
  for (let i = 0; i < steps; i++) {
    arr.push(start + ((end - start) * i) / (steps - 1))
  }
  return arr
}

// ================================================================
// 数据集 1: 二分类 —— 两个半圆形分布
// ================================================================
function generateBinary(): DataPoint[] {
  const points: DataPoint[] = []
  const rng = seededRandom(42)
  const count = 500

  for (let i = 0; i < count; i++) {
    const angle = rng() * Math.PI
    const radius = 3.5 + rng() * 1.0
    if (i < count / 2) {
      // 蓝色: 上半圆
      points.push({
        x: Math.cos(angle) * radius + 0.3,
        y: Math.sin(angle) * radius + 1.0,
        label: 0,
      })
    } else {
      // 橙色: 下半圆
      points.push({
        x: -Math.cos(angle) * radius - 0.3,
        y: -Math.sin(angle) * radius - 1.0,
        label: 1,
      })
    }
  }

  // Shuffle
  for (let i = points.length - 1; i > 0; i--) {
    const j = Math.floor(rng() * (i + 1))
    ;[points[i], points[j]] = [points[j], points[i]]
  }

  return points
}

// ================================================================
// 数据集 2: 同心圆 —— 内圈+外圈
// ================================================================
function generateCircle(): DataPoint[] {
  const points: DataPoint[] = []
  const rng = seededRandom(137)
  const count = 500

  for (let i = 0; i < count; i++) {
    const angle = rng() * 2 * Math.PI
    if (i < count / 2) {
      // 蓝色: 内圈 (r ~ 2.0)
      const r = 2.0 + rng() * 0.6
      points.push({
        x: Math.cos(angle) * r,
        y: Math.sin(angle) * r,
        label: 0,
      })
    } else {
      // 橙色: 外圈 (r ~ 4.5)
      const r = 4.5 + rng() * 0.6
      points.push({
        x: Math.cos(angle) * r,
        y: Math.sin(angle) * r,
        label: 1,
      })
    }
  }

  for (let i = points.length - 1; i > 0; i--) {
    const j = Math.floor(rng() * (i + 1))
    ;[points[i], points[j]] = [points[j], points[i]]
  }
  return points
}

// ================================================================
// 数据集 3: 螺旋形 —— 两条螺旋线交错
// ================================================================
function generateSpiral(): DataPoint[] {
  const points: DataPoint[] = []
  const count = 500

  for (let i = 0; i < count / 2; i++) {
    const t = (i / (count / 2)) * Math.PI * 3 // 1.5 turns
    const r = 1.5 + t * 1.0
    const noise = 0.15

    // 蓝色螺旋
    points.push({
      x: Math.cos(t) * r + (Math.random() - 0.5) * noise,
      y: Math.sin(t) * r + (Math.random() - 0.5) * noise,
      label: 0,
    })

    // 橙色螺旋 (偏移 π)
    points.push({
      x: -Math.cos(t) * r + (Math.random() - 0.5) * noise,
      y: -Math.sin(t) * r + (Math.random() - 0.5) * noise,
      label: 1,
    })
  }

  return points
}

// ================================================================
// 数据集 4: 异或 (XOR) —— 四象限分布
// ================================================================
function generateXor(): DataPoint[] {
  const points: DataPoint[] = []
  const rng = seededRandom(271)
  const count = 500
  const spread = 0.8

  for (let i = 0; i < count; i++) {
    const quadrant = i % 4
    let cx: number, cy: number, label: number

    switch (quadrant) {
      case 0:
        cx = 3; cy = 3; label = 0; break   // 右上 = 蓝色
      case 1:
        cx = -3; cy = -3; label = 0; break  // 左下 = 蓝色
      case 2:
        cx = 3; cy = -3; label = 1; break   // 右下 = 橙色
      case 3:
        cx = -3; cy = 3; label = 1; break   // 左上 = 橙色
      default:
        cx = 0; cy = 0; label = 0
    }

    points.push({
      x: cx + (rng() - 0.5) * spread * 2,
      y: cy + (rng() - 0.5) * spread * 2,
      label,
    })
  }

  for (let i = points.length - 1; i > 0; i--) {
    const j = Math.floor(rng() * (i + 1))
    ;[points[i], points[j]] = [points[j], points[i]]
  }
  return points
}

// ================================================================
// 数据集注册表
// ================================================================
export const DATASETS: DatasetInfo[] = [
  { id: 'binary', name: '二分类', description: '两个半圆形分布 — 线性不可分', generate: generateBinary },
  { id: 'circle', name: '同心圆', description: '内圈（蓝）+ 外圈（橙）— 需要非线性分类', generate: generateCircle },
  { id: 'spiral', name: '螺旋形', description: '两条交错螺旋线 — 最难分类', generate: generateSpiral },
  { id: 'xor', name: '异或(XOR)', description: '对角线分布 — 经典非线性问题', generate: generateXor },
]

// ================================================================
// 特征工程: 从原始 (x, y) 生成派生特征
// ================================================================
export interface FeatureSet {
  key: string
  label: string
  enabled: boolean
}

export const ALL_FEATURES: FeatureSet[] = [
  { key: 'x1', label: 'X₁', enabled: true },
  { key: 'x2', label: 'X₂', enabled: true },
  { key: 'x1_sq', label: 'X₁²', enabled: false },
  { key: 'x2_sq', label: 'X₂²', enabled: false },
  { key: 'x1x2', label: 'X₁·X₂', enabled: false },
  { key: 'sin_x1', label: 'sin(X₁)', enabled: false },
]

/**
 * 根据数据点和启用的特征，构建输入特征向量
 */
export function extractFeatures(point: DataPoint, features: FeatureSet[]): number[] {
  const enabled = features.filter(f => f.enabled)
  const vec: number[] = []
  for (const f of enabled) {
    switch (f.key) {
      case 'x1': vec.push(point.x); break
      case 'x2': vec.push(point.y); break
      case 'x1_sq': vec.push(point.x * point.x); break
      case 'x2_sq': vec.push(point.y * point.y); break
      case 'x1x2': vec.push(point.x * point.y); break
      case 'sin_x1': vec.push(Math.sin(point.x)); break
    }
  }
  return vec
}

/**
 * 数据归一化：将所有特征缩放到 [-1, 1] 范围
 */
export function normalizeFeatures(
  data: DataPoint[],
  features: FeatureSet[],
): { normalized: number[][]; labels: number[]; scale: number[]; offset: number[] } {
  const enabled = features.filter(f => f.enabled)
  const dim = enabled.length
  const raw: number[][] = data.map(p => extractFeatures(p, features))
  const labels = data.map(p => p.label)

  // 计算每个特征的最大绝对值
  const maxAbs: number[] = new Array(dim).fill(0)
  for (const vec of raw) {
    for (let i = 0; i < dim; i++) {
      maxAbs[i] = Math.max(maxAbs[i], Math.abs(vec[i]))
    }
  }

  // 归一化
  const scale: number[] = []
  const offset: number[] = []
  const normalized: number[][] = raw.map(vec => {
    return vec.map((v, i) => {
      // Don't normalize sin features (already in [-1,1])
      const fkey = enabled[i].key
      if (fkey === 'sin_x1') {
        scale[i] = 1
        offset[i] = 0
        return v
      }
      const m = maxAbs[i] || 1
      scale[i] = 1 / m
      offset[i] = 0
      return v / m
    })
  })

  return { normalized, labels, scale, offset }
}
