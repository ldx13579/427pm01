import React, { useState } from 'react'
import { Card, Select, Button, Tag, Row, Col, Descriptions, Spin, Alert, Modal, message } from 'antd'
import { ThunderboltOutlined, CheckOutlined, CloseOutlined } from '@ant-design/icons'
import { useQuery, useMutation } from 'react-query'
import { vegetableApi, marketingApi } from '../services/api'
import dayjs from 'dayjs'

const { Option } = Select

const MarketingRecommendations = () => {
  const [selectedVegetable, setSelectedVegetable] = useState(null)
  const [isOptimizing, setIsOptimizing] = useState(false)
  const [selectedRecommendation, setSelectedRecommendation] = useState(null)

  const { data: vegetables, isLoading: loadingVegetables } = useQuery(
    ['vegetables'],
    () => vegetableApi.getAll()
  )

  const {
    data: recommendations,
    isLoading: loadingRecommendations,
    refetch: refetchRecommendations,
  } = useQuery(
    ['recommendations', selectedVegetable],
    () => marketingApi.getRecommendations(selectedVegetable, 10),
    { enabled: !!selectedVegetable }
  )

  const {
    data: history,
    isLoading: loadingHistory,
  } = useQuery(
    ['marketing-history', selectedVegetable],
    () => marketingApi.getHistory(selectedVegetable),
    { enabled: !!selectedVegetable }
  )

  const optimizeMutation = useMutation(
    (data) => marketingApi.optimize(data),
    {
      onSuccess: () => {
        message.success('促销优化完成！')
        refetchRecommendations()
        setIsOptimizing(false)
      },
      onError: (error) => {
        message.error(`优化失败: ${error.message}`)
        setIsOptimizing(false)
      },
    }
  )

  const approveMutation = useMutation(
    (id) => marketingApi.approveRecommendation(id),
    {
      onSuccess: () => {
        message.success('推荐已审批！')
        refetchRecommendations()
      },
      onError: (error) => {
        message.error(`审批失败: ${error.message}`)
      },
    }
  )

  const handleOptimize = () => {
    if (!selectedVegetable) {
      message.warning('请先选择蔬菜品种')
      return
    }

    setIsOptimizing(true)
    optimizeMutation.mutate({
      vegetableId: selectedVegetable,
      channelCode: 'ALL',
      userSegments: [],
      budget: null,
      startTime: dayjs().add(1, 'day').toISOString(),
      endTime: dayjs().add(7, 'day').toISOString(),
    })
  }

  const handleApprove = (id) => {
    Modal.confirm({
      title: '确认审批',
      content: '确定要审批此营销推荐吗？审批后将可以执行此策略。',
      okText: '确认',
      cancelText: '取消',
      onOk: () => approveMutation.mutate(id),
    })
  }

  const getDiscountTypeDisplay = (type) => {
    const typeMap = {
      '百分比折扣': '折扣',
      '固定金额减免': '直减',
      '买一送一': '买一送一',
      '满减优惠': '满减',
      '组合折扣': '组合',
    }
    return typeMap[type] || type
  }

  const getTrendDirectionColor = (direction) => {
    switch (direction) {
      case 'UP':
        return '#00ff88'
      case 'DOWN':
        return '#ff6b6b'
      default:
        return '#00d4ff'
    }
  }

  return (
    <Card
      className="chart-card"
      title={
        <div className="chart-card-header">
          <span className="chart-card-title">营销活动优化引擎</span>
          <div className="selector-group">
            <Select
              placeholder="选择蔬菜品种"
              style={{ width: 200 }}
              value={selectedVegetable}
              onChange={setSelectedVegetable}
              loading={loadingVegetables}
              allowClear
            >
              {vegetables?.map((veg) => (
                <Option key={veg.id} value={veg.id}>
                  {veg.name}
                </Option>
              ))}
            </Select>
            <Button
              type="primary"
              icon={<ThunderboltOutlined />}
              onClick={handleOptimize}
              loading={isOptimizing}
              disabled={!selectedVegetable}
              style={{ background: 'linear-gradient(90deg, #00d4ff, #00ff88)' }}
            >
              智能优化
            </Button>
          </div>
        </div>
      }
    >
      {!selectedVegetable ? (
        <div className="error-container" style={{ height: 300 }}>
          <div style={{ fontSize: 48, marginBottom: 16 }}>🥗</div>
          <div style={{ color: '#8b9ab0', fontSize: 16 }}>请选择蔬菜品种以查看营销优化推荐</div>
        </div>
      ) : (
        <Row gutter={[16, 16]}>
          <Col span={16}>
            <Card
              className="chart-card"
              style={{ marginBottom: 0 }}
              title={
                <span className="chart-card-title">
                  优化推荐
                  {recommendations?.length > 0 && (
                    <Tag style={{ marginLeft: 8 }}>{recommendations.length} 条</Tag>
                  )}
                </span>
              }
            >
              {loadingRecommendations ? (
                <div className="loading-container" style={{ height: 400 }}>
                  <Spin size="large" />
                </div>
              ) : recommendations?.length > 0 ? (
                recommendations.map((rec, index) => (
                  <div
                    key={rec.id || index}
                    className="recommendation-card fade-in"
                    onClick={() => setSelectedRecommendation(rec)}
                    style={{ cursor: 'pointer' }}
                  >
                    <div className="recommendation-header">
                      <span className="recommendation-title">
                        <Tag color={index === 0 ? 'gold' : 'blue'} style={{ marginRight: 8 }}>
                          TOP{index + 1}
                        </Tag>
                        {rec.recommendedAction}
                      </span>
                      <span className="recommendation-confidence">
                        置信度: <span style={{ color: '#00ff88' }}>{(rec.confidenceScore * 100).toFixed(1)}%</span>
                      </span>
                    </div>

                    <div className="recommendation-meta">
                      <div className="meta-item">
                        <span className="meta-label">折扣类型</span>
                        <span className="meta-value">
                          <Tag color="purple">{getDiscountTypeDisplay(rec.discountType)}</Tag>
                        </span>
                      </div>
                      <div className="meta-item">
                        <span className="meta-label">推荐力度</span>
                        <span className="meta-value" style={{ color: '#ffc107' }}>
                          {rec.discountType === '百分比折扣' || rec.discountType === '满减优惠'
                            ? `${rec.recommendedDiscount?.toFixed(0)}%`
                            : rec.discountType === '固定金额减免'
                            ? `¥${rec.recommendedDiscount?.toFixed(0)}`
                            : rec.recommendedDiscount?.toFixed(0)}
                        </span>
                      </div>
                      <div className="meta-item">
                        <span className="meta-label">预期销量增长</span>
                        <span className="meta-value" style={{ color: '#00ff88' }}>
                          +{rec.expectedSalesIncrease?.toFixed(1)}%
                        </span>
                      </div>
                      <div className="meta-item">
                        <span className="meta-label">预期ROI</span>
                        <span className="meta-value" style={{ color: '#00d4ff' }}>
                          {rec.expectedRoi?.toFixed(1)}%
                        </span>
                      </div>
                    </div>

                    {rec.targetSegments && rec.targetSegments.length > 0 && (
                      <div style={{ marginBottom: 12 }}>
                        <span style={{ color: '#8b9ab0', fontSize: 12, marginRight: 8 }}>目标群体:</span>
                        {rec.targetSegments.map((seg, i) => (
                          <Tag key={i} style={{ background: 'rgba(0, 212, 255, 0.2)', color: '#00d4ff' }}>
                            {seg}
                          </Tag>
                        ))}
                      </div>
                    )}

                    <div className="recommendation-reasoning">{rec.reasoning}</div>

                    <div style={{ marginTop: 12, display: 'flex', justifyContent: 'flex-end', gap: 8 }}>
                      {rec.isApproved ? (
                        <Tag icon={<CheckOutlined />} color="success">
                          已审批
                        </Tag>
                      ) : (
                        <Button
                          type="primary"
                          size="small"
                          icon={<CheckOutlined />}
                          onClick={(e) => {
                            e.stopPropagation()
                            handleApprove(rec.id)
                          }}
                        >
                          审批
                        </Button>
                      )}
                      {rec.isExecuted && (
                        <Tag icon={<CheckOutlined />} color="processing">
                          已执行
                        </Tag>
                      )}
                    </div>
                  </div>
                ))
              ) : (
                <div className="error-container" style={{ height: 400 }}>
                  <div style={{ fontSize: 48, marginBottom: 16 }}>📊</div>
                  <div style={{ color: '#8b9ab0', fontSize: 16, marginBottom: 8 }}>
                    暂无优化推荐
                  </div>
                  <div style={{ color: '#8b9ab0', fontSize: 14 }}>
                    点击"智能优化"按钮生成营销推荐
                  </div>
                </div>
              )}
            </Card>
          </Col>

          <Col span={8}>
            <Card
              className="chart-card"
              style={{ marginBottom: 16 }}
              title={<span className="chart-card-title">历史促销分析</span>}
            >
              {loadingHistory ? (
                <div className="loading-container" style={{ height: 200 }}>
                  <Spin size="small" />
                </div>
              ) : history?.length > 0 ? (
                <List
                  dataSource={history.slice(0, 5)}
                  renderItem={(item) => (
                    <List.Item>
                      <Card className="stats-card" style={{ padding: 12, marginBottom: 0 }}>
                        <div style={{ color: '#fff', fontWeight: 500, marginBottom: 8 }}>
                          {item.promotionName}
                        </div>
                        <Row gutter={8}>
                          <Col span={12}>
                            <div style={{ color: '#8b9ab0', fontSize: 12 }}>达成率</div>
                            <div style={{ color: item.achievementRate >= 1 ? '#00ff88' : '#ff6b6b' }}>
                              {(item.achievementRate * 100).toFixed(1)}%
                            </div>
                          </Col>
                          <Col span={12}>
                            <div style={{ color: '#8b9ab0', fontSize: 12 }}>ROI</div>
                            <div style={{ color: '#00d4ff' }}>{item.roi?.toFixed(1)}%</div>
                          </Col>
                        </Row>
                      </Card>
                    </List.Item>
                  )}
                />
              ) : (
                <div style={{ color: '#8b9ab0', textAlign: 'center', padding: 40 }}>
                  暂无历史数据
                </div>
              )}
            </Card>

            {selectedRecommendation && (
              <Card
                className="chart-card"
                title={
                  <span className="chart-card-title">
                    推荐详情
                    <Button
                      type="text"
                      size="small"
                      icon={<CloseOutlined />}
                      onClick={() => setSelectedRecommendation(null)}
                      style={{ float: 'right' }}
                    />
                  </span>
                }
              >
                <Descriptions column={1} size="small">
                  <Descriptions.Item label="推荐动作" labelStyle={{ color: '#8b9ab0' }}>
                    <span style={{ color: '#fff' }}>{selectedRecommendation.recommendedAction}</span>
                  </Descriptions.Item>
                  <Descriptions.Item label="折扣类型" labelStyle={{ color: '#8b9ab0' }}>
                    <Tag color="purple">{getDiscountTypeDisplay(selectedRecommendation.discountType)}</Tag>
                  </Descriptions.Item>
                  <Descriptions.Item label="推荐力度" labelStyle={{ color: '#8b9ab0' }}>
                    <span style={{ color: '#ffc107' }}>
                      {selectedRecommendation.discountType === '百分比折扣' ||
                      selectedRecommendation.discountType === '满减优惠'
                        ? `${selectedRecommendation.recommendedDiscount?.toFixed(0)}%`
                        : selectedRecommendation.discountType === '固定金额减免'
                        ? `¥${selectedRecommendation.recommendedDiscount?.toFixed(0)}`
                        : selectedRecommendation.recommendedDiscount?.toFixed(0)}
                    </span>
                  </Descriptions.Item>
                  <Descriptions.Item label="预期销量增长" labelStyle={{ color: '#8b9ab0' }}>
                    <span style={{ color: '#00ff88' }}>+{selectedRecommendation.expectedSalesIncrease?.toFixed(1)}%</span>
                  </Descriptions.Item>
                  <Descriptions.Item label="预期ROI" labelStyle={{ color: '#8b9ab0' }}>
                    <span style={{ color: '#00d4ff' }}>{selectedRecommendation.expectedRoi?.toFixed(1)}%</span>
                  </Descriptions.Item>
                  <Descriptions.Item label="置信度" labelStyle={{ color: '#8b9ab0' }}>
                    <Progress
                      percent={(selectedRecommendation.confidenceScore * 100).toFixed(0)}
                      size="small"
                      strokeColor="#00ff88"
                      trailColor="#2a3a5a"
                    />
                  </Descriptions.Item>
                </Descriptions>
              </Card>
            )}
          </Col>
        </Row>
      )}
    </Card>
  )
}

export default MarketingRecommendations
