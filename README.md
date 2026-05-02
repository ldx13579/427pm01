# 蔬菜营销管理预测系统

基于大数据的蔬菜营销管理预测系统，实现多源数据采集、销量价格预测、营销优化和大屏可视化。

## 系统架构

```
┌─────────────────────────────────────────────────────────────┐
│                      前端大屏可视化层                          │
│              React + ECharts + Ant Design                    │
│  热力图 │ 趋势曲线 │ ROI仪表盘 │ 营销分析 │ 渠道分析         │
└─────────────────────────────────────────────────────────────┘
                              │
                              ▼
┌─────────────────────────────────────────────────────────────┐
│                      Spring Boot 后端层                       │
│  ┌──────────────┐ ┌──────────────┐ ┌──────────────────────┐ │
│  │ 数据采集服务  │ │ 营销优化引擎  │ │ API网关与数据聚合服务  │ │
│  └──────────────┘ └──────────────┘ └──────────────────────┘ │
└─────────────────────────────────────────────────────────────┘
                              │
         ┌────────────────────┼────────────────────┐
         ▼                    ▼                    ▼
┌────────────────┐  ┌────────────────┐  ┌────────────────┐
│  PostgreSQL    │  │     Redis      │  │ Python预测服务  │
│  (持久化存储)   │  │   (缓存/实时)   │  │ (Prophet模型)   │
└────────────────┘  └────────────────┘  └────────────────┘
```

## 功能模块

### 1. 多源数据采集与清洗
- 批发市场价格数据采集
- 气象数据采集
- 节假日信息采集
- 物流成本数据采集
- 数据清洗：缺失值填充、异常值检测

### 2. 销量与价格预测模型
- 基于Prophet的时间序列预测
- 未来7天销量和价格预测
- 置信区间输出
- 多品种并行预测

### 3. 营销活动优化引擎
- 用户画像分析
- 促销历史分析
- 协同过滤推荐
- 贝叶斯优化促销策略
- 推荐最佳促品、折扣力度和时段

### 4. 大屏可视化
- 实时销售热力图
- 预测趋势曲线
- 营销ROI仪表盘
- 渠道下钻分析
- 单品详细指标

## 项目结构

```
vegetable-prediction-system/
├── backend/                    # Spring Boot 后端
│   ├── src/
│   │   ├── main/
│   │   │   ├── java/com/vegetable/prediction/
│   │   │   │   ├── config/          # 配置类
│   │   │   │   ├── controller/      # 控制器
│   │   │   │   ├── service/         # 服务层
│   │   │   │   ├── repository/      # 数据访问层
│   │   │   │   ├── entity/          # 实体类
│   │   │   │   ├── dto/             # 数据传输对象
│   │   │   │   └── util/            # 工具类
│   │   │   └── resources/
│   │   │       ├── application.yml  # 应用配置
│   │   │       └── schema.sql       # 数据库初始化
│   │   └── test/
│   └── pom.xml
│
├── prediction-service/          # Python预测服务
│   ├── app.py                   # Flask应用入口
│   ├── models/                  # 预测模型
│   │   ├── prophet_model.py     # Prophet模型
│   │   └── __init__.py
│   ├── requirements.txt         # Python依赖
│   └── data/                    # 数据目录
│
├── frontend/                    # React前端
│   ├── src/
│   │   ├── components/          # 组件
│   │   │   ├── Dashboard/       # 仪表盘组件
│   │   │   ├── Charts/          # 图表组件
│   │   │   └── Layout/          # 布局组件
│   │   ├── pages/               # 页面
│   │   ├── services/            # API服务
│   │   ├── utils/               # 工具函数
│   │   ├── App.jsx
│   │   └── main.jsx
│   ├── package.json
│   └── vite.config.js
│
└── docker-compose.yml           # Docker编排
```

## 快速开始

### 环境要求
- Java 17+
- Node.js 18+
- Python 3.9+
- PostgreSQL 14+
- Redis 7+

### 启动步骤

1. **启动数据库**
```bash
# 使用Docker
docker-compose up -d postgres redis

# 或本地安装后启动
```

2. **启动后端服务**
```bash
cd backend
mvn spring-boot:run
```

3. **启动预测服务**
```bash
cd prediction-service
pip install -r requirements.txt
python app.py
```

4. **启动前端**
```bash
cd frontend
npm install
npm run dev
```

5. **访问系统**
- 前端界面: http://localhost:5173
- 后端API: http://localhost:8080
- 预测服务: http://localhost:5000

## API文档

启动后端服务后访问: http://localhost:8080/swagger-ui.html

## 主要技术栈

| 层级 | 技术 | 版本 |
|------|------|------|
| 前端框架 | React | 18.x |
| 可视化库 | ECharts | 5.x |
| UI组件库 | Ant Design | 5.x |
| 后端框架 | Spring Boot | 3.x |
| 预测模型 | Prophet | 1.1.x |
| 数据库 | PostgreSQL | 14+ |
| 缓存 | Redis | 7+ |

## 配置说明

### 后端配置 (application.yml)
```yaml
spring:
  datasource:
    url: jdbc:postgresql://localhost:5432/vegetable_db
    username: postgres
    password: password
  redis:
    host: localhost
    port: 6379
```

### 预测服务配置
```python
# config.py
PREDICTION_DAYS = 7
PROPHET_CONFIG = {
    'changepoint_prior_scale': 0.05,
    'seasonality_prior_scale': 10.0
}
```

## 开发指南

### 添加新的预测品种
1. 在数据库中添加蔬菜品种信息
2. 准备历史数据（至少1年）
3. 调用训练接口生成模型
4. 在前端配置展示

### 扩展数据采集源
1. 在 `DataCollectorService` 中添加新的采集器
2. 实现 `DataCollector` 接口
3. 配置采集频率和参数

## 许可证

MIT License
