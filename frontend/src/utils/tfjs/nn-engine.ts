/**
 * P13 游乐场实验 — TensorFlow.js 神经网络引擎
 *
 * 负责：
 * 1. 动态构建 TF.js Sequential 模型
 * 2. 训练循环（支持实时回调）
 * 3. 决策边界网格预测
 * 4. 训练/测试集分割
 */

import * as tf from '@tensorflow/tfjs'

// ================================================================
// 配置类型
// ================================================================
export interface NNConfig {
  inputDim: number           // 输入特征维度
  hiddenLayers: number[]     // 每层神经元数，如 [6, 4]
  activation: 'relu' | 'sigmoid' | 'tanh' | 'linear'
  learningRate: number       // 学习率
  epochs: number             // 训练轮次
  batchSize: number          // 每批大小
  testSplit: number          // 测试集比例
  regularization: number     // L2 正则化系数 (0 = 无)
}

export interface TrainingState {
  epoch: number
  totalEpochs: number
  trainLoss: number
  trainAcc: number
  testLoss: number
  testAcc: number
  isRunning: boolean
  isPaused: boolean
}

export type TrainingCallback = (state: TrainingState) => void

export interface PredictionGrid {
  width: number
  height: number
  xMin: number
  xMax: number
  yMin: number
  yMax: number
  data: Float32Array  // width * height 个预测概率值 [0, 1]
}

// ================================================================
// 神经网络引擎类
// ================================================================
export class NNEngine {
  private model: tf.Sequential | null = null
  private trainX: tf.Tensor2D | null = null
  private trainY: tf.Tensor2D | null = null
  private testX: tf.Tensor2D | null = null
  private testY: tf.Tensor2D | null = null
  private config: NNConfig | null = null
  private abortController: AbortController | null = null

  // ========== 构建模型 ==========
  buildModel(config: NNConfig): void {
    this.dispose()
    this.config = { ...config }

    const model = tf.sequential()

    // Resolve activation name
    const hiddenActivation: 'relu' | 'sigmoid' | 'tanh' | 'linear' =
      config.activation === 'linear' ? 'relu' : config.activation
    const outActivation: 'relu' | 'sigmoid' | 'tanh' | 'linear' =
      config.hiddenLayers.length === 0 && config.activation === 'linear' ? 'linear' : 'sigmoid'

    // 输入层
    if (config.hiddenLayers.length === 0) {
      // 无隐藏层：直接输入→输出
      model.add(
        tf.layers.dense({
          units: 1,
          inputShape: [config.inputDim],
          activation: outActivation,
          kernelRegularizer: config.regularization > 0
            ? tf.regularizers.l2({ l2: config.regularization })
            : undefined,
        })
      )
    } else {
      // 第一个隐藏层
      model.add(
        tf.layers.dense({
          units: config.hiddenLayers[0],
          inputShape: [config.inputDim],
          activation: hiddenActivation,
          kernelRegularizer: config.regularization > 0
            ? tf.regularizers.l2({ l2: config.regularization })
            : undefined,
        })
      )

      // 后续隐藏层
      for (let i = 1; i < config.hiddenLayers.length; i++) {
        model.add(
          tf.layers.dense({
            units: config.hiddenLayers[i],
            activation: hiddenActivation,
            kernelRegularizer: config.regularization > 0
              ? tf.regularizers.l2({ l2: config.regularization })
              : undefined,
          })
        )
      }

      // 输出层（二分类用 sigmoid）
      model.add(
        tf.layers.dense({
          units: 1,
          activation: 'sigmoid',
        })
      )
    }

    // 编译模型
    const optimizer = tf.train.adam(config.learningRate)
    model.compile({
      optimizer,
      loss: 'binaryCrossentropy',
      metrics: ['accuracy'],
    })

    this.model = model
  }

  // ========== 加载数据 ==========
  loadData(
    trainFeatures: number[][],
    trainLabels: number[],
    testFeatures: number[][],
    testLabels: number[],
  ): void {
    this.trainX?.dispose()
    this.trainY?.dispose()
    this.testX?.dispose()
    this.testY?.dispose()

    this.trainX = tf.tensor2d(trainFeatures)
    this.trainY = tf.tensor2d(trainLabels.map(l => [l]))
    this.testX = tf.tensor2d(testFeatures)
    this.testY = tf.tensor2d(testLabels.map(l => [l]))
  }

