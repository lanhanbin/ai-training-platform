-- ============================================================
-- V9: 课程模板种子数据
-- 预置 6 个代表性实训课程（对应 6 个代表项目需求设计）
-- ============================================================

-- 1) Python 与 AI 基础通识（入门）
INSERT INTO courses (id, title, description, cover_url, creator_id, course_type, ai_x_direction, difficulty, total_hours, theory_hours, lab_hours, status, version, tags)
VALUES (1,
  'Python 与 AI 基础通识',
  '面向零基础学生的 AI 入门课程，涵盖 Python 编程基础、数据处理与可视化、机器学习初步概念。通过大量动手实验帮助学生建立 AI 思维。',
  '/static/covers/ai-basics.png',
  'u-teacher-001', 'PUBLIC', '通用', 'BEGINNER',
  24, 8, 16, 'PUBLISHED', 1,
  '["Python","AI入门","通识","零基础"]'::jsonb);

-- 章节
INSERT INTO chapters (id, course_id, title, description, sort_order, theory_hours, lab_hours) VALUES
(11, 1, '第1章 Python 快速入门', '变量、数据类型、控制流、函数基础', 1, 2, 2),
(12, 1, '第2章 数据处理与可视化', 'NumPy、Pandas 基础操作，Matplotlib 数据可视化', 2, 2, 4),
(13, 1, '第3章 走进机器学习', '机器学习分类、监督学习入门、线性回归实战', 3, 2, 4),
(14, 1, '第4章 AI 应用初探', '图像识别体验、文字生成体验、AI 伦理讨论', 4, 2, 6);

-- 节
INSERT INTO sections (id, chapter_id, title, description, section_type, sort_order, estimated_minutes) VALUES
(111, 11, 'Python 环境搭建与 Hello World', '安装 Python、IDE 配置、第一个程序', 'LAB', 1, 45),
(112, 11, '变量与基本数据类型', '整型、浮点、字符串、列表、字典', 'THEORY', 2, 30),
(113, 11, '条件判断与循环', 'if/elif/else、for、while', 'LAB', 3, 45),
(114, 11, '函数的定义与调用', 'def、参数、返回值、作用域', 'THEORY', 4, 30),
(121, 12, 'NumPy 数组操作基础', '创建数组、索引切片、广播机制', 'LAB', 1, 45),
(122, 12, 'Pandas 数据读取与清洗', '读取CSV/Excel、缺失值处理、数据筛选', 'LAB', 2, 60),
(123, 12, 'Matplotlib 数据可视化入门', '折线图、柱状图、散点图绘制', 'LAB', 3, 60),
(131, 13, '什么是机器学习', '监督学习、无监督学习、强化学习概念', 'THEORY', 1, 45),
(132, 13, '线性回归原理与实践', '损失函数、梯度下降、scikit-learn 实战', 'LAB', 2, 60),
(133, 13, '模型评估与过拟合', '训练集/测试集划分、交叉验证、正则化', 'LAB', 3, 45),
(141, 14, '图像分类体验：识别手写数字', 'MNIST 数据集，体验已训练模型推理', 'LAB', 1, 60),
(142, 14, '文本生成初体验', '使用预训练语言模型生成文本', 'LAB', 2, 60),
(143, 14, 'AI 伦理与社会责任', '算法偏见、隐私保护、AI 治理', 'THEORY', 3, 45);

-- 知识点
INSERT INTO knowledge_points (id, section_id, title, content_type, content_text, sort_order, required) VALUES
(1111, 111, 'Python 安装指南', 'DOCUMENT', '## Python 安装步骤\n\n1. 访问 python.org 下载 Python 3.10+\n2. 勾选 "Add Python to PATH"\n3. 命令行输入 `python --version` 验证\n\n## IDE 推荐\n- VS Code（轻量，推荐）\n- PyCharm Community（功能全面）', 1, true),
(1112, 111, '第一个程序：Hello World', 'INTERACTIVE', '```python\nprint("Hello, AI World!")\n\n# 试试修改引号里的文字\nprint("你好，人工智能！")\n```', 2, true),
(1121, 112, 'Python 数据类型速查', 'DOCUMENT', '| 类型 | 示例 | 说明 |\n|------|------|------|\n| int | 42 | 整数 |\n| float | 3.14 | 浮点数 |\n| str | "hello" | 字符串 |\n| list | [1,2,3] | 列表 |\n| dict | {"a":1} | 字典 |\n| bool | True/False | 布尔值 |', 1, true),
(1311, 131, '监督学习 vs 无监督学习', 'VIDEO', '## 监督学习\n有标签数据 → 模型学习 → 预测新数据\n- 分类：猫/狗识别\n- 回归：房价预测\n\n## 无监督学习\n无标签数据 → 发现隐藏结构\n- 聚类：用户分群\n- 降维：特征压缩', 1, true);

