/**
 * P13 游乐场实验 — 决策边界 Canvas 渲染器
 *
 * 在 Canvas 上渲染：
 * 1. 决策边界背景（蓝→橙 渐变色）
 * 2. 数据点（蓝色圆/橙色三角）
 * 3. 坐标轴和网格线
 */

import type { PredictionGrid } from './nn-engine'
import type { DataPoint } from './datasets'

export interface RenderConfig {
  xMin: number
  xMax: number
  yMin: number
  yMax: number
  gridResolution?: number // 网格采样分辨率，默认 2（每2px采样一次）
  pointRadius?: number
  showGrid?: boolean
  showAxes?: boolean
}

const DEFAULT_CONFIG: RenderConfig = {
  xMin: -6,
  xMax: 6,
  yMin: -6,
  yMax: 6,
  gridResolution: 3,
  pointRadius: 4,
  showGrid: true,
  showAxes: true,
}

/**
 * 渲染决策边界 + 数据点到 Canvas
 */
export function renderDecisionBoundary(
  ctx: CanvasRenderingContext2D,
  canvas: HTMLCanvasElement,
  grid: PredictionGrid | null,
  dataPoints: DataPoint[],
  config: Partial<RenderConfig> = {},
): void {
  const cfg = { ...DEFAULT_CONFIG, ...config }
  const { width, height } = canvas

  ctx.clearRect(0, 0, width, height)

  // 坐标映射函数
  const toCanvasX = (x: number) => ((x - cfg.xMin) / (cfg.xMax - cfg.xMin)) * width
  const toCanvasY = (y: number) => ((cfg.yMax - y) / (cfg.yMax - cfg.yMin)) * height

  // ====== 1. 绘制决策边界背景 ======
  if (grid) {
    const imageData = ctx.createImageData(width, height)
    const step = cfg.gridResolution || 2

    for (let cy = 0; cy < height; cy += step) {
      for (let cx = 0; cx < width; cx += step) {
        // 从 Canvas 坐标 → 网格坐标
        const gx = Math.floor((cx / width) * grid.width)
        const gy = Math.floor((cy / height) * grid.height)
        const idx = gy * grid.width + gx
        const prob = grid.data[idx] ?? 0.5

        // 蓝 (0) → 橙 (1) 插值
        const r = Math.round(30 + prob * 220)
        const g = Math.round(100 + (1 - prob) * 100)
        const b = Math.round(220 - prob * 220)
        const alpha = 200

        // 填充 step×step 块
        for (let dy = 0; dy < step && cy + dy < height; dy++) {
          for (let dx = 0; dx < step && cx + dx < width; dx++) {
            const pi = ((cy + dy) * width + (cx + dx)) * 4
            imageData.data[pi] = r
            imageData.data[pi + 1] = g
            imageData.data[pi + 2] = b
            imageData.data[pi + 3] = alpha
          }
        }
      }
    }

    ctx.putImageData(imageData, 0, 0)
  }

  // ====== 2. 绘制网格线 ======
  if (cfg.showGrid) {
    ctx.strokeStyle = 'rgba(180, 190, 210, 0.2)'
    ctx.lineWidth = 0.5
    for (let i = cfg.xMin; i <= cfg.xMax; i++) {
      ctx.beginPath()
      ctx.moveTo(toCanvasX(i), 0)
      ctx.lineTo(toCanvasX(i), height)
      ctx.stroke()
    }
    for (let i = cfg.yMin; i <= cfg.yMax; i++) {
      ctx.beginPath()
      ctx.moveTo(0, toCanvasY(i))
      ctx.lineTo(width, toCanvasY(i))
      ctx.stroke()
    }
  }

  // ====== 3. 绘制坐标轴 ======
  if (cfg.showAxes) {
    ctx.strokeStyle = 'rgba(60, 60, 60, 0.5)'
    ctx.lineWidth = 1
    const cx = toCanvasX(0)
    const cy = toCanvasY(0)

    // X 轴
    ctx.beginPath()
    ctx.moveTo(0, cy)
    ctx.lineTo(width, cy)
    ctx.stroke()

    // Y 轴
    ctx.beginPath()
    ctx.moveTo(cx, 0)
    ctx.lineTo(cx, height)
    ctx.stroke()

    // 刻度标签
    ctx.fillStyle = '#909399'
    ctx.font = '10px sans-serif'
    ctx.textAlign = 'center'
    for (let i = cfg.xMin; i <= cfg.xMax; i++) {
      if (i === 0) continue
      ctx.fillText(String(i), toCanvasX(i), cy + 14)
    }
    ctx.textAlign = 'right'
    for (let i = cfg.yMin; i <= cfg.yMax; i++) {
      if (i === 0) continue
      ctx.fillText(String(i), cx - 6, toCanvasY(i) + 4)
    }
  }

  // ====== 4. 绘制数据点 ======
  const pr = cfg.pointRadius || 4

  for (const point of dataPoints) {
    const px = toCanvasX(point.x)
    const py = toCanvasY(point.y)

    // 裁剪到画布内
    if (px < -10 || px > width + 10 || py < -10 || py > height + 10) continue

    ctx.beginPath()
    ctx.arc(px, py, pr, 0, Math.PI * 2)

    if (point.label === 0) {
      // 蓝色圆点
      ctx.fillStyle = 'rgba(30, 100, 240, 0.7)'
      ctx.fill()
      ctx.strokeStyle = 'rgba(30, 100, 240, 0.3)'
      ctx.lineWidth = 1
      ctx.stroke()
    } else {
      // 橙色三角
      const s = pr * 1.3
      ctx.moveTo(px, py - s)
      ctx.lineTo(px - s * 0.87, py + s * 0.5)
      ctx.lineTo(px + s * 0.87, py + s * 0.5)
      ctx.closePath()
      ctx.fillStyle = 'rgba(240, 130, 30, 0.7)'
      ctx.fill()
      ctx.strokeStyle = 'rgba(240, 130, 30, 0.3)'
      ctx.lineWidth = 1
      ctx.stroke()
    }
  }
}

