package com.aegissql.service.impl;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import com.aegissql.service.DatasourceCredentialCryptoService;

@Service
public class DatasourceCredentialCryptoServiceImpl
        implements DatasourceCredentialCryptoService {

    private static final String ALGORITHM = "AES/GCM/NoPadding";
    private static final String VERSION = "v1";

    private static final int IV_LENGTH = 12;
    private static final int TAG_LENGTH = 128;

    private final SecretKeySpec secretKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public DatasourceCredentialCryptoServiceImpl(
            @Value("${aegissql.security.datasource-encryption-key}")
            String base64Key) {

        byte[] keyBytes;

        try {
            keyBytes = Base64.getDecoder().decode(base64Key);
        } catch (IllegalArgumentException e) {
            throw new IllegalStateException("数据源加密密钥格式错误", e);
        }

        if (keyBytes.length != 32) {
            throw new IllegalStateException("AES-256 密钥必须为 32 字节");
        }

        this.secretKey = new SecretKeySpec(keyBytes, "AES");

        Arrays.fill(keyBytes, (byte) 0);
    }

    @Override
    public String encrypt(String plaintext) {
        if (plaintext == null) {
            throw new IllegalArgumentException("待加密内容不能为空");
        }

        try {
            byte[] iv = new byte[IV_LENGTH];
            secureRandom.nextBytes(iv);

            Cipher cipher = Cipher.getInstance(ALGORITHM);

            cipher.init(
                    Cipher.ENCRYPT_MODE,
                    secretKey,
                    new GCMParameterSpec(TAG_LENGTH, iv)
            );

            byte[] encrypted = cipher.doFinal(
                    plaintext.getBytes(StandardCharsets.UTF_8)
            );

            byte[] payload = new byte[iv.length + encrypted.length];

            System.arraycopy(iv, 0, payload, 0, iv.length);
            System.arraycopy(
                    encrypted, 0,
                    payload, iv.length,
                    encrypted.length
            );

            return VERSION + ":" +
                    Base64.getEncoder().encodeToString(payload);

        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("数据源凭证加密失败", e);
        }
    }

    @Override
    public String decrypt(String ciphertext) {
        if (ciphertext == null || ciphertext.isBlank()) {
            throw new IllegalArgumentException("待解密内容不能为空");
        }

        if (!ciphertext.startsWith(VERSION + ":")) {
            throw new IllegalArgumentException("不支持的加密数据版本");
        }

        try {
            byte[] payload = Base64.getDecoder().decode(
                    ciphertext.substring((VERSION + ":").length())
            );

            if (payload.length <= IV_LENGTH) {
                throw new IllegalArgumentException("加密数据格式错误");
            }

            byte[] iv = Arrays.copyOfRange(payload, 0, IV_LENGTH);

            byte[] encrypted = Arrays.copyOfRange(
                    payload, IV_LENGTH, payload.length
            );

            Cipher cipher = Cipher.getInstance(ALGORITHM);

            cipher.init(
                    Cipher.DECRYPT_MODE,
                    secretKey,
                    new GCMParameterSpec(TAG_LENGTH, iv)
            );

            byte[] decrypted = cipher.doFinal(encrypted);

            return new String(decrypted, StandardCharsets.UTF_8);

        } catch (GeneralSecurityException | IllegalArgumentException e) {
            throw new IllegalStateException("数据源凭证解密失败", e);
        }
    }
}