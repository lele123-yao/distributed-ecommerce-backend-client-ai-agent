package com.mall.ip;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.mall.config.properties.IpProperties;
import jakarta.annotation.PostConstruct;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;
import org.lionsoul.ip2region.xdb.Searcher;
import org.springframework.core.io.Resource;
import org.springframework.core.io.ResourceLoader;
import org.springframework.stereotype.Service;
import org.springframework.util.StreamUtils;

import java.io.InputStream;
import java.net.InetAddress;
import java.util.concurrent.TimeUnit;

/**
 * IP 属地解析：
 * 1. 优先使用本地离线 IP 库（GeoIP 思路，ip2region xdb），性能高、无外部依赖；
 * 2. 本地库未命中/解析异常时，降级调用淘宝公开 IP 接口；
 * 3. 外部接口设置超时时间与异常捕获，任何异常都只返回“未知”，绝不阻塞登录主流程。
 */
@Slf4j
@Service
public class IpLocationService {

    private final IpProperties ipProperties;
    private final ResourceLoader resourceLoader;
    private final Cache<String, String> locationCache = Caffeine.newBuilder()
            .maximumSize(5000)
            .expireAfterWrite(1, TimeUnit.DAYS)
            .build();

    private Searcher searcher;

    public IpLocationService(IpProperties ipProperties, ResourceLoader resourceLoader) {
        this.ipProperties = ipProperties;
        this.resourceLoader = resourceLoader;
    }

    @PostConstruct
    public void init() {
        try {
            Resource resource = resourceLoader.getResource(ipProperties.getXdbPath());
            if (!resource.exists()) {
                log.warn("本地 IP 库不存在，将只使用淘宝接口兜底：{}", ipProperties.getXdbPath());
                return;
            }
            try (InputStream inputStream = resource.getInputStream()) {
                byte[] buffer = StreamUtils.copyToByteArray(inputStream);
                this.searcher = Searcher.newWithBuffer(buffer);
                log.info("本地 IP 库加载成功，大小 {} KB", buffer.length / 1024);
            }
        } catch (Exception e) {
            log.warn("本地 IP 库加载失败，将使用淘宝接口兜底", e);
        }
    }

    public String resolve(String ip) {
        if (StrUtil.isBlank(ip)) {
            return "未知";
        }
        String cached = locationCache.getIfPresent(ip);
        if (cached != null) {
            return cached;
        }
        String location;
        if (isInternalIp(ip)) {
            location = "内网IP";
        } else {
            location = resolveByLocal(ip);
            if (StrUtil.isBlank(location) || "未知".equals(location)) {
                location = resolveByTaobao(ip);
            }
        }
        if (StrUtil.isBlank(location)) {
            location = "未知";
        }
        locationCache.put(ip, location);
        return location;
    }

    /**
     * 本地库解析，返回如：广东省 深圳市
     */
    private String resolveByLocal(String ip) {
        if (searcher == null) {
            return null;
        }
        try {
            String region = searcher.search(ip);
            if (StrUtil.isBlank(region) || region.contains("0|0|0")) {
                return null;
            }
            // 格式：国家|区域|省份|城市|ISP
            String[] parts = region.split("\\|");
            String country = parts.length > 0 ? parts[0] : "";
            String province = parts.length > 2 ? parts[2] : "";
            String city = parts.length > 3 ? parts[3] : "";
            StringBuilder sb = new StringBuilder();
            if (StrUtil.isNotBlank(country) && !"中国".equals(country)) {
                sb.append(country);
            }
            if (StrUtil.isNotBlank(province)) {
                sb.append(province);
            }
            if (StrUtil.isNotBlank(city) && !"0".equals(city)) {
                sb.append(" ").append(city);
            }
            return sb.length() == 0 ? null : sb.toString();
        } catch (Exception e) {
            log.warn("本地 IP 库解析失败，ip={}", ip, e);
            return null;
        }
    }

    /**
     * 淘宝公开接口兜底：严格限制超时，异常不影响登录
     */
    private String resolveByTaobao(String ip) {
        try {
            String url = ipProperties.getTaobaoUrl() + "?ip=" + ip;
            String body = HttpUtil.createGet(url)
                    .timeout(ipProperties.getTimeoutMs())
                    .execute()
                    .body();
            if (StrUtil.isBlank(body)) {
                return null;
            }
            JSONObject json = JSONUtil.parseObj(body);
            if (json.getInt("code", 1) != 0) {
                return null;
            }
            JSONObject data = json.getJSONObject("data");
            if (data == null) {
                return null;
            }
            String country = data.getStr("country");
            String region = data.getStr("region");
            String city = data.getStr("city");
            StringBuilder sb = new StringBuilder();
            if (StrUtil.isNotBlank(country) && !"中国".equals(country)) {
                sb.append(country);
            }
            if (StrUtil.isNotBlank(region)) {
                sb.append(region);
            }
            if (StrUtil.isNotBlank(city)) {
                sb.append(" ").append(city);
            }
            return sb.length() == 0 ? null : sb.toString();
        } catch (Exception e) {
            log.debug("淘宝 IP 接口解析失败，降级为未知，ip={}", ip);
            return null;
        }
    }

    private boolean isInternalIp(String ip) {
        try {
            InetAddress address = InetAddress.getByName(ip);
            return address.isLoopbackAddress() || address.isSiteLocalAddress() || address.isAnyLocalAddress();
        } catch (Exception e) {
            return true;
        }
    }

    /**
     * 从请求头中解析真实客户端 IP
     */
    public String getClientIp(HttpServletRequest request) {
        String[] headers = {"X-Forwarded-For", "X-Real-IP", "Proxy-Client-IP", "WL-Proxy-Client-IP"};
        for (String header : headers) {
            String value = request.getHeader(header);
            if (StrUtil.isNotBlank(value) && !"unknown".equalsIgnoreCase(value)) {
                return value.split(",")[0].trim();
            }
        }
        return request.getRemoteAddr();
    }
}