-- 2) 智能制造：机器视觉缺陷检测
INSERT INTO courses (id, title, description, cover_url, creator_id, course_type, ai_x_direction, difficulty, total_hours, theory_hours, lab_hours, status, version, tags)
VALUES (2,
  '智能制造：机器视觉缺陷检测实战',
  '面向智能制造场景的 AI 应用课程，学习使用机器视觉技术进行工业产品缺陷检测。涵盖图像预处理、特征提取、CNN 模型训练与部署。',
  '/static/covers/manufacturing.png',
  'u-teacher-001', 'PUBLIC', '智能制造', 'INTERMEDIATE',
  32, 10, 22, 'PUBLISHED', 1,
  '["智能制造","机器视觉","CNN","缺陷检测"]'::jsonb);

INSERT INTO chapters (id, course_id, title, description, sort_order, theory_hours, lab_hours) VALUES
(21, 2, '第1章 工业视觉基础', '图像采集、预处理、特征提取基础', 1, 3, 5),
(22, 2, '第2章 CNN 模型实战', '卷积神经网络原理、训练与调优', 2, 3, 6),
(23, 2, '第3章 缺陷检测系统设计', '端到端检测系统、实时推理、结果可视化', 3, 2, 6),
(24, 2, '第4章 模型部署与优化', '模型压缩、边缘部署、产线集成', 4, 2, 5);

INSERT INTO sections (id, chapter_id, title, description, section_type, sort_order, estimated_minutes) VALUES
(211, 21, '工业相机与图像采集', '相机选型、光源布置、图像采集参数', 'THEORY', 1, 45),
(212, 21, '图像预处理技术', '灰度化、滤波、边缘检测、直方图均衡化', 'LAB', 2, 60),
(213, 21, '特征提取：HOG 与 LBP', '传统特征描述子原理与实践', 'LAB', 3, 60),
(221, 22, 'CNN 原理详解', '卷积、池化、全连接层原理', 'THEORY', 1, 60),
(222, 22, '构建缺陷检测 CNN 模型', 'PyTorch 搭建模型、数据加载', 'LAB', 2, 90),
(223, 22, '模型训练与调优', '学习率调整、数据增强、早停策略', 'LAB', 3, 90),
(231, 23, '检测流程设计', '端到端流水线：采集→预处理→推理→判定', 'LAB', 1, 60),
(232, 23, '实时检测性能优化', '批处理、异步推理、GPU 加速', 'LAB', 2, 60),
(241, 24, '模型量化与剪枝', 'INT8 量化、通道剪枝减小模型体积', 'LAB', 1, 60),
(242, 24, '边缘端部署实践', 'ONNX 导出、边缘设备推理测试', 'LAB', 2, 60);

-- 知识点
INSERT INTO knowledge_points (id, section_id, title, content_type, content_text, sort_order, required) VALUES
(2121, 212, '图像滤波实验', 'INTERACTIVE', '```python\nimport cv2\nimport numpy as np\n\nimg = cv2.imread("sample.jpg", 0)\nblur = cv2.GaussianBlur(img, (5,5), 0)\nedges = cv2.Canny(img, 100, 200)\n\ncv2.imshow("Original", img)\ncv2.imshow("Blurred", blur)\ncv2.imshow("Edges", edges)\n```', 1, true),
(2211, 221, '卷积操作可视化', 'INTERACTIVE', '## 卷积核演示\n\n| 卷积核 | 效果 |\n|--------|------|\n| [[-1,-1,-1],[-1,8,-1],[-1,-1,-1]] | 边缘增强 |\n| [[1/9]*3]*3 | 均值模糊 |\n| [[0,-1,0],[-1,5,-1],[0,-1,0]] | 锐化 |', 1, true);

-- 3) 医疗健康：医学影像智能分析
INSERT INTO courses (id, title, description, cover_url, creator_id, course_type, ai_x_direction, difficulty, total_hours, theory_hours, lab_hours, status, version, tags)
VALUES (3,
  '医疗健康：医学影像智能分析',
  '探索 AI 在医疗健康领域的应用，学习使用深度学习技术分析医学影像。涵盖 X 光片分类、CT 图像分割、病理切片分析等典型场景。',
  '/static/covers/healthcare.png',
  'u-teacher-001', 'PUBLIC', '医疗健康', 'ADVANCED',
  28, 10, 18, 'PUBLISHED', 1,
  '["医疗健康","医学影像","图像分割","深度学习"]'::jsonb);

