import React, { useMemo } from 'react'
import ReactECharts from 'echarts-for-react'
import { Card, Select, Radio, Spin, Alert } from 'antd'
import { useQuery } from 'react-query'
import { dashboardApi, predictionApi } from '../services/api'
import dayjs from 'dayjs'

const { Option } = Select

const TrendChart = ({ vegetableId, type = 'SALES', days = 30, title }) => {
  const { data, isLoading, error } = useQuery(
    ['trend', vegetableId, type, days],
    () => dashboardApi.getTrend(vegetableId, type, days),
    { enabled: !!vegetableId, refetchInterval: 300000 }
  )

  const { data: predictionData } = useQuery(
    ['prediction', vegetableId, type],
    () => predictionApi.getLatest(vegetableId, type),
    { enabled: !!vegetableId, staleTime: 600000 }
  )

  const option = useMemo(() => {
    if (!data || (!data.historicalData?.length && !data.predictedData?.length)) {
      return {
        title: {
          text: '暂无数据',
          left: 'center',
          top: 'center',
          textStyle: { color: '#8b9ab0' },
        },
      }
    }

    const historicalData = data.historicalData || []
    const predictedData = data.predictedData || []
    const lowerBound = data.lowerBound || []
    const upperBound = data.upperBound || []

    const allDates = [
      ...historicalData.map((d) => dayjs(d.time).format('YYYY-MM-DD')),
      ...predictedData.map((d) => dayjs(d.time).format('YYYY-MM-DD')),
    ]

    const historicalSeries = {
      name: '历史数据',
      type: 'line',
      smooth: true,
      symbol: 'circle',
      symbolSize: 6,
      lineStyle: {
        color: '#00d4ff',
        width: 2,
      },
      itemStyle: {
        color: '#00d4ff',
      },
      areaStyle: {
        color: {
          type: 'linear',
          x: 0,
          y: 0,
          x2: 0,
          y2: 1,
          colorStops: [
            { offset: 0, color: 'rgba(0, 212, 255, 0.3)' },
            { offset: 1, color: 'rgba(0, 212, 255, 0.05)' },
          ],
        },
      },
      data: historicalData.map((d) => ({
        name: dayjs(d.time).format('YYYY-MM-DD'),
        value: [dayjs(d.time).format('YYYY-MM-DD'), d.value],
      })),
    }

    const predictedSeries = {
      name: '预测数据',
      type: 'line',
      smooth: true,
      symbol: 'diamond',
      symbolSize: 8,
      lineStyle: {
        color: '#00ff88',
        width: 2,
        type: 'dashed',
      },
      itemStyle: {
        color: '#00ff88',
      },
      data: predictedData.map((d) => ({
        name: dayjs(d.time).format('YYYY-MM-DD'),
        value: [dayjs(d.time).format('YYYY-MM-DD'), d.value],
      })),
    }

    const boundSeries = []

    if (lowerBound.length > 0 && upperBound.length > 0) {
      boundSeries.push({
        name: '置信区间',
        type: 'line',
        lineStyle: {
          width: 0,
        },
        itemStyle: {
          color: 'transparent',
        },
        data: lowerBound.map((d) => ({
          name: dayjs(d.time).format('YYYY-MM-DD'),
          value: [dayjs(d.time).format('YYYY-MM-DD'), d.value],
        })),
      })

      boundSeries.push({
        name: '置信区间上界',
        type: 'line',
        lineStyle: {
          width: 0,
        },
        itemStyle: {
          color: 'transparent',
        },
        areaStyle: {
          color: 'rgba(0, 255, 136, 0.15)',
        },
        data: upperBound.map((d) => ({
          name: dayjs(d.time).format('YYYY-MM-DD'),
          value: [dayjs(d.time).format('YYYY-MM-DD'), d.value],
        })),
      })
    }

    return {
      backgroundColor: 'transparent',
      tooltip: {
        trigger: 'axis',
        axisPointer: {
          type: 'cross',
          label: {
            backgroundColor: '#1a2a4a',
          },
        },
        backgroundColor: 'rgba(15, 28, 45, 0.95)',
        borderColor: '#2a3a5a',
        textStyle: { color: '#fff' },
      },
      legend: {
        data: ['历史数据', '预测数据', '置信区间'],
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
        boundaryGap: false,
        data: allDates,
        axisLine: {
          lineStyle: { color: '#2a3a5a' },
        },
        axisLabel: {
          color: '#8b9ab0',
          rotate: 45,
        },
        splitLine: {
          show: false,
        },
      },
      yAxis: {
        type: 'value',
        axisLine: {
          show: false,
        },
        axisLabel: {
          color: '#8b9ab0',
        },
        splitLine: {
          lineStyle: {
            color: 'rgba(42, 58, 90, 0.5)',
          },
        },
      },
      series: [historicalSeries, ...boundSeries, predictedSeries],
    }
  }, [data, predictionData])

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
          <span className="chart-card-title">{title || (type === 'SALES' ? '销量趋势' : '价格趋势')}</span>
          <div className="selector-group">
            <Radio.Group defaultValue={type} buttonStyle="solid">
              <Radio.Button value="SALES">销量</Radio.Button>
              <Radio.Button value="PRICE">价格</Radio.Button>
            </Radio.Group>
            <Select value={days} style={{ width: 100 }}>
              <Option value={7}>7天</Option>
              <Option value={14}>14天</Option>
              <Option value={30}>30天</Option>
              <Option value={90}>90天</Option>
            </Select>
          </div>
        </div>
      }
    >
      <div className="trend-chart-container">
        <ReactECharts
          option={option}
          style={{ height: '100%', width: '100%' }}
          opts={{ renderer: 'canvas' }}
        />
      </div>
    </Card>
  )
}

export default TrendChart
