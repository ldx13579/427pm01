import axios from 'axios'

const api = axios.create({
  baseURL: '/api',
  timeout: 30000,
  headers: {
    'Content-Type': 'application/json',
  },
})

api.interceptors.response.use(
  (response) => {
    if (response.data && response.data.success) {
      return response.data.data
    }
    return response.data
  },
  (error) => {
    console.error('API Error:', error)
    return Promise.reject(error)
  }
)

export const vegetableApi = {
  getAll: () => api.get('/vegetables'),
  getById: (id) => api.get(`/vegetables/${id}`),
  getByCategory: (category) => api.get(`/vegetables/category/${category}`),
  create: (data) => api.post('/vegetables', data),
  update: (id, data) => api.put(`/vegetables/${id}`, data),
  delete: (id) => api.delete(`/vegetables/${id}`),
}

export const predictionApi = {
  predictSales: (vegetableId, days = 7) => api.post(`/predictions/sales/${vegetableId}?days=${days}`),
  predictPrices: (vegetableId, days = 7) => api.post(`/predictions/prices/${vegetableId}?days=${days}`),
  getLatest: (vegetableId, type) => api.get(`/predictions/latest/${vegetableId}/${type}`),
  getAccuracy: (vegetableId, type, days = 30) => api.get(`/predictions/accuracy/${vegetableId}/${type}?days=${days}`),
  getHistorical: (vegetableId, type, days = 30) => api.get(`/predictions/historical/${vegetableId}/${type}?days=${days}`),
}

export const marketingApi = {
  optimize: (data) => api.post('/marketing/optimize', data),
  getHistory: (vegetableId) => api.get(`/marketing/history/${vegetableId}`),
  getChannels: (vegetableId) => api.get(`/marketing/channels/${vegetableId}`),
  getRecommendations: (vegetableId, limit = 10) => api.get(`/marketing/recommendations/${vegetableId}?limit=${limit}`),
  approveRecommendation: (id) => api.put(`/marketing/recommendations/${id}/approve`),
}

export const dashboardApi = {
  getHeatmap: (days = 7) => api.get(`/dashboard/heatmap?days=${days}`),
  getTrend: (vegetableId, type, days = 30) => api.get(`/dashboard/trend/${vegetableId}/${type}?days=${days}`),
  getROI: (days = 30) => api.get(`/dashboard/roi?days=${days}`),
  getRealTime: () => api.get('/dashboard/realtime'),
  getDrilldown: (vegetableId) => api.get(`/dashboard/drilldown/${vegetableId}`),
  runDataCollection: () => api.post('/dashboard/data-collection/run'),
  getCollectionStatus: () => api.get('/dashboard/data-collection/status'),
}

export default api
