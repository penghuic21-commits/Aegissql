package com.aegissql.service;

public interface DatasourceCredentialCryptoService {

    String encrypt(String plaintext);

    String decrypt(String ciphertext);
}