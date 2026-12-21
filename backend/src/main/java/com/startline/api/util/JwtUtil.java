package com.startline.api.util;

import com.fasterxml.jackson.core.type.TypeReference;
import com.startline.api.common.ApiResponse;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Logger;

/**
 * 轻量 JWT（HS256）工具：签发、校验、刷新令牌与注销黑名单。
 * 密钥优先读取环境变量 JWT_SECRET；未配置时每次启动生成随机密钥（重启后旧令牌失效）。
 */
public final class JwtUtil {

    public static final long ACCESS_TTL_SECONDS = 2 * 60 * 60L;
    public static final long REFRESH_TTL_SECONDS = 7 * 24 * 60 * 60L;

    private static final Logger LOG = Logger.getLogger(JwtUtil.class.getName());
    private static final byte[] SECRET = loadSecret();
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();
    private static final Map<String, Long> REVOKED = new ConcurrentHashMap<>();

    private JwtUtil() {
    }

    public record Token(String token, String jti, long expireAtSeconds) {
    }

    private static byte[] loadSecret() {
        String env = System.getenv("JWT_SECRET");
        if (env != null && env.trim().length() >= 16) {
            return env.trim().getBytes(StandardCharsets.UTF_8);
        }
        byte[] random = new byte[32];
        new SecureRandom().nextBytes(random);
        LOG.warning("JWT_SECRET 未配置，本次启动使用随机密钥；重启后需要重新登录");
        return random;
    }

    public static Token issue(long uid, int role, String type, long ttlSeconds) {
        long now = System.currentTimeMillis() / 1000L;
        String jti = UUID.randomUUID().toString().replace("-", "");
        long exp = now + ttlSeconds;
        try {
            Map<String, Object> header = new LinkedHashMap<>();
            header.put("alg", "HS256");
            header.put("typ", "JWT");
            Map<String, Object> payload = new LinkedHashMap<>();
            payload.put("uid", uid);
            payload.put("role", role);
            payload.put("type", type);
            payload.put("jti", jti);
            payload.put("iat", now);
            payload.put("exp", exp);
            String head = ENCODER.encodeToString(ApiResponse.MAPPER.writeValueAsBytes(header));
            String body = ENCODER.encodeToString(ApiResponse.MAPPER.writeValueAsBytes(payload));
            String content = head + "." + body;
            return new Token(content + "." + sign(content), jti, exp);
        } catch (Exception e) {
            throw new IllegalStateException("JWT 签发失败", e);
        }
    }

    /** 校验签名、算法与有效期；失败返回 null。 */
    public static Map<String, Object> parse(String token) {
        if (token == null || token.isBlank()) {
            return null;
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3) {
            return null;
        }
        try {
            String content = parts[0] + "." + parts[1];
            byte[] expected = sign(content).getBytes(StandardCharsets.UTF_8);
            byte[] actual = parts[2].getBytes(StandardCharsets.UTF_8);
            if (!MessageDigest.isEqual(expected, actual)) {
                return null;
            }
            Map<String, Object> header = ApiResponse.MAPPER.readValue(DECODER.decode(parts[0]),
                    new TypeReference<LinkedHashMap<String, Object>>() {
                    });
            if (!"HS256".equals(header.get("alg"))) {
                return null;
            }
            Map<String, Object> payload = ApiResponse.MAPPER.readValue(DECODER.decode(parts[1]),
                    new TypeReference<LinkedHashMap<String, Object>>() {
                    });
            Object expValue = payload.get("exp");
            if (!(expValue instanceof Number number)) {
                return null;
            }
            if (number.longValue() < System.currentTimeMillis() / 1000L) {
                return null;
            }
            return payload;
        } catch (Exception e) {
            return null;
        }
    }

    public static long uidOf(Map<String, Object> payload) {
        return ((Number) payload.get("uid")).longValue();
    }

    public static int roleOf(Map<String, Object> payload) {
        return ((Number) payload.get("role")).intValue();
    }

    public static String typeOf(Map<String, Object> payload) {
        return String.valueOf(payload.get("type"));
    }

    public static String jtiOf(Map<String, Object> payload) {
        Object value = payload == null ? null : payload.get("jti");
        return value == null ? null : String.valueOf(value);
    }

    public static long expOf(Map<String, Object> payload) {
        return ((Number) payload.get("exp")).longValue();
    }

    public static void revoke(String jti, long expireAtSeconds) {
        long now = System.currentTimeMillis() / 1000L;
        if (jti != null && expireAtSeconds > now) {
            REVOKED.put(jti, expireAtSeconds);
            REVOKED.entrySet().removeIf(entry -> entry.getValue() < now);
        }
    }

    public static void revokePayload(Map<String, Object> payload) {
        if (payload != null) {
            revoke(jtiOf(payload), expOf(payload));
        }
    }

    public static boolean isRevoked(String jti) {
        if (jti == null) {
            return false;
        }
        Long expireAt = REVOKED.get(jti);
        return expireAt != null && expireAt >= System.currentTimeMillis() / 1000L;
    }

    private static String sign(String content) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET, "HmacSHA256"));
        return ENCODER.encodeToString(mac.doFinal(content.getBytes(StandardCharsets.UTF_8)));
    }
}