/**
 * 绘制网络结构可视化 SVG
 */
export function renderNetworkSVG(
  inputCount: number,
  hiddenLayers: number[],
  outputCount: number,
  weights: Array<{ layer: number; weights: Float32Array; shape: [number, number] }>,
): string {
  const nodeRadius = 14
  const layerGap = 120
  const nodeGap = 50
  const padX = 30
  const padY = 30

  const layerSizes = [inputCount, ...hiddenLayers, outputCount]
  const maxNodes = Math.max(...layerSizes, 1)

  const width = padX * 2 + layerGap * (layerSizes.length - 1)
  const height = padY * 2 + nodeGap * (maxNodes - 1)

  const getNodeY = (layerIdx: number, nodeIdx: number) => {
    const size = layerSizes[layerIdx]
    const startY = padY + (maxNodes - size) * nodeGap / 2
    return startY + nodeIdx * nodeGap
  }

  let svg = `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${width} ${height}" style="background:#fafbfc;border-radius:8px;">`

  // 连线 (weights)
  for (let li = 0; li < layerSizes.length - 1; li++) {
    const x1 = padX + li * layerGap
    const x2 = padX + (li + 1) * layerGap
    const weightData = weights[li]

    for (let from = 0; from < layerSizes[li]; from++) {
      for (let to = 0; to < layerSizes[li + 1]; to++) {
        const y1 = getNodeY(li, from)
        const y2 = getNodeY(li + 1, to)

        // 获取权重值
        let wVal = 0
        if (weightData && weightData.shape[0] === layerSizes[li + 1] && weightData.shape[1] === layerSizes[li]) {
          wVal = weightData.weights[from * layerSizes[li + 1] + to] ?? 0
        }

        const color = wVal > 0 ? `rgba(64,158,255,${Math.min(0.8, Math.abs(wVal) * 2)})`
          : `rgba(245,108,108,${Math.min(0.5, Math.abs(wVal) * 2)})`
        const thickness = Math.max(0.5, Math.abs(wVal) * 3)

        svg += `<line x1="${x1}" y1="${y1}" x2="${x2}" y2="${y2}" stroke="${color}" stroke-width="${thickness}" opacity="0.4"/>`
      }
    }
  }

  // 节点
  for (let li = 0; li < layerSizes.length; li++) {
    const cx = padX + li * layerGap

    for (let ni = 0; ni < layerSizes[li]; ni++) {
      const cy = getNodeY(li, ni)

      if (li === 0) {
        // 输入层: 绿色
        svg += `<circle cx="${cx}" cy="${cy}" r="${nodeRadius}" fill="#67c23a" stroke="#5daf34" stroke-width="2"/>`
      } else if (li === layerSizes.length - 1) {
        // 输出层: 橙色
        svg += `<circle cx="${cx}" cy="${cy}" r="${nodeRadius}" fill="#e6a23c" stroke="#d4922a" stroke-width="2"/>`
      } else {
        // 隐藏层: 蓝色
        svg += `<circle cx="${cx}" cy="${cy}" r="${nodeRadius}" fill="#409eff" stroke="#3a8ee6" stroke-width="2"/>`
      }
    }
  }

  // 层标签
  const labels = ['输入层', ...hiddenLayers.map((n, i) => `隐藏层${i + 1}\n${n}个神经元`), '输出层\n2 分类']
  for (let li = 0; li < labels.length; li++) {
    const cx = padX + li * layerGap
    svg += `<text x="${cx}" y="${height - 6}" text-anchor="middle" font-size="10" fill="#909399">${labels[li].replace('\n', ' ')}</text>`
  }

  svg += '</svg>'
  return svg
}
