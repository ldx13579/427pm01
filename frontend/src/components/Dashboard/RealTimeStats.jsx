import React from 'react'
import { Card, Row, Col, Statistic, List, Tag, Progress } from 'antd'
import { ArrowUpOutlined, ArrowDownOutlined, ShoppingOutlined, DollarOutlined } from '@ant-design/icons'
import { useQuery } from 'react-query'
import { dashboardApi } from '../services/api'

const RealTimeStats = () => {
  const { data, isLoading } = useQuery(
    ['realtime'],
    () => dashboardApi.getRealTime(),
    { refetchInterval: 30000 }
  )

  const formatNumber = (num) => {
    if (!num) return '0'
    return num.toLocaleString(undefined, { maximumFractionDigits: 0 })
  }

  const formatCurrency = (num) => {
    if (!num) return '¥0'
    return `¥${num.toLocaleString(undefined, { maximumFractionDigits: 0 })}`
  }

  const getTrendIcon = (change) => {
    if (!change) return null
    if (change >= 0) {
      return <ArrowUpOutlined style={{ color: '#00ff88' }} />
    }
    return <ArrowDownOutlined style={{ color: '#ff6b6b' }} />
  }

  const getTrendClass = (change) => {
    if (!change) return ''
    return change >= 0 ? 'trend-up' : 'trend-down'
  }

  return (
    <Row gutter={[16, 16]}>
      <Col xs={12} sm={6}>
        <Card className="stats-card">
          <Statistic
            title={
              <div className="stats-card-title">
                <DollarOutlined style={{ marginRight: 4 }} />
                今日销售额
              </div>
            }
            value={data?.todaySales || 0}
            formatter={formatCurrency}
            valueStyle={{ color: '#00d4ff' }}
            prefix={getTrendIcon(data?.todaySalesChange)}
          />
          <div className={`stats-card-trend ${getTrendClass(data?.todaySalesChange)}`}>
            {data?.todaySalesChange !== undefined && (
              <span>
                较昨日 {data.todaySalesChange >= 0 ? '+' : ''}
                {data.todaySalesChange.toFixed(1)}%
              </span>
            )}
          </div>
        </Card>
      </Col>

      <Col xs={12} sm={6}>
        <Card className="stats-card">
          <Statistic
            title={
              <div className="stats-card-title">
                <ShoppingOutlined style={{ marginRight: 4 }} />
                今日订单数
              </div>
            }
            value={data?.todayOrders || 0}
            formatter={formatNumber}
            valueStyle={{ color: '#00ff88' }}
            prefix={getTrendIcon(data?.todayOrdersChange)}
          />
          <div className={`stats-card-trend ${getTrendClass(data?.todayOrdersChange)}`}>
            {data?.todayOrdersChange !== undefined && (
              <span>
                较昨日 {data.todayOrdersChange >= 0 ? '+' : ''}
                {data.todayOrdersChange.toFixed(1)}%
              </span>
            )}
          </div>
        </Card>
      </Col>

      <Col xs={12} sm={6}>
        <Card className="stats-card">
          <Statistic
            title={<div className="stats-card-title">客单价</div>}
            value={data?.avgOrderValue || 0}
            formatter={formatCurrency}
            valueStyle={{ color: '#ffc107' }}
          />
          <div className="stats-card-trend" style={{ color: '#8b9ab0' }}>
            <span>平均每单消费</span>
          </div>
        </Card>
      </Col>

      <Col xs={12} sm={6}>
        <Card className="stats-card">
          <Statistic
            title={<div className="stats-card-title">转化率</div>}
            value={data?.conversionRate || 0}
            suffix="%"
            valueStyle={{ color: '#9b59b6' }}
            precision={2}
          />
          <div className="stats-card-trend" style={{ color: '#8b9ab0' }}>
            <Progress
              percent={((data?.conversionRate || 0) * 10).toFixed(0)}
              size="small"
              strokeColor="#9b59b6"
              trailColor="#2a3a5a"
              showInfo={false}
              style={{ marginTop: 4 }}
            />
          </div>
        </Card>
      </Col>

      {data?.topProducts && (
        <Col span={24}>
          <Card className="chart-card" title={<span className="chart-card-title">热销商品TOP5</span>}>
            <List
              grid={{ gutter: 16, column: 5 }}
              dataSource={data.topProducts}
              renderItem={(item, index) => (
                <List.Item>
                  <Card
                    className="stats-card fade-in"
                    style={{
                      borderLeft: `3px solid ${
                        index === 0 ? '#ffc107' : index === 1 ? '#c0c0c0' : index === 2 ? '#cd7f32' : '#00d4ff'
                      }`,
                    }}
                  >
                    <div style={{ textAlign: 'center' }}>
                      <div
                        style={{
                          fontSize: 24,
                          fontWeight: 600,
                          color:
                            index === 0
                              ? '#ffc107'
                              : index === 1
                              ? '#c0c0c0'
                              : index === 2
                              ? '#cd7f32'
                              : '#00d4ff',
                          marginBottom: 8,
                        }}
                      >
                        #{index + 1}
                      </div>
                      <div
                        style={{
                          color: '#fff',
                          fontSize: 14,
                          fontWeight: 500,
                          marginBottom: 8,
                          overflow: 'hidden',
                          textOverflow: 'ellipsis',
                          whiteSpace: 'nowrap',
                        }}
                      >
                        {item.vegetableName}
                      </div>
                      <div style={{ color: '#00ff88', fontSize: 16, fontWeight: 600, marginBottom: 4 }}>
                        ¥{item.salesAmount?.toLocaleString(undefined, { maximumFractionDigits: 0 })}
                      </div>
                      <Tag
                        className={
                          item.growthRate >= 0 ? 'tag-up' : 'tag-down'
                        }
                      >
                        {item.growthRate >= 0 ? '↑' : '↓'}
                        {Math.abs(item.growthRate).toFixed(1)}%
                      </Tag>
                    </div>
                  </Card>
                </List.Item>
              )}
            />
          </Card>
        </Col>
      )}
    </Row>
  )
}

export default RealTimeStats
