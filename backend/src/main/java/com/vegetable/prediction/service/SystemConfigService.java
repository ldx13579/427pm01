package com.vegetable.prediction.service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.vegetable.prediction.config.AppConfigProperties;
import com.vegetable.prediction.entity.SystemConfig;
import com.vegetable.prediction.repository.SystemConfigRepository;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class SystemConfigService {
    
    private final SystemConfigRepository systemConfigRepository;
    private final AppConfigProperties appConfigProperties;
    private final CacheManager cacheManager;
    private final ObjectMapper objectMapper;
    
    private static final String CACHE_NAME = "systemConfig";
    private static final String PREFIX_ORIGIN_MARKETS = "arbitrage.origin_markets";
    private static final String PREFIX_DEST_MARKETS = "arbitrage.dest_markets";
    private static final String PREFIX_MARKET_REGION = "arbitrage.market_region.";
    private static final String KEY_THRESHOLD = "arbitrage.default_threshold_percent";
    private static final String KEY_ENABLED = "arbitrage.enabled";
    
    private static final List<String> DEFAULT_ORIGIN_MARKETS = Arrays.asList(
        "山东寿光", "河南商丘", "河北保定", "江苏徐州", "安徽合肥"
    );
    
    private static final List<String> DEFAULT_DEST_MARKETS = Arrays.asList(
        "北京新发地", "上海江桥", "广州江南", "深圳布吉", "杭州勾庄"
    );
    
    private static final Map<String, String> DEFAULT_MARKET_REGION_MAP = new HashMap<>();
    static {
        DEFAULT_MARKET_REGION_MAP.put("山东寿光", "华东");
        DEFAULT_MARKET_REGION_MAP.put("河南商丘", "华中");
        DEFAULT_MARKET_REGION_MAP.put("河北保定", "华北");
        DEFAULT_MARKET_REGION_MAP.put("江苏徐州", "华东");
        DEFAULT_MARKET_REGION_MAP.put("安徽合肥", "华东");
        DEFAULT_MARKET_REGION_MAP.put("北京新发地", "华北");
        DEFAULT_MARKET_REGION_MAP.put("上海江桥", "华东");
        DEFAULT_MARKET_REGION_MAP.put("广州江南", "华南");
        DEFAULT_MARKET_REGION_MAP.put("深圳布吉", "华南");
        DEFAULT_MARKET_REGION_MAP.put("杭州勾庄", "华东");
    }
    
    @PostConstruct
    public void init() {
        initializeDefaultConfigs();
    }
    
    @Transactional
    public void initializeDefaultConfigs() {
        log.info("Initializing default system configurations...");
        
        if (!systemConfigRepository.existsByConfigKey(KEY_ENABLED)) {
            saveConfig(KEY_ENABLED, "true", "BOOLEAN", "价格倒挂预警功能开关");
        }
        
        if (!systemConfigRepository.existsByConfigKey(KEY_THRESHOLD)) {
            saveConfig(KEY_THRESHOLD, "10", "NUMBER", "价格倒挂默认阈值(百分比)");
        }
        
        List<String> existingOriginMarkets = systemConfigRepository.findByConfigKeyPrefix(PREFIX_ORIGIN_MARKETS);
        if (existingOriginMarkets.isEmpty()) {
            for (int i = 0; i < DEFAULT_ORIGIN_MARKETS.size(); i++) {
                saveConfig(PREFIX_ORIGIN_MARKETS + "." + i, DEFAULT_ORIGIN_MARKETS.get(i), 
                    "STRING", "产地市场配置 - " + DEFAULT_ORIGIN_MARKETS.get(i));
            }
        }
        
        List<String> existingDestMarkets = systemConfigRepository.findByConfigKeyPrefix(PREFIX_DEST_MARKETS);
        if (existingDestMarkets.isEmpty()) {
            for (int i = 0; i < DEFAULT_DEST_MARKETS.size(); i++) {
                saveConfig(PREFIX_DEST_MARKETS + "." + i, DEFAULT_DEST_MARKETS.get(i), 
                    "STRING", "销地市场配置 - " + DEFAULT_DEST_MARKETS.get(i));
            }
        }
        
        for (Map.Entry<String, String> entry : DEFAULT_MARKET_REGION_MAP.entrySet()) {
            String key = PREFIX_MARKET_REGION + entry.getKey();
            if (!systemConfigRepository.existsByConfigKey(key)) {
                saveConfig(key, entry.getValue(), "STRING", 
                    "市场区域映射 - " + entry.getKey() + " -> " + entry.getValue());
            }
        }
        
        log.info("Default system configurations initialized.");
    }
    
    private SystemConfig saveConfig(String key, String value, String type, String description) {
        SystemConfig config = new SystemConfig();
        config.setConfigKey(key);
        config.setConfigValue(value);
        config.setConfigType(type);
        config.setDescription(description);
        config.setIsActive(true);
        config.setIsEncrypted(false);
        return systemConfigRepository.save(config);
    }
    
    @Cacheable(value = CACHE_NAME, key = "'originMarkets'")
    public List<String> getOriginMarkets() {
        List<String> dbMarkets = new ArrayList<>();
        
        List<SystemConfig> configs = systemConfigRepository.findByConfigKeyPrefix(PREFIX_ORIGIN_MARKETS);
        
        if (!configs.isEmpty()) {
            configs.sort(Comparator.comparing(SystemConfig::getConfigKey));
            for (SystemConfig config : configs) {
                if (config.getConfigValue() != null && !config.getConfigValue().trim().isEmpty()) {
                    dbMarkets.add(config.getConfigValue().trim());
                }
            }
        }
        
        if (!dbMarkets.isEmpty()) {
            log.debug("Loaded origin markets from database: {}", dbMarkets);
            return dbMarkets;
        }
        
        if (appConfigProperties.getArbitrage().getOriginMarkets() != null 
                && !appConfigProperties.getArbitrage().getOriginMarkets().isEmpty()) {
            log.debug("Loaded origin markets from application.yml: {}", 
                appConfigProperties.getArbitrage().getOriginMarkets());
            return appConfigProperties.getArbitrage().getOriginMarkets();
        }
        
        log.debug("Using default origin markets: {}", DEFAULT_ORIGIN_MARKETS);
        return DEFAULT_ORIGIN_MARKETS;
    }
    
    @Cacheable(value = CACHE_NAME, key = "'destMarkets'")
    public List<String> getDestMarkets() {
        List<String> dbMarkets = new ArrayList<>();
        
        List<SystemConfig> configs = systemConfigRepository.findByConfigKeyPrefix(PREFIX_DEST_MARKETS);
        
        if (!configs.isEmpty()) {
            configs.sort(Comparator.comparing(SystemConfig::getConfigKey));
            for (SystemConfig config : configs) {
                if (config.getConfigValue() != null && !config.getConfigValue().trim().isEmpty()) {
                    dbMarkets.add(config.getConfigValue().trim());
                }
            }
        }
        
        if (!dbMarkets.isEmpty()) {
            log.debug("Loaded dest markets from database: {}", dbMarkets);
            return dbMarkets;
        }
        
        if (appConfigProperties.getArbitrage().getDestMarkets() != null 
                && !appConfigProperties.getArbitrage().getDestMarkets().isEmpty()) {
            log.debug("Loaded dest markets from application.yml: {}", 
                appConfigProperties.getArbitrage().getDestMarkets());
            return appConfigProperties.getArbitrage().getDestMarkets();
        }
        
        log.debug("Using default dest markets: {}", DEFAULT_DEST_MARKETS);
        return DEFAULT_DEST_MARKETS;
    }
    
    @Cacheable(value = CACHE_NAME, key = "'marketRegionMap'")
    public Map<String, String> getMarketRegionMap() {
        Map<String, String> dbMap = new HashMap<>();
        
        List<SystemConfig> configs = systemConfigRepository.findByConfigKeyPrefix(PREFIX_MARKET_REGION);
        
        for (SystemConfig config : configs) {
            String key = config.getConfigKey().substring(PREFIX_MARKET_REGION.length());
            if (config.getConfigValue() != null && !config.getConfigValue().trim().isEmpty()) {
                dbMap.put(key, config.getConfigValue().trim());
            }
        }
        
        if (!dbMap.isEmpty()) {
            log.debug("Loaded market region map from database: {}", dbMap);
            return dbMap;
        }
        
        if (appConfigProperties.getArbitrage().getMarketRegionMap() != null 
                && !appConfigProperties.getArbitrage().getMarketRegionMap().isEmpty()) {
            log.debug("Loaded market region map from application.yml: {}", 
                appConfigProperties.getArbitrage().getMarketRegionMap());
            return appConfigProperties.getArbitrage().getMarketRegionMap();
        }
        
        log.debug("Using default market region map: {}", DEFAULT_MARKET_REGION_MAP);
        return DEFAULT_MARKET_REGION_MAP;
    }
    
    @Cacheable(value = CACHE_NAME, key = "'threshold'")
    public BigDecimal getDefaultThresholdPercent() {
        Optional<SystemConfig> config = systemConfigRepository.findByConfigKey(KEY_THRESHOLD);
        
        if (config.isPresent() && config.get().getConfigValue() != null) {
            try {
                BigDecimal value = new BigDecimal(config.get().getConfigValue().trim());
                log.debug("Loaded threshold from database: {}", value);
                return value;
            } catch (NumberFormatException e) {
                log.warn("Invalid threshold value in database: {}", config.get().getConfigValue());
            }
        }
        
        if (appConfigProperties.getArbitrage().getDefaultThresholdPercent() != null) {
            BigDecimal value = BigDecimal.valueOf(appConfigProperties.getArbitrage().getDefaultThresholdPercent());
            log.debug("Loaded threshold from application.yml: {}", value);
            return value;
        }
        
        log.debug("Using default threshold: 10");
        return BigDecimal.TEN;
    }
    
    @Cacheable(value = CACHE_NAME, key = "'enabled'")
    public boolean isArbitrageEnabled() {
        Optional<SystemConfig> config = systemConfigRepository.findByConfigKey(KEY_ENABLED);
        
        if (config.isPresent() && config.get().getConfigValue() != null) {
            String value = config.get().getConfigValue().trim().toLowerCase();
            boolean enabled = "true".equals(value) || "1".equals(value) || "yes".equals(value);
            log.debug("Loaded arbitrage enabled from database: {}", enabled);
            return enabled;
        }
        
        if (appConfigProperties.getArbitrage().getEnabled() != null) {
            log.debug("Loaded arbitrage enabled from application.yml: {}", 
                appConfigProperties.getArbitrage().getEnabled());
            return appConfigProperties.getArbitrage().getEnabled();
        }
        
        log.debug("Using default arbitrage enabled: true");
        return true;
    }
    
    @CacheEvict(value = CACHE_NAME, allEntries = true)
    public void refreshCache() {
        log.info("System configuration cache has been refreshed.");
    }
    
    public void refreshAllCaches() {
        refreshCache();
        
        Collection<String> cacheNames = cacheManager.getCacheNames();
        for (String cacheName : cacheNames) {
            Cache cache = cacheManager.getCache(cacheName);
            if (cache != null) {
                cache.clear();
                log.debug("Cleared cache: {}", cacheName);
            }
        }
        
        log.info("All caches have been refreshed.");
    }
    
    @Transactional
    public SystemConfig updateConfig(String key, String value) {
        Optional<SystemConfig> existing = systemConfigRepository.findByConfigKey(key);
        
        SystemConfig config;
        if (existing.isPresent()) {
            config = existing.get();
            config.setConfigValue(value);
            config.setUpdatedAt(LocalDateTime.now());
        } else {
            config = new SystemConfig();
            config.setConfigKey(key);
            config.setConfigValue(value);
            config.setConfigType("STRING");
            config.setIsActive(true);
            config.setIsEncrypted(false);
        }
        
        SystemConfig saved = systemConfigRepository.save(config);
        log.info("Updated system config: {} = {}", key, value);
        
        refreshCache();
        
        return saved;
    }
    
    @Transactional
    public void updateOriginMarkets(List<String> markets) {
        List<SystemConfig> existing = systemConfigRepository.findByConfigKeyPrefix(PREFIX_ORIGIN_MARKETS);
        systemConfigRepository.deleteAll(existing);
        
        for (int i = 0; i < markets.size(); i++) {
            saveConfig(PREFIX_ORIGIN_MARKETS + "." + i, markets.get(i), 
                "STRING", "产地市场配置 - " + markets.get(i));
        }
        
        log.info("Updated origin markets: {}", markets);
        refreshCache();
    }
    
    @Transactional
    public void updateDestMarkets(List<String> markets) {
        List<SystemConfig> existing = systemConfigRepository.findByConfigKeyPrefix(PREFIX_DEST_MARKETS);
        systemConfigRepository.deleteAll(existing);
        
        for (int i = 0; i < markets.size(); i++) {
            saveConfig(PREFIX_DEST_MARKETS + "." + i, markets.get(i), 
                "STRING", "销地市场配置 - " + markets.get(i));
        }
        
        log.info("Updated dest markets: {}", markets);
        refreshCache();
    }
    
    @Transactional
    public void updateMarketRegion(String market, String region) {
        String key = PREFIX_MARKET_REGION + market;
        updateConfig(key, region);
        log.info("Updated market region mapping: {} -> {}", market, region);
    }
    
    public Optional<SystemConfig> getConfig(String key) {
        return systemConfigRepository.findByConfigKey(key);
    }
    
    public List<SystemConfig> getAllConfigs() {
        return systemConfigRepository.findByIsActiveTrue();
    }
    
    public Map<String, Object> getConfigSummary() {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("arbitrageEnabled", isArbitrageEnabled());
        summary.put("defaultThresholdPercent", getDefaultThresholdPercent());
        summary.put("originMarkets", getOriginMarkets());
        summary.put("destMarkets", getDestMarkets());
        summary.put("marketRegionMap", getMarketRegionMap());
        return summary;
    }
}
