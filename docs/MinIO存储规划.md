# MinIO 对象存储桶规划

> 本平台使用 MinIO 作为对象存储，承载 教学资源/数据集/实验截图/报告附件/备份归档等文件。

---

## 桶（Bucket）列表

| 桶名称 | 用途 | 文件类型 | 访问策略 | 生命周期 |
|--------|------|---------|---------|---------|
| `teaching-resources` | 教学资源（视频/文档/课件） | mp4/pdf/pptx/图片 | 读：公开 写：教师+ | 永久保留 |
| `datasets` | 实验数据集 | csv/json/img/zip | 读：课程内 写：教师+ | 与课程绑定 |
| `experiment-screenshots` | 实验截图 | png/jpg/gif | 读：本人+教师 写：学生 | 学期结束后180天 |
| `report-attachments` | 报告附件 | 不限 | 读：本人+教师 写：学生 | 学期结束后365天 |
| `user-avatars` | 用户头像 | png/jpg | 读：公开 | 永久保留 |
| `course-covers` | 课程封面图 | png/jpg | 读：公开 | 永久保留 |
| `system-assets` | 系统资源(logo/图标) | png/svg | 读：公开 写：管理员 | 永久保留 |
| `model-weights` | 模型权重文件 | bin/pt/safetensors | 仅内网，管理员读写 | 按模型版本管理 |
| `backups` | 数据库备份 | sql/gz/sql.gz | 仅管理员 | 按备份策略保留 |
| `exports` | 导出的成绩/报表 | xlsx/pdf/csv | 仅管理员+教师 | 30天 |
| `temp-uploads` | 临时上传文件 | 不限 | 仅上传者 | 24小时自动清理 |

---

## 目录结构规范

```
{桶名称}/
├── {机构ID}/
│   ├── {学期ID}/
│   │   ├── {课程ID}/
│   │   │   ├── resources/       # 教学资源
│   │   │   ├── datasets/        # 实验数据集
│   │   │   │   └── {dataset_id}/v{version}/
│   │   │   ├── screenshots/     # 实验截图
│   │   │   │   └── {user_id}/
│   │   │   └── reports/         # 报告附件
│   │   │       └── {user_id}/
│   │   └── exports/             # 导出文件
│   ├── users/{user_id}/avatar/  # 用户头像
│   └── system/                  # 系统级资源
└── shared/                      # 跨机构共享资源
    ├── templates/               # 课程模板资源
    └── models/                  # 共享模型权重
```

---

## 访问控制

| 桶 | 公开读 | 认证读 | 策略说明 |
|----|--------|--------|---------|
| `teaching-resources` | ✅ | ✅ | 资源URL可公开访问（资源本身有课程权限控制） |
| `datasets` | ❌ | ✅ | 需要Bearer Token，后端校验课程权限 |
| `experiment-screenshots` | ❌ | ✅ | 本人+该班教师可访问 |
| `report-attachments` | ❌ | ✅ | 本人+该班教师可访问 |
| `user-avatars` | ✅ | ✅ | 公开头像URL |
| `course-covers` | ✅ | ✅ | 公开封面URL |
| `system-assets` | ✅ | ✅ | 公开系统资源 |
| `model-weights` | ❌ | ❌ | 仅内网服务间访问 |
| `backups` | ❌ | ❌ | 仅管理员通过管理接口访问 |
| `exports` | ❌ | ✅ | 导出者+教师 |
| `temp-uploads` | ❌ | ✅ | 仅上传者，24h自动清理 |

---

## 预设策略配置

```json
{
  "teaching-resources": {
    "public_read": true,
    "quota_gb": 500,
    "versioning": false
  },
  "datasets": {
    "public_read": false,
    "quota_gb": 200,
    "versioning": true
  },
  "experiment-screenshots": {
    "public_read": false,
    "quota_gb": 100,
    "lifecycle_days": 180,
    "versioning": false
  },
  "report-attachments": {
    "public_read": false,
    "quota_gb": 50,
    "lifecycle_days": 365,
    "versioning": false
  },
  "backups": {
    "public_read": false,
    "quota_gb": 200,
    "lifecycle_days": 90,
    "versioning": false
  },
  "temp-uploads": {
    "public_read": false,
    "quota_gb": 20,
    "lifecycle_days": 1,
    "versioning": false
  }
}
```
