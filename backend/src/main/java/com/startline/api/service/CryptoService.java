package com.startline.api.service;

import javax.crypto.Cipher;
import javax.crypto.spec.OAEPParameterSpec;
import javax.crypto.spec.PSource;
import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.spec.MGF1ParameterSpec;
import java.util.Base64;

/**
 * 登录/注册密码传输加密：RSA-2048 OAEP(SHA-256)。
 * 前端使用公钥加密密码，后端解密后再做盐值 SHA-256 校验与存储，网络中不出现明文密码。
 * 每次应用启动生成新密钥对，重启后前端需重新获取公钥。
 */
public class CryptoService {

    private static final String TRANSFORMATION = "RSA/ECB/OAEPPadding";
    private static final OAEPParameterSpec OAEP_SPEC = new OAEPParameterSpec(
            "SHA-256", "MGF1", MGF1ParameterSpec.SHA256, PSource.PSpecified.DEFAULT);

    private final KeyPair keyPair;
    private final String publicKeyBase64;

    public CryptoService() {
        try {
            KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
            generator.initialize(2048);
            this.keyPair = generator.generateKeyPair();
            this.publicKeyBase64 = Base64.getEncoder().encodeToString(keyPair.getPublic().getEncoded());
        } catch (Exception e) {
            throw new IllegalStateException("初始化密码加密密钥失败", e);
        }
    }

    public String publicKeyBase64() {
        return publicKeyBase64;
    }

    /** 解密前端传来的 Base64 密文；格式错误或密钥不匹配时返回 null。 */
    public String decrypt(String cipherTextBase64) {
        if (cipherTextBase64 == null || cipherTextBase64.isBlank()) {
            return null;
        }
        try {
            byte[] cipherBytes = Base64.getDecoder().decode(cipherTextBase64.trim());
            Cipher cipher = Cipher.getInstance(TRANSFORMATION);
            cipher.init(Cipher.DECRYPT_MODE, keyPair.getPrivate(), OAEP_SPEC);
            byte[] plain = cipher.doFinal(cipherBytes);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (Exception e) {
            return null;
        }
    }
}
