import React, { useMemo } from 'react'
import ReactECharts from 'echarts-for-react'
import { Card, Select, Spin, Alert } from 'antd'
import { useQuery } from 'react-query'
import { dashboardApi } from '../services/api'

const { Option } = Select

const SalesHeatmap = ({ days = 7, onRegionClick }) => {
  const { data, isLoading, error } = useQuery(
    ['heatmap', days],
    () => dashboardApi.getHeatmap(days),
    { refetchInterval: 60000 }
  )

  const option = useMemo(() => {
    if (!data || data.length === 0) {
      return {
        title: {
          text: '暂无数据',
          left: 'center',
          top: 'center',
          textStyle: { color: '#8b9ab0' },
        },
      }
    }

    const maxValue = Math.max(...data.map((item) => parseFloat(item.value || item.salesAmount || 0)))

    return {
      backgroundColor: 'transparent',
      tooltip: {
        trigger: 'item',
        formatter: (params) => {
          if (params.data && params.data.value) {
            const item = data.find((d) => d.regionName === params.name)
            return `
              <div style="font-size: 14px;">
                <strong>${params.name}</strong><br/>
                销售额: ¥${item?.salesAmount?.toLocaleString() || params.value[2]}<br/>
                销量: ${item?.salesQuantity?.toLocaleString() || '-'} 公斤<br/>
                订单数: ${item?.orderCount || '-'} 单
              </div>
            `
          }
          return params.name
        },
        backgroundColor: 'rgba(15, 28, 45, 0.95)',
        borderColor: '#2a3a5a',
        textStyle: { color: '#fff' },
      },
      visualMap: {
        min: 0,
        max: maxValue,
        left: 'left',
        top: 'bottom',
        text: ['高', '低'],
        textStyle: { color: '#8b9ab0' },
        inRange: {
          color: ['#00d4ff', '#00ff88', '#ffc107', '#ff6b6b'],
        },
        calculable: true,
      },
      geo: {
        map: 'china',
        roam: true,
        zoom: 1.2,
        center: [104.114129, 35.550339],
        label: {
          emphasis: {
            show: false,
          },
        },
        itemStyle: {
          normal: {
            areaColor: '#1a2a4a',
            borderColor: '#2a3a5a',
          },
          emphasis: {
            areaColor: '#2a3a5a',
          },
        },
      },
      series: [
        {
          name: '销售热力',
          type: 'scatter',
          coordinateSystem: 'geo',
          symbolSize: (val) => {
            const size = (val[2] / maxValue) * 40 + 10
            return Math.min(size, 50)
          },
          data: data.map((item) => ({
            name: item.regionName || item.regionCode,
            value: [
              item.longitude || 116.4074,
              item.latitude || 39.9042,
              parseFloat(item.value || item.salesAmount || 0),
            ],
            itemStyle: {
              color: '#00d4ff',
            },
          })),
          encode: {
            value: 2,
          },
        },
        {
          name: '销售热力(效果)',
          type: 'effectScatter',
          coordinateSystem: 'geo',
          symbolSize: (val) => {
            const size = (val[2] / maxValue) * 20 + 5
            return Math.min(size, 25)
          },
          data: data
            .filter((item) => parseFloat(item.value || item.salesAmount || 0) > maxValue * 0.5)
            .map((item) => ({
              name: item.regionName || item.regionCode,
              value: [
                item.longitude || 116.4074,
                item.latitude || 39.9042,
                parseFloat(item.value || item.salesAmount || 0),
              ],
            })),
          encode: {
            value: 2,
          },
          rippleEffect: {
            brushType: 'stroke',
          },
          itemStyle: {
            color: '#00ff88',
            shadowBlur: 10,
            shadowColor: '#00ff88',
          },
        },
      ],
    }
  }, [data])

  const onEvents = useMemo(() => ({
    click: (params) => {
      if (params.componentType === 'series' && onRegionClick) {
        const item = data?.find((d) => d.regionName === params.name)
        if (item) {
          onRegionClick(item)
        }
      }
    },
  }), [data, onRegionClick])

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

  return (
    <Card
      className="chart-card"
      title={
        <div className="chart-card-header">
          <span className="chart-card-title">销售热力图</span>
          <Select value={days} style={{ width: 120 }}>
            <Option value={7}>近7天</Option>
            <Option value={14}>近14天</Option>
            <Option value={30}>近30天</Option>
          </Select>
        </div>
      }
    >
      <div className="heatmap-container">
        <ReactECharts
          option={option}
          onEvents={onEvents}
          style={{ height: '100%', width: '100%' }}
          opts={{ renderer: 'canvas' }}
        />
      </div>
    </Card>
  )
}

export default SalesHeatmap
