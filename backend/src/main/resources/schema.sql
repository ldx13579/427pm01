-- 蔬菜营销管理预测系统 - 数据库初始化脚本

-- 创建扩展
CREATE EXTENSION IF NOT EXISTS "uuid-ossp";

-- 蔬菜品种表
CREATE TABLE IF NOT EXISTS vegetables (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(50) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    category VARCHAR(50),
    unit VARCHAR(20),
    freshness_days INTEGER,
    origin_region VARCHAR(50),
    optimal_temp_min DECIMAL(5, 1),
    optimal_temp_max DECIMAL(5, 1),
    is_active BOOLEAN DEFAULT TRUE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 市场价格表
CREATE TABLE IF NOT EXISTS market_prices (
    id BIGSERIAL PRIMARY KEY,
    vegetable_id BIGINT NOT NULL,
    market VARCHAR(100) NOT NULL,
    price_date DATE NOT NULL,
    opening_price DECIMAL(10, 2),
    closing_price DECIMAL(10, 2),
    highest_price DECIMAL(10, 2),
    lowest_price DECIMAL(10, 2),
    avg_price DECIMAL(10, 2),
    volume_quantity DOUBLE PRECISION,
    unit VARCHAR(20),
    data_source VARCHAR(50),
    is_cleaned BOOLEAN DEFAULT FALSE,
    cleaning_notes TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(vegetable_id, market, price_date)
);

-- 销售数据表
CREATE TABLE IF NOT EXISTS sales_data (
    id BIGSERIAL PRIMARY KEY,
    vegetable_id BIGINT NOT NULL,
    sale_time TIMESTAMP NOT NULL,
    quantity DECIMAL(10, 2),
    unit_price DECIMAL(10, 2),
    amount DECIMAL(10, 2),
    unit VARCHAR(20),
    channel_code VARCHAR(50),
    channel_name VARCHAR(100),
    region_code VARCHAR(50),
    region_name VARCHAR(100),
    customer_id VARCHAR(100),
    is_promotion BOOLEAN DEFAULT FALSE,
    promotion_id BIGINT,
    data_source VARCHAR(50),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 气象数据表
CREATE TABLE IF NOT EXISTS weather_data (
    id BIGSERIAL PRIMARY KEY,
    region_code VARCHAR(50) NOT NULL,
    region_name VARCHAR(100),
    weather_date DATE NOT NULL,
    temp_high DECIMAL(5, 1),
    temp_low DECIMAL(5, 1),
    temp_avg DECIMAL(5, 1),
    weather_condition VARCHAR(50),
    humidity DECIMAL(5, 1),
    wind_speed DECIMAL(5, 1),
    wind_direction VARCHAR(20),
    precipitation DECIMAL(5, 1),
    data_source VARCHAR(50),
    is_cleaned BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    UNIQUE(region_code, weather_date)
);

-- 节假日信息表
CREATE TABLE IF NOT EXISTS holiday_info (
    id BIGSERIAL PRIMARY KEY,
    holiday_date DATE NOT NULL UNIQUE,
    holiday_name VARCHAR(100) NOT NULL,
    holiday_type VARCHAR(50),
    is_weekend BOOLEAN,
    is_holiday BOOLEAN,
    is_workday BOOLEAN,
    is_peak_day BOOLEAN,
    week_num INTEGER,
    month_num INTEGER,
    year_num INTEGER,
    day_of_week INTEGER,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 物流成本表
CREATE TABLE IF NOT EXISTS logistics_cost (
    id BIGSERIAL PRIMARY KEY,
    origin_region VARCHAR(50) NOT NULL,
    dest_region VARCHAR(50) NOT NULL,
    cost_date DATE NOT NULL,
    transport_type VARCHAR(20),
    cost_per_kg DECIMAL(10, 2),
    cost_per_cubic DECIMAL(10, 2),
    estimated_time_hours INTEGER,
    fuel_surcharge DECIMAL(10, 2),
    cold_chain_cost DECIMAL(10, 2),
    data_source VARCHAR(50),
    is_cleaned BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 预测结果表
CREATE TABLE IF NOT EXISTS prediction_results (
    id BIGSERIAL PRIMARY KEY,
    vegetable_id BIGINT NOT NULL,
    prediction_type VARCHAR(20) NOT NULL,
    prediction_date DATE NOT NULL,
    target_date DATE NOT NULL,
    predicted_value DECIMAL(15, 4),
    lower_bound DECIMAL(15, 4),
    upper_bound DECIMAL(15, 4),
    confidence_level DECIMAL(5, 2),
    model_name VARCHAR(50),
    model_version VARCHAR(20),
    trend_direction VARCHAR(20),
    seasonality_factor DECIMAL(10, 4),
    actual_value DECIMAL(15, 4),
    error_rate DECIMAL(10, 4),
    is_verified BOOLEAN DEFAULT FALSE,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 促销历史表
CREATE TABLE IF NOT EXISTS promotion_history (
    id BIGSERIAL PRIMARY KEY,
    promotion_name VARCHAR(200) NOT NULL,
    vegetable_id BIGINT,
    channel_code VARCHAR(50),
    start_time TIMESTAMP NOT NULL,
    end_time TIMESTAMP NOT NULL,
    discount_type VARCHAR(50),
    discount_value DECIMAL(10, 2),
    original_price DECIMAL(10, 2),
    promotion_price DECIMAL(10, 2),
    target_sales_qty INTEGER,
    actual_sales_qty INTEGER,
    total_revenue DECIMAL(15, 2),
    roi DECIMAL(10, 2),
    inventory_before INTEGER,
    inventory_after INTEGER,
    inventory_turnover_rate DECIMAL(10, 2),
    status VARCHAR(20),
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 营销推荐表
CREATE TABLE IF NOT EXISTS marketing_recommendations (
    id BIGSERIAL PRIMARY KEY,
    vegetable_id BIGINT NOT NULL,
    channel_code VARCHAR(50),
    recommendation_type VARCHAR(50),
    recommended_action TEXT,
    discount_type VARCHAR(50),
    recommended_discount DECIMAL(10, 2),
    recommended_start_time TIMESTAMP,
    recommended_end_time TIMESTAMP,
    recommended_quantity INTEGER,
    expected_sales_increase DECIMAL(10, 2),
    expected_roi DECIMAL(10, 2),
    confidence_score DECIMAL(10, 2),
    algorithm_used VARCHAR(100),
    reasoning TEXT,
    is_approved BOOLEAN DEFAULT FALSE,
    is_executed BOOLEAN DEFAULT FALSE,
    execution_id BIGINT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 价格倒挂预警表
CREATE TABLE IF NOT EXISTS price_arbitrage_alerts (
    id BIGSERIAL PRIMARY KEY,
    vegetable_id BIGINT NOT NULL,
    vegetable_name VARCHAR(100),
    origin_region VARCHAR(50),
    dest_region VARCHAR(50),
    origin_market VARCHAR(100),
    dest_market VARCHAR(100),
    origin_price DECIMAL(10, 2),
    dest_price DECIMAL(10, 2),
    price_spread DECIMAL(10, 2),
    spread_percent DECIMAL(5, 2),
    threshold_percent DECIMAL(5, 2),
    alert_date DATE,
    alert_level VARCHAR(20),
    is_resolved BOOLEAN DEFAULT FALSE,
    resolved_at TIMESTAMP,
    recommended_action TEXT,
    notes TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 库存批次表
CREATE TABLE IF NOT EXISTS inventory_lots (
    id BIGSERIAL PRIMARY KEY,
    vegetable_id BIGINT NOT NULL,
    vegetable_name VARCHAR(100),
    lot_number VARCHAR(100) UNIQUE,
    initial_quantity DECIMAL(10, 2),
    current_quantity DECIMAL(10, 2),
    unit VARCHAR(20),
    purchase_price DECIMAL(10, 2),
    supplier VARCHAR(100),
    origin_region VARCHAR(50),
    received_date DATE,
    expiry_date DATE,
    freshness_days INTEGER,
    remaining_days INTEGER,
    freshness_percent DECIMAL(5, 2),
    storage_location VARCHAR(100),
    lot_status VARCHAR(20),
    priority_score DECIMAL(5, 2),
    is_expired BOOLEAN DEFAULT FALSE,
    is_depleted BOOLEAN DEFAULT FALSE,
    depleted_date DATE,
    loss_quantity DECIMAL(10, 2) DEFAULT 0,
    notes TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 天气敏感性分析表
CREATE TABLE IF NOT EXISTS weather_sensitivity (
    id BIGSERIAL PRIMARY KEY,
    vegetable_id BIGINT NOT NULL,
    vegetable_name VARCHAR(100),
    region_code VARCHAR(50),
    temp_sensitivity DECIMAL(10, 4),
    temp_correlation DECIMAL(10, 4),
    precipitation_sensitivity DECIMAL(10, 4),
    precipitation_correlation DECIMAL(10, 4),
    humidity_sensitivity DECIMAL(10, 4),
    humidity_correlation DECIMAL(10, 4),
    wind_sensitivity DECIMAL(10, 4),
    wind_correlation DECIMAL(10, 4),
    optimal_temp_min DECIMAL(5, 1),
    optimal_temp_max DECIMAL(5, 1),
    sample_days INTEGER,
    confidence_level DECIMAL(5, 2),
    last_analyzed_date DATE,
    seasonal_factor_spring DECIMAL(10, 4),
    seasonal_factor_summer DECIMAL(10, 4),
    seasonal_factor_autumn DECIMAL(10, 4),
    seasonal_factor_winter DECIMAL(10, 4),
    extreme_temp_impact DECIMAL(10, 4),
    heavy_rain_impact DECIMAL(10, 4),
    analysis_notes TEXT,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

-- 创建索引
CREATE INDEX IF NOT EXISTS idx_vegetables_code ON vegetables(code);
CREATE INDEX IF NOT EXISTS idx_market_prices_vegetable ON market_prices(vegetable_id);
CREATE INDEX IF NOT EXISTS idx_market_prices_date ON market_prices(price_date);
CREATE INDEX IF NOT EXISTS idx_sales_data_vegetable ON sales_data(vegetable_id);
CREATE INDEX IF NOT EXISTS idx_sales_data_time ON sales_data(sale_time);
CREATE INDEX IF NOT EXISTS idx_sales_data_channel ON sales_data(channel_code);
CREATE INDEX IF NOT EXISTS idx_sales_data_region ON sales_data(region_code);
CREATE INDEX IF NOT EXISTS idx_weather_data_region ON weather_data(region_code);
CREATE INDEX IF NOT EXISTS idx_weather_data_date ON weather_data(weather_date);
CREATE INDEX IF NOT EXISTS idx_holiday_info_date ON holiday_info(holiday_date);
CREATE INDEX IF NOT EXISTS idx_prediction_results_vegetable ON prediction_results(vegetable_id);
CREATE INDEX IF NOT EXISTS idx_prediction_results_target ON prediction_results(target_date);
CREATE INDEX IF NOT EXISTS idx_prediction_results_type ON prediction_results(prediction_type);
CREATE INDEX IF NOT EXISTS idx_promotion_history_vegetable ON promotion_history(vegetable_id);
CREATE INDEX IF NOT EXISTS idx_promotion_history_time ON promotion_history(start_time);
CREATE INDEX IF NOT EXISTS idx_marketing_recommendations_vegetable ON marketing_recommendations(vegetable_id);

-- 新增表索引
CREATE INDEX IF NOT EXISTS idx_price_arbitrage_vegetable ON price_arbitrage_alerts(vegetable_id);
CREATE INDEX IF NOT EXISTS idx_price_arbitrage_date ON price_arbitrage_alerts(alert_date);
CREATE INDEX IF NOT EXISTS idx_price_arbitrage_resolved ON price_arbitrage_alerts(is_resolved);
CREATE INDEX IF NOT EXISTS idx_inventory_lots_vegetable ON inventory_lots(vegetable_id);
CREATE INDEX IF NOT EXISTS idx_inventory_lots_expiry ON inventory_lots(expiry_date);
CREATE INDEX IF NOT EXISTS idx_inventory_lots_status ON inventory_lots(lot_status);
CREATE INDEX IF NOT EXISTS idx_inventory_lots_depleted ON inventory_lots(is_depleted);
CREATE INDEX IF NOT EXISTS idx_weather_sensitivity_vegetable ON weather_sensitivity(vegetable_id);
CREATE INDEX IF NOT EXISTS idx_weather_sensitivity_region ON weather_sensitivity(region_code);

-- 插入初始蔬菜品种数据 (更新为包含保鲜期和最优温度)
INSERT INTO vegetables (code, name, category, unit, freshness_days, optimal_temp_min, optimal_temp_max, is_active) VALUES
('VEG001', '西红柿', '茄果类', '公斤', 5, 12, 20, TRUE),
('VEG002', '黄瓜', '瓜类', '公斤', 7, 10, 15, TRUE),
('VEG003', '茄子', '茄果类', '公斤', 5, 13, 21, TRUE),
('VEG004', '白菜', '叶菜类', '公斤', 3, 0, 10, TRUE),
('VEG005', '萝卜', '根茎类', '公斤', 14, 0, 8, TRUE),
('VEG006', '土豆', '根茎类', '公斤', 30, 2, 6, TRUE),
('VEG007', '青椒', '茄果类', '公斤', 5, 10, 18, TRUE),
('VEG008', '豆角', '豆类', '公斤', 4, 8, 15, TRUE),
('VEG009', '菠菜', '叶菜类', '公斤', 3, 0, 10, TRUE),
('VEG010', '芹菜', '叶菜类', '公斤', 5, 0, 12, TRUE),
('VEG011', '韭菜', '叶菜类', '公斤', 7, 0, 15, TRUE),
('VEG012', '冬瓜', '瓜类', '公斤', 14, 10, 20, TRUE),
('VEG013', '南瓜', '瓜类', '公斤', 30, 12, 22, TRUE),
('VEG014', '苦瓜', '瓜类', '公斤', 5, 10, 18, TRUE),
('VEG015', '洋葱', '根茎类', '公斤', 60, 0, 10, TRUE);
