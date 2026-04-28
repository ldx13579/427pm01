import React, { useState } from 'react'
import { Layout, Tabs, Drawer, Select, Tag, Card, Descriptions, Progress, Button, Statistic, Row, Col } from 'antd'
import { BarChartOutlined, FireOutlined, LineChartOutlined, ThunderboltOutlined, DashboardOutlined } from '@ant-design/icons'
import { useQuery } from 'react-query'
import { vegetableApi, dashboardApi } from './services/api'
import RealTimeStats from './components/Dashboard/RealTimeStats'
import SalesHeatmap from './components/Charts/SalesHeatmap'
import TrendChart from './components/Charts/TrendChart'
import MarketingRecommendations from './components/Dashboard/MarketingRecommendations'
import ROIDashboard from './components/Charts/ROIDashboard'
import dayjs from 'dayjs'

const { Header, Content } = Layout
const { TabPane } = Tabs
const { Option } = Select

const App = () => {
  const [selectedVegetable, setSelectedVegetable] = useState(null)
  const [selectedType, setSelectedType] = useState('SALES')
  const [drawerVisible, setDrawerVisible] = useState(false)
  const [selectedRegion, setSelectedRegion] = useState(null)

  const { data: vegetables } = useQuery(['vegetables'], () => vegetableApi.getAll(), {
    staleTime: 600000,
  })

  const { data: drilldownData, refetch: refetchDrilldown } = useQuery(
    ['drilldown', selectedVegetable],
    () => dashboardApi.getDrilldown(selectedVegetable),
    { enabled: !!selectedVegetable }
  )

  const handleVegetableChange = (value) => {
    setSelectedVegetable(value)
    if (value) {
      refetchDrilldown()
    }
  }

  const handleRegionClick = (region) => {
    setSelectedRegion(region)
    setDrawerVisible(true)
  }

  const getInventoryStatusClass = (status) => {
    switch (status) {
      case 'LOW':
        return 'inventory-low'
      case 'HIGH':
        return 'inventory-high'
      default:
        return 'inventory-normal'
    }
  }

  const getInventoryStatusText = (status) => {
    switch (status) {
      case 'LOW':
        return '库存偏低'
      case 'HIGH':
        return '库存偏高'
      default:
        return '库存正常'
    }
  }

  const getTrendDirectionTag = (direction) => {
    switch (direction) {
      case 'UP':
        return <Tag className="tag-up">↑ 上涨</Tag>
      case 'DOWN':
        return <Tag className="tag-down">↓ 下跌</Tag>
      default:
        return <Tag className="tag-stable">→ 平稳</Tag>
    }
  }

  return (
    <Layout className="dashboard-layout">
      <Header className="dashboard-header">
        <h1 className="dashboard-title">
          <DashboardOutlined style={{ marginRight: 12 }} />
          蔬菜营销管理预测系统
        </h1>
        <div className="selector-group">
          <Select
            placeholder="选择蔬菜品种"
            style={{ width: 180 }}
            value={selectedVegetable}
            onChange={handleVegetableChange}
            allowClear
            showSearch
            optionFilterProp="children"
          >
            {vegetables?.map((veg) => (
              <Option key={veg.id} value={veg.id}>
                {veg.name}
              </Option>
            ))}
          </Select>
          {selectedVegetable && (
            <Select
              value={selectedType}
              onChange={setSelectedType}
              style={{ width: 100 }}
            >
              <Option value="SALES">销量</Option>
              <Option value="PRICE">价格</Option>
            </Select>
          )}
        </div>
      </Header>

      <Content className="dashboard-content">
        <Tabs
          defaultActiveKey="1"
          size="large"
          style={{ background: 'transparent' }}
          items={[
            {
              key: '1',
              label: (
                <span>
                  <BarChartOutlined style={{ marginRight: 8 }} />
                  实时监控
                </span>
              ),
              children: (
                <div style={{ padding: '8px 0' }}>
                  <RealTimeStats />
                </div>
              ),
            },
            {
              key: '2',
              label: (
                <span>
                  <FireOutlined style={{ marginRight: 8 }} />
                  销售热力图
                </span>
              ),
              children: (
                <div style={{ padding: '8px 0' }}>
                  <SalesHeatmap onRegionClick={handleRegionClick} />
                </div>
              ),
            },
            {
              key: '3',
              label: (
                <span>
                  <LineChartOutlined style={{ marginRight: 8 }} />
                  趋势预测
                </span>
              ),
              children: (
                <div style={{ padding: '8px 0' }}>
                  {selectedVegetable ? (
                    <TrendChart
                      vegetableId={selectedVegetable}
                      type={selectedType}
                      title={selectedType === 'SALES' ? '销量趋势预测' : '价格趋势预测'}
                    />
                  ) : (
                    <Card className="chart-card">
                      <div className="error-container" style={{ height: 400 }}>
                        <div style={{ fontSize: 48, marginBottom: 16 }}>📈</div>
                        <div style={{ color: '#8b9ab0', fontSize: 16 }}>
                          请在顶部选择蔬菜品种查看趋势预测
                        </div>
                      </div>
                    </Card>
                  )}
                </div>
              ),
            },
            {
              key: '4',
              label: (
                <span>
                  <ThunderboltOutlined style={{ marginRight: 8 }} />
                  营销优化
                </span>
              ),
              children: (
                <div style={{ padding: '8px 0' }}>
                  <MarketingRecommendations />
                </div>
              ),
            },
            {
              key: '5',
              label: (
                <span>
                  <BarChartOutlined style={{ marginRight: 8 }} />
                  ROI仪表盘
                </span>
              ),
              children: (
                <div style={{ padding: '8px 0' }}>
                  <ROIDashboard />
                </div>
              ),
            },
          ]}
        />

        {selectedVegetable && drilldownData && (
          <Card
            className="chart-card"
            style={{ marginTop: 16 }}
            title={
              <span className="chart-card-title">
                {drilldownData.vegetableName} - 单品分析
                <Tag style={{ marginLeft: 12 }}>{drilldownData.category || '未分类'}</Tag>
              </span>
            }
          >
            <Row gutter={[24, 16]}>
              <Col xs={24} sm={8}>
                <Card className="stats-card" style={{ marginBottom: 0 }}>
                  <Statistic
                    title="预测7天销量"
                    value={drilldownData.currentPrediction?.predictedSales7Days || 0}
                    suffix="公斤"
                    valueStyle={{ color: '#00d4ff' }}
                  />
                  <div style={{ marginTop: 8 }}>
                    <span style={{ marginRight: 8 }}>趋势:</span>
                    {getTrendDirectionTag(drilldownData.currentPrediction?.trendDirection)}
                  </div>
                </Card>
              </Col>
              <Col xs={24} sm={8}>
                <Card className="stats-card" style={{ marginBottom: 0 }}>
                  <Statistic
                    title="预测价格变化"
                    value={drilldownData.currentPrediction?.predictedPriceChange || 0}
                    suffix="%"
                    valueStyle={{
                      color: (drilldownData.currentPrediction?.predictedPriceChange || 0) >= 0
                        ? '#ff6b6b'
                        : '#00ff88',
                    }}
                    prefix={
                      (drilldownData.currentPrediction?.predictedPriceChange || 0) >= 0 ? '+' : ''
                    }
                  />
                  <div style={{ marginTop: 8 }}>
                    <span style={{ color: '#8b9ab0', marginRight: 8 }}>置信度:</span>
                    <Progress
                      percent={((drilldownData.currentPrediction?.confidenceLevel || 0) * 100).toFixed(0)}
                      size="small"
                      strokeColor="#00ff88"
                      trailColor="#2a3a5a"
                      style={{ width: 100, display: 'inline-block' }}
                    />
                  </div>
                </Card>
              </Col>
              <Col xs={24} sm={8}>
                <Card className="stats-card" style={{ marginBottom: 0 }}>
                  <div className="inventory-status">
                    <div
                      className={`inventory-indicator ${getInventoryStatusClass(
                        drilldownData.inventoryStatus?.inventoryStatus
                      )}`}
                    />
                    <span style={{ color: '#fff', fontWeight: 500 }}>
                      {getInventoryStatusText(drilldownData.inventoryStatus?.inventoryStatus)}
                    </span>
                  </div>
                  <Descriptions column={1} size="small" style={{ marginTop: 12 }}>
                    <Descriptions.Item label="当前库存" labelStyle={{ color: '#8b9ab0' }}>
                      <span style={{ color: '#fff' }}>
                        {drilldownData.inventoryStatus?.currentStock || 0} 件
                      </span>
                    </Descriptions.Item>
                    <Descriptions.Item label="库存天数" labelStyle={{ color: '#8b9ab0' }}>
                      <span style={{ color: '#fff' }}>
                        {drilldownData.inventoryStatus?.daysOfInventory || 0} 天
                      </span>
                    </Descriptions.Item>
                  </Descriptions>
                </Card>
              </Col>
            </Row>

            {drilldownData.channelPerformances && drilldownData.channelPerformances.length > 0 && (
              <div style={{ marginTop: 16 }}>
                <h4 style={{ color: '#00d4ff', marginBottom: 12 }}>渠道表现</h4>
                <Row gutter={[16, 16]}>
                  {drilldownData.channelPerformances.map((channel, index) => (
                    <Col xs={24} sm={12} lg={8} key={index}>
                      <Card className="stats-card" style={{ marginBottom: 0 }}>
                        <div style={{ color: '#fff', fontWeight: 500, marginBottom: 12 }}>
                          {channel.channelName}
                        </div>
                        <Row gutter={[8, 8]}>
                          <Col span={12}>
                            <div style={{ color: '#8b9ab0', fontSize: 12 }}>销售额</div>
                            <div style={{ color: '#00d4ff', fontSize: 16, fontWeight: 500 }}>
                              ¥{channel.totalSales?.toLocaleString(undefined, { maximumFractionDigits: 0 })}
                            </div>
                          </Col>
                          <Col span={12}>
                            <div style={{ color: '#8b9ab0', fontSize: 12 }}>销量</div>
                            <div style={{ color: '#00ff88', fontSize: 16, fontWeight: 500 }}>
                              {channel.totalQuantity?.toLocaleString(undefined, { maximumFractionDigits: 0 })} 公斤
                            </div>
                          </Col>
                          <Col span={12}>
                            <div style={{ color: '#8b9ab0', fontSize: 12 }}>客单价</div>
                            <div style={{ color: '#ffc107', fontSize: 16, fontWeight: 500 }}>
                              ¥{channel.avgOrderValue?.toLocaleString(undefined, { maximumFractionDigits: 0 })}
                            </div>
                          </Col>
                          <Col span={12}>
                            <div style={{ color: '#8b9ab0', fontSize: 12 }}>转化率</div>
                            <div style={{ color: '#9b59b6', fontSize: 16, fontWeight: 500 }}>
                              {(channel.conversionRate * 100).toFixed(1)}%
                            </div>
                          </Col>
                        </Row>
                      </Card>
                    </Col>
                  ))}
                </Row>
              </div>
            )}
          </Card>
        )}
      </Content>

      <Drawer
        title={
          <span style={{ color: '#00d4ff' }}>
            <FireOutlined style={{ marginRight: 8 }} />
            {selectedRegion?.regionName || '区域详情'}
          </span>
        }
        placement="right"
        onClose={() => setDrawerVisible(false)}
        open={drawerVisible}
        width={400}
        styles={{
          body: { background: '#0f1c2d' },
          header: { background: '#0a1520', borderBottom: '1px solid #2a3a5a' },
        }}
      >
        {selectedRegion && (
          <div>
            <Card className="stats-card" style={{ marginBottom: 16 }}>
              <Statistic
                title="销售额"
                value={selectedRegion.salesAmount || 0}
                prefix="¥"
                valueStyle={{ color: '#00d4ff' }}
                formatter={(value) => value.toLocaleString()}
              />
            </Card>
            <Card className="stats-card" style={{ marginBottom: 16 }}>
              <Statistic
                title="销量"
                value={selectedRegion.salesQuantity || 0}
                suffix="公斤"
                valueStyle={{ color: '#00ff88' }}
                formatter={(value) => value.toLocaleString()}
              />
            </Card>
            <Card className="stats-card" style={{ marginBottom: 16 }}>
              <Statistic
                title="订单数"
                value={selectedRegion.orderCount || 0}
                suffix="单"
                valueStyle={{ color: '#ffc107' }}
              />
            </Card>

            <div style={{ marginTop: 24 }}>
              <h4 style={{ color: '#00d4ff', marginBottom: 12 }}>区域信息</h4>
              <Descriptions column={1} size="small">
                <Descriptions.Item label="区域代码" labelStyle={{ color: '#8b9ab0' }}>
                  <span style={{ color: '#fff' }}>{selectedRegion.regionCode}</span>
                </Descriptions.Item>
                <Descriptions.Item label="区域名称" labelStyle={{ color: '#8b9ab0' }}>
                  <span style={{ color: '#fff' }}>{selectedRegion.regionName}</span>
                </Descriptions.Item>
                <Descriptions.Item label="经度" labelStyle={{ color: '#8b9ab0' }}>
                  <span style={{ color: '#fff' }}>{selectedRegion.longitude}</span>
                </Descriptions.Item>
                <Descriptions.Item label="纬度" labelStyle={{ color: '#8b9ab0' }}>
                  <span style={{ color: '#fff' }}>{selectedRegion.latitude}</span>
                </Descriptions.Item>
              </Descriptions>
            </div>

            <div style={{ marginTop: 24 }}>
              <Button
                type="primary"
                block
                style={{ background: 'linear-gradient(90deg, #00d4ff, #00ff88)' }}
              >
                查看该区域详细分析
              </Button>
            </div>
          </div>
        )}
      </Drawer>
    </Layout>
  )
}

export default App
