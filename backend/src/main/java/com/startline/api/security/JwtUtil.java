package com.startline.api.security;

import com.startline.api.common.ApiResponse;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** 轻量 JWT（HS256）工具：签发、校验、刷新令牌与注销黑名单。 */
public final class JwtUtil {

    public static final long ACCESS_TTL_SECONDS = 2 * 60 * 60L;
    public static final long REFRESH_TTL_SECONDS = 7 * 24 * 60 * 60L;
    private static final String SECRET = System.getenv().getOrDefault("JWT_SECRET", "startline-local-dev-secret");
    private static final Base64.Encoder ENCODER = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder DECODER = Base64.getUrlDecoder();
    private static final Map<String, Long> REVOKED = new ConcurrentHashMap<>();

    private JwtUtil() {
    }

    public static Map<String, Object> issue(long uid, int role, String type, long ttlSeconds) {
        long now = System.currentTimeMillis() / 1000L;
        Map<String, Object> header = new LinkedHashMap<>();
        header.put("alg", "HS256");
        header.put("typ", "JWT");
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("uid", uid);
        payload.put("role", role);
        payload.put("type", type);
        payload.put("jti", UUID.randomUUID().toString().replace("-", ""));
        payload.put("iat", now);
        payload.put("exp", now + ttlSeconds);
        try {
            String head = ENCODER.encodeToString(ApiResponse.MAPPER.writeValueAsBytes(header));
            String body = ENCODER.encodeToString(ApiResponse.MAPPER.writeValueAsBytes(payload));
            String content = head + "." + body;
            return payloadWithToken(content + "." + sign(content), payload);
        } catch (Exception e) {
            throw new IllegalStateException("JWT 签发失败", e);
        }
    }

    private static Map<String, Object> payloadWithToken(String token, Map<String, Object> payload) {
        Map<String, Object> result = new LinkedHashMap<>(payload);
        result.put("token", token);
        return result;
    }

    private static String sign(String content) throws Exception {
        Mac mac = Mac.getInstance("HmacSHA256");
        mac.init(new SecretKeySpec(SECRET.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
        return ENCODER.encodeToString(mac.doFinal(content.getBytes(StandardCharsets.UTF_8)));
    }

    /** 校验签名与有效期，失败返回 null。 */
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
            Map<String, Object> payload = ApiResponse.MAPPER.readValue(DECODER.decode(parts[1]),
                    new com.fasterxml.jackson.core.type.TypeReference<LinkedHashMap<String, Object>>() {
                    });
            long exp = ((Number) payload.get("exp")).longValue();
            if (exp < System.currentTimeMillis() / 1000L) {
                return null;
            }
            return payload;
        } catch (Exception e) {
            return null;
        }
    }

    public static String tokenOf(Map<String, Object> issued) {
        return String.valueOf(issued.get("token"));
    }

    public static String jtiOf(Map<String, Object> payload) {
        Object jti = payload == null ? null : payload.get("jti");
        return jti == null ? null : String.valueOf(jti);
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

    public static void revoke(String jti, long expSeconds) {
        if (jti != null && expSeconds > System.currentTimeMillis() / 1000L) {
            REVOKED.put(jti, expSeconds);
            REVOKED.entrySet().removeIf(entry -> entry.getValue() < System.currentTimeMillis() / 1000L);
        }
    }

    public static void revokePayload(Map<String, Object> payload) {
        if (payload != null) {
            revoke(jtiOf(payload), ((Number) payload.get("exp")).longValue());
        }
    }

    public static boolean isRevoked(String jti) {
        Long exp = jti == null ? null : REVOKED.get(jti);
        return exp != null && exp >= System.currentTimeMillis() / 1000L;
    }

    public static String sha256(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (Exception e) {
            throw new IllegalStateException("SHA-256 不可用", e);
        }
    }
}