INSERT INTO chapters (id, course_id, title, description, sort_order, theory_hours, lab_hours) VALUES
(31, 3, '第1章 医学影像基础', 'DICOM 格式、影像类型、数据预处理', 1, 3, 4),
(32, 3, '第2章 X 光片分类实战', '肺炎检测、骨折识别、模型评估', 2, 3, 5),
(33, 3, '第3章 CT/MRI 图像分割', 'U-Net 架构、语义分割、病灶标注', 3, 2, 5),
(34, 3, '第4章 AI 辅助诊断系统', '多模态融合、报告生成、临床部署考量', 4, 2, 4);

INSERT INTO sections (id, chapter_id, title, description, section_type, sort_order, estimated_minutes) VALUES
(311, 31, '医学影像格式与标准', 'DICOM 协议、影像元数据、窗宽窗位', 'THEORY', 1, 45),
(312, 31, '医学影像预处理', '归一化、重采样、数据增强', 'LAB', 2, 60),
(321, 32, '迁移学习在医学影像中的应用', 'ResNet/DenseNet 预训练模型微调', 'THEORY', 1, 45),
(322, 32, 'X 光片肺炎检测实战', '数据集加载、模型训练、ROC 曲线评估', 'LAB', 2, 90),
(331, 33, 'U-Net 架构详解', '编码-解码结构、跳跃连接、上采样', 'THEORY', 1, 60),
(332, 33, '肺部分割实战', '数据集准备、模型训练、Dice 系数评估', 'LAB', 2, 90);

INSERT INTO knowledge_points (id, section_id, title, content_type, content_text, sort_order, required) VALUES
(3111, 311, 'DICOM 格式详解', 'DOCUMENT', '## DICOM (Digital Imaging and Communications in Medicine)\n\n国际标准医学影像格式，包含：\n- 像素数据\n- 患者信息（匿名化）\n- 采集参数\n- 设备信息\n\n常用 Python 库：`pydicom`, `SimpleITK`', 1, true),
(3311, 331, 'U-Net 架构图', 'DOCUMENT', '## U-Net 核心思想\n\n```\n输入 → [编码器: 4次下采样] → 瓶颈层 → [解码器: 4次上采样] → 输出\n         ↓ 跳跃连接(skip connection) ↑\n```\n\n- 编码器提取特征（分辨率降低）\n- 解码器恢复分辨率\n- 跳跃连接保留细节信息', 1, true);

-- 4) 自然语言处理与文本分析
INSERT INTO courses (id, title, description, cover_url, creator_id, course_type, ai_x_direction, difficulty, total_hours, theory_hours, lab_hours, status, version, tags)
VALUES (4,
  '自然语言处理与文本分析',
  '掌握 NLP 核心技术，从词向量到 Transformer。涵盖文本分类、情感分析、命名实体识别、文本生成等经典任务。',
  '/static/covers/nlp.png',
  'u-teacher-001', 'PUBLIC', '通用', 'INTERMEDIATE',
  24, 8, 16, 'PUBLISHED', 1,
  '["NLP","文本分析","Transformer","情感分析"]'::jsonb);

INSERT INTO chapters (id, course_id, title, description, sort_order, theory_hours, lab_hours) VALUES
(41, 4, '第1章 文本预处理与表示', '分词、词向量、TF-IDF、Word2Vec', 1, 2, 4),
(42, 4, '第2章 文本分类与情感分析', '朴素贝叶斯、LSTM、BERT 微调', 2, 3, 5),
(43, 4, '第3章 命名实体识别与信息抽取', '序列标注、CRF、NER 实战', 3, 2, 4),
(44, 4, '第4章 文本生成与对话系统', 'GPT 原理、Prompt 工程、对话系统设计', 4, 1, 3);

INSERT INTO sections (id, chapter_id, title, description, section_type, sort_order, estimated_minutes) VALUES
(411, 41, '中文分词与预处理', 'jieba 分词、去停用词、文本清洗', 'LAB', 1, 45),
(412, 41, '词向量训练与可视化', 'Word2Vec/GloVe、t-SNE 可视化', 'LAB', 2, 60),
(421, 42, '基于 BERT 的情感分析', 'HuggingFace Transformers、微调、推理', 'LAB', 1, 90),
(422, 42, '多标签文本分类', '商品评论多标签分类实战', 'LAB', 2, 60),
(431, 43, 'BiLSTM-CRF 命名实体识别', '序列标注模型训练与评估', 'LAB', 1, 90);