  // ========== 训练 ==========
  async train(
    epochs: number,
    batchSize: number,
    onEpochEnd?: TrainingCallback,
  ): Promise<void> {
    if (!this.model || !this.trainX || !this.trainY) {
      throw new Error('模型或数据未初始化')
    }

    this.abortController = new AbortController()

    // 逐 epoch 训练以获得实时反馈
    for (let e = 1; e <= epochs; e++) {
      if (this.abortController.signal.aborted) break

      // 训练一个 epoch
      const history = await this.model.fit(this.trainX, this.trainY, {
        epochs: 1,
        batchSize,
        shuffle: true,
        verbose: 0,
        callbacks: {
          // 如果检测到暂停信号，提前终止 fit
          onTrainBegin: async () => {
            if (this.abortController?.signal.aborted) {
              this.model!.stopTraining = true
            }
          },
        },
      })

      const trainLoss = history.history.loss[0] as number
      const trainAcc = (history.history.acc?.[0] ?? 0) as number

      // 评估测试集
      let testLoss = 0, testAcc = 0
      if (this.testX && this.testY) {
        const evalResult = this.model.evaluate(this.testX, this.testY, { verbose: 0 }) as tf.Scalar[]
        testLoss = (await evalResult[0].data())[0]
        testAcc = (await evalResult[1].data())[0]
        evalResult.forEach(t => t.dispose())
      }

      onEpochEnd?.({
        epoch: e,
        totalEpochs: epochs,
        trainLoss,
        trainAcc,
        testLoss,
        testAcc,
        isRunning: true,
        isPaused: false,
      })

      // 让出主线程给渲染
      await tf.nextFrame()
    }
  }

  // ========== 暂停 ==========
  pause(): void {
    this.abortController?.abort()
  }

  // ========== 预测决策边界网格 ==========
  async predictGrid(
    xMin: number,
    xMax: number,
    yMin: number,
    yMax: number,
    width: number,
    height: number,
    features: { key: string; enabled: boolean }[],
  ): Promise<PredictionGrid> {
    if (!this.model) throw new Error('模型未初始化')

    const enabled = features.filter(f => f.enabled)
    const dim = enabled.length
    const inputs: number[] = []

    for (let row = 0; row < height; row++) {
      const y = yMin + ((yMax - yMin) * row) / (height - 1)
      for (let col = 0; col < width; col++) {
        const x = xMin + ((xMax - xMin) * col) / (width - 1)
        const pointVec: number[] = []

        for (const f of enabled) {
          switch (f.key) {
            case 'x1': pointVec.push(x); break
            case 'x2': pointVec.push(y); break
            case 'x1_sq': pointVec.push(x * x); break
            case 'x2_sq': pointVec.push(y * y); break
            case 'x1x2': pointVec.push(x * y); break
            case 'sin_x1': pointVec.push(Math.sin(x)); break
          }
        }

        // 归一化（简单除以 6，因为数据范围 [-6, 6]）
        for (let i = 0; i < pointVec.length; i++) {
          if (enabled[i].key !== 'sin_x1') {
            pointVec[i] = pointVec[i] / 6
          }
        }

        inputs.push(...pointVec)
      }
    }

    const tensor = tf.tensor2d(inputs, [width * height, dim])
    const predictions = this.model.predict(tensor) as tf.Tensor2D
    const data = await predictions.data()

    const result: PredictionGrid = {
      width,
      height,
      xMin,
      xMax,
      yMin,
      yMax,
      data: new Float32Array(data),
    }

    tensor.dispose()
    predictions.dispose()
    return result
  }

  // ========== 预测单个点 ==========
  predict(featureVec: number[]): number {
    if (!this.model) return 0.5
    const tensor = tf.tensor2d([featureVec])
    const result = this.model.predict(tensor) as tf.Tensor2D
    const value = result.dataSync()[0]
    tensor.dispose()
    result.dispose()
    return value
  }

  // ========== 获取网络权重（用于结构可视化） ==========
  getWeights(): Array<{ layer: number; weights: Float32Array; shape: [number, number] }> {
    if (!this.model) return []
    const result: Array<{ layer: number; weights: Float32Array; shape: [number, number] }> = []
    const layers = this.model.layers

    // 每层 Dense 层的权重
    for (let i = 0; i < layers.length; i++) {
      const w = layers[i].getWeights()
      if (w.length > 0) {
        const kernel = w[0]
        const shape = kernel.shape as [number, number]
        result.push({
          layer: i,
          weights: new Float32Array(kernel.dataSync()),
          shape,
        })
      }
      w.forEach(t => t.dispose())
    }

    return result
  }

  // ========== 销毁资源 ==========
  dispose(): void {
    this.abortController?.abort()
    this.model?.dispose()
    this.model = null
    this.trainX?.dispose()
    this.trainX = null
    this.trainY?.dispose()
    this.trainY = null
    this.testX?.dispose()
    this.testX = null
    this.testY?.dispose()
    this.testY = null
  }

  // ========== 默认配置 ==========
  static defaultConfig(): NNConfig {
    return {
      inputDim: 2,
      hiddenLayers: [],
      activation: 'tanh',
      learningRate: 0.03,
      epochs: 300,
      batchSize: 32,
      testSplit: 0.2,
      regularization: 0,
    }
  }

  // ========== 激活函数选项 ==========
  static ACTIVATIONS = [
    { label: 'ReLU', value: 'relu', desc: '简单高效，最常用' },
    { label: 'Sigmoid', value: 'sigmoid', desc: '输出 0~1 概率' },
    { label: 'Tanh', value: 'tanh', desc: '输出 -1~1，居中' },
    { label: '线性', value: 'linear', desc: '无变换，适合回归' },
  ] as const
}
