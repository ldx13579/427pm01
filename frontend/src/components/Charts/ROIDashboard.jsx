import React, { useMemo } from 'react'
import ReactECharts from 'echarts-for-react'
import { Card, Select, Row, Col, Statistic, Progress, Tag, Spin, Alert } from 'antd'
import { ArrowUpOutlined, ArrowDownOutlined } from '@ant-design/icons'
import { useQuery } from 'react-query'
import { dashboardApi } from '../services/api'

const { Option } = Select

const ROIDashboard = ({ days = 30 }) => {
  const { data, isLoading, error } = useQuery(
    ['roi', days],
    () => dashboardApi.getROI(days),
    { refetchInterval: 300000 }
  )

  const channelChartOption = useMemo(() => {
    if (!data || !data.channelROIs?.length) {
      return {
        title: {
          text: '暂无渠道数据',
          left: 'center',
          top: 'center',
          textStyle: { color: '#8b9ab0' },
        },
      }
    }

    return {
      backgroundColor: 'transparent',
      tooltip: {
        trigger: 'axis',
        axisPointer: {
          type: 'shadow',
        },
        backgroundColor: 'rgba(15, 28, 45, 0.95)',
        borderColor: '#2a3a5a',
        textStyle: { color: '#fff' },
        formatter: (params) => {
          const item = params[0]
          const channel = data.channelROIs.find((c) => c.channelName === item.name)
          return `
            <div style="font-size: 14px;">
              <strong>${item.name}</strong><br/>
              营收: ¥${channel?.revenue?.toLocaleString() || 0}<br/>
              成本: ¥${channel?.cost?.toLocaleString() || 0}<br/>
              利润: ¥${channel?.profit?.toLocaleString() || 0}<br/>
              ROI: ${channel?.roi?.toFixed(2) || 0}%
            </div>
          `
        },
      },
      legend: {
        data: ['营收', '利润'],
        textStyle: { color: '#8b9ab0' },
        top: 0,
      },
      grid: {
        left: '3%',
        right: '4%',
        bottom: '3%',
        top: '15%',
        containLabel: true,
      },
      xAxis: {
        type: 'category',
        data: data.channelROIs.map((c) => c.channelName),
        axisLine: {
          lineStyle: { color: '#2a3a5a' },
        },
        axisLabel: {
          color: '#8b9ab0',
        },
      },
      yAxis: {
        type: 'value',
        axisLine: {
          show: false,
        },
        axisLabel: {
          color: '#8b9ab0',
          formatter: (value) => `¥${(value / 10000).toFixed(0)}万`,
        },
        splitLine: {
          lineStyle: {
            color: 'rgba(42, 58, 90, 0.5)',
          },
        },
      },
      series: [
        {
          name: '营收',
          type: 'bar',
          barWidth: '30%',
          itemStyle: {
            color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
              { offset: 0, color: '#00d4ff' },
              { offset: 1, color: '#0088aa' },
            ]),
            borderRadius: [4, 4, 0, 0],
          },
          data: data.channelROIs.map((c) => c.revenue),
        },
        {
          name: '利润',
          type: 'bar',
          barWidth: '30%',
          itemStyle: {
            color: new echarts.graphic.LinearGradient(0, 0, 0, 1, [
              { offset: 0, color: '#00ff88' },
              { offset: 1, color: '#00aa55' },
            ]),
            borderRadius: [4, 4, 0, 0],
          },
          data: data.channelROIs.map((c) => c.profit),
        },
      ],
    }
  }, [data])

  const roiChartOption = useMemo(() => {
    if (!data || !data.channelROIs?.length) {
      return {}
    }

    return {
      backgroundColor: 'transparent',
      tooltip: {
        trigger: 'item',
        backgroundColor: 'rgba(15, 28, 45, 0.95)',
        borderColor: '#2a3a5a',
        textStyle: { color: '#fff' },
        formatter: '{b}: {c}%',
      },
      legend: {
        type: 'scroll',
        orient: 'vertical',
        right: 10,
        top: 20,
        bottom: 20,
        textStyle: { color: '#8b9ab0' },
      },
      series: [
        {
          name: '渠道ROI',
          type: 'pie',
          radius: ['40%', '70%'],
          center: ['40%', '50%'],
          avoidLabelOverlap: false,
          itemStyle: {
            borderRadius: 10,
            borderColor: '#0f1c2d',
            borderWidth: 2,
          },
          label: {
            show: false,
          },
          emphasis: {
            label: {
              show: true,
              fontSize: 14,
              fontWeight: 'bold',
              color: '#fff',
            },
          },
          labelLine: {
            show: false,
          },
          data: data.channelROIs.map((c, index) => ({
            value: c.roi,
            name: c.channelName,
            itemStyle: {
              color: ['#00d4ff', '#00ff88', '#ffc107', '#ff6b6b', '#9b59b6'][index % 5],
            },
          })),
        },
      ],
    }
  }, [data])

  if (isLoading) {
    return (
      <Card className="chart-card">
        <div className="loading-container">
          <Spin size="large" />
        </div>
      </Card>
    )
  }

  if (error) {
    return (
      <Card className="chart-card">
        <Alert
          message="数据加载失败"
          description={error.message}
          type="error"
          showIcon
        />
      </Card>
    )
  }

  const overallRoiTrend = (data?.overallRoi || 0) > 50 ? 'up' : (data?.overallRoi || 0) < 20 ? 'down' : 'up'

  return (
    <Row gutter={[16, 16]}>
      <Col span={24}>
        <Card
          className="stats-card"
          title={
            <div className="chart-card-header">
              <span className="chart-card-title">营销ROI仪表盘</span>
              <Select value={days} style={{ width: 120 }}>
                <Option value={7}>近7天</Option>
                <Option value={14}>近14天</Option>
                <Option value={30}>近30天</Option>
                <Option value={90}>近90天</Option>
              </Select>
            </div>
          }
        >
          <Row gutter={[24, 16]}>
            <Col xs={12} sm={6}>
              <Statistic
                title="总营收"
                value={data?.totalRevenue || 0}
                prefix="¥"
                valueStyle={{ color: '#00d4ff' }}
                formatter={(value) => value.toLocaleString()}
              />
            </Col>
            <Col xs={12} sm={6}>
              <Statistic
                title="总成本"
                value={data?.totalCost || 0}
                prefix="¥"
                valueStyle={{ color: '#ff6b6b' }}
                formatter={(value) => value.toLocaleString()}
              />
            </Col>
            <Col xs={12} sm={6}>
              <Statistic
                title="总利润"
                value={data?.totalProfit || 0}
                prefix="¥"
                valueStyle={{ color: '#00ff88' }}
                formatter={(value) => value.toLocaleString()}
              />
            </Col>
            <Col xs={12} sm={6}>
              <Statistic
                title="综合ROI"
                value={data?.overallRoi || 0}
                suffix="%"
                valueStyle={{ color: data?.overallRoi > 50 ? '#00ff88' : '#ffc107' }}
                prefix={
                  overallRoiTrend === 'up' ? (
                    <ArrowUpOutlined style={{ color: '#00ff88' }} />
                  ) : (
                    <ArrowDownOutlined style={{ color: '#ff6b6b' }} />
                  )
                }
              />
            </Col>
          </Row>

          <Row gutter={[24, 16]} style={{ marginTop: 16 }}>
            <Col xs={12} sm={12}>
              <div style={{ marginBottom: 8, color: '#8b9ab0', fontSize: 14 }}>
                库存周转率
              </div>
              <Progress
                percent={Math.min((data?.inventoryTurnoverRate || 0) * 10, 100)}
                strokeColor={{
                  '0%': '#00d4ff',
                  '100%': '#00ff88',
                }}
                trailColor="#2a3a5a"
                format={() => `${(data?.inventoryTurnoverRate || 0).toFixed(1)} 次/月`}
              />
            </Col>
            <Col xs={12} sm={12}>
              <div style={{ marginBottom: 8, color: '#8b9ab0', fontSize: 14 }}>
                客户留存率
              </div>
              <Progress
                percent={((data?.customerRetentionRate || 0) * 100).toFixed(0)}
                strokeColor={{
                  '0%': '#9b59b6',
                  '100%': '#e74c3c',
                }}
                trailColor="#2a3a5a"
                format={(percent) => `${percent}%`}
              />
            </Col>
          </Row>
        </Card>
      </Col>

      <Col span={24}>
        <Card className="chart-card" title={<span className="chart-card-title">渠道营收与利润分析</span>}>
          <div className="roi-chart-container">
            <ReactECharts
              option={channelChartOption}
              style={{ height: '100%', width: '100%' }}
              opts={{ renderer: 'canvas' }}
            />
          </div>
        </Card>
      </Col>

      <Col span={12}>
        <Card className="chart-card" title={<span className="chart-card-title">渠道ROI分布</span>}>
          <div style={{ height: 300 }}>
            <ReactECharts
              option={roiChartOption}
              style={{ height: '100%', width: '100%' }}
              opts={{ renderer: 'canvas' }}
            />
          </div>
        </Card>
      </Col>

      <Col span={12}>
        <Card className="chart-card" title={<span className="chart-card-title">促销活动ROI排行</span>}>
          {data?.promotionROIs?.slice(0, 5).map((promo, index) => (
            <div key={index} className="recommendation-card" style={{ padding: 12 }}>
              <div className="recommendation-header">
                <span style={{ color: '#fff', fontWeight: 500 }}>
                  {index + 1}. {promo.promotionName}
                </span>
                <Tag className={promo.roi > 100 ? 'tag-up' : promo.roi > 50 ? 'tag-stable' : 'tag-down'}>
                  ROI: {promo.roi?.toFixed(1)}%
                </Tag>
              </div>
              <div className="recommendation-meta" style={{ marginBottom: 0 }}>
                <div className="meta-item">
                  <span className="meta-label">营收</span>
                  <span className="meta-value">¥{promo.revenue?.toLocaleString()}</span>
                </div>
                <div className="meta-item">
                  <span className="meta-label">去库存</span>
                  <span className="meta-value">{promo.inventoryReduction} 件</span>
                </div>
              </div>
            </div>
          ))}
          {(!data?.promotionROIs || data.promotionROIs.length === 0) && (
            <div className="error-container" style={{ height: 200 }}>
              <span style={{ color: '#8b9ab0' }}>暂无促销数据</span>
            </div>
          )}
        </Card>
      </Col>
    </Row>
  )
}

export default ROIDashboard