-- 5) AI 模型部署与 MLOps
INSERT INTO courses (id, title, description, cover_url, creator_id, course_type, ai_x_direction, difficulty, total_hours, theory_hours, lab_hours, status, version, tags)
VALUES (5,
  'AI 模型部署与 MLOps 实践',
  '学习 AI 模型的完整部署流程和 MLOps 最佳实践。涵盖模型服务化、容器化部署、CI/CD 流水线、模型监控与迭代。',
  '/static/covers/mlops.png',
  'u-teacher-001', 'PUBLIC', '通用', 'ADVANCED',
  20, 6, 14, 'PUBLISHED', 1,
  '["MLOps","模型部署","Docker","CI/CD"]'::jsonb);

INSERT INTO chapters (id, course_id, title, description, sort_order, theory_hours, lab_hours) VALUES
(51, 5, '第1章 模型服务化', 'Flask/FastAPI 部署、REST API 设计', 1, 2, 4),
(52, 5, '第2章 容器化部署', 'Docker 镜像构建、docker-compose 编排', 2, 2, 4),
(53, 5, '第3章 CI/CD 与模型流水线', 'GitLab CI、自动化测试、模型版本管理', 3, 1, 3),
(54, 5, '第4章 模型监控与迭代', '推理性能监控、数据漂移检测、A/B 测试', 4, 1, 3);

INSERT INTO sections (id, chapter_id, title, description, section_type, sort_order, estimated_minutes) VALUES
(511, 51, 'FastAPI 模型服务搭建', '创建 REST API、请求验证、异步推理', 'LAB', 1, 60),
(512, 51, '模型推理性能优化', '批处理、ONNX Runtime、GPU 加速', 'LAB', 2, 45),
(521, 52, 'Docker 镜像构建实践', '编写 Dockerfile、多阶段构建、镜像优化', 'LAB', 1, 60),
(522, 52, '多服务编排部署', 'docker-compose 编排、健康检查、日志收集', 'LAB', 2, 60);

-- 6) 智能数据分析与可视化
INSERT INTO courses (id, title, description, cover_url, creator_id, course_type, ai_x_direction, difficulty, total_hours, theory_hours, lab_hours, status, version, tags)
VALUES (6,
  '智能数据分析与可视化',
  '使用 AI 工具进行数据分析与可视化。学习数据探索、特征工程、自动化报告生成，结合大模型进行智能数据洞察。',
  '/static/covers/data-analysis.png',
  'u-teacher-001', 'PUBLIC', '通用', 'BEGINNER',
  16, 6, 10, 'DRAFT', 1,
  '["数据分析","可视化","大模型","BI"]'::jsonb);

INSERT INTO chapters (id, course_id, title, description, sort_order, theory_hours, lab_hours) VALUES
(61, 6, '第1章 数据分析基础', '数据采集、清洗、探索性分析', 1, 2, 3),
(62, 6, '第2章 AI 辅助数据分析', '大模型辅助 SQL 生成、自然语言查询', 2, 2, 3),
(63, 6, '第3章 智能可视化与报告', '交互式仪表盘、自动化报告生成', 3, 2, 4);

INSERT INTO sections (id, chapter_id, title, description, section_type, sort_order, estimated_minutes) VALUES
(611, 61, 'Pandas 数据分析实战', '数据加载、清洗、聚合、透视表', 'LAB', 1, 60),
(612, 61, '探索性数据分析 (EDA)', '描述性统计、相关性分析、异常检测', 'LAB', 2, 45),
(621, 62, 'AI 辅助 SQL 数据查询', '自然语言→SQL 转换、数据提取', 'LAB', 1, 60),
(622, 62, '智能数据洞察与解读', 'LLM 辅助发现数据规律与异常', 'LAB', 2, 45),
(631, 63, 'ECharts 交互式图表', '动态图表、下钻分析、实时刷新', 'LAB', 1, 60),
(632, 63, '自动化数据分析报告', '报告模板、图表嵌入、一键导出', 'LAB', 2, 60);

-- 重置序列（避免后续插入冲突）
SELECT setval('courses_id_seq', 100);
SELECT setval('chapters_id_seq', 100);
SELECT setval('sections_id_seq', 200);
SELECT setval('knowledge_points_id_seq', 200);
