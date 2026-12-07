package com.example.sportfy.data;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Sessão da API REAL. Nunca reutiliza a senha/hash nem a sessão de demonstração V8.
 * JWT criptografado com AndroidKeyStore + AES-GCM (Android 6+).
 * Se o aparelho restaurar um backup sem a chave do Keystore, a sessão é descartada.
 */
public final class SessaoApiRepository {
    private static final String PREF = "sportfy_sessao_api_v10";
    private static final String CHAVE = "sportfy_jwt_v10";
    private static final String VALOR = "token_criptografado";
    private static final String EXPIRA = "expira_em_millis";
    private static final long MARGEM_MILLIS = 60_000L;
    private final SharedPreferences prefs;

    public SessaoApiRepository(Context context) {
        prefs = context.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    private SecretKey chave() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        KeyStore.Entry entry = store.getEntry(CHAVE, null);
        if (entry instanceof KeyStore.SecretKeyEntry) {
            return ((KeyStore.SecretKeyEntry) entry).getSecretKey();
        }
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(CHAVE,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return generator.generateKey();
    }

    /** Salvar somente depois de HTTP 200/201 da API. Nunca persistir a senha. */
    public synchronized void salvar(String token, Long expiraEmSegundos) throws Exception {
        if (token == null || token.trim().isEmpty() || expiraEmSegundos == null
                || expiraEmSegundos <= 0) {
            throw new IllegalArgumentException("Token ou duração da sessão inválidos.");
        }
        long vida = Math.min(expiraEmSegundos, 365L * 24L * 60L * 60L);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, chave());
        byte[] iv = cipher.getIV();
        byte[] criptografado = cipher.doFinal(token.getBytes(StandardCharsets.UTF_8));
        String texto = Base64.encodeToString(iv, Base64.NO_WRAP) + ":"
                + Base64.encodeToString(criptografado, Base64.NO_WRAP);
        long vencimento = System.currentTimeMillis() + vida * 1000L;
        if (!prefs.edit().putString(VALOR, texto).putLong(EXPIRA, vencimento).commit()) {
            throw new IllegalStateException("Não foi possível salvar a sessão.");
        }
    }

    public synchronized String tokenValido() {
        long restante = prefs.getLong(EXPIRA, 0L) - System.currentTimeMillis();
        if (restante <= MARGEM_MILLIS) {
            sair();
            return null;
        }
        String texto = prefs.getString(VALOR, null);
        if (texto == null) return null;
        try {
            String[] partes = texto.split(":", 2);
            if (partes.length != 2) throw new IllegalStateException("Sessão inválida");
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(Cipher.DECRYPT_MODE, chave(),
                    new GCMParameterSpec(128, Base64.decode(partes[0], Base64.NO_WRAP)));
            byte[] bytes = cipher.doFinal(Base64.decode(partes[1], Base64.NO_WRAP));
            return new String(bytes, StandardCharsets.UTF_8);
        } catch (Exception excecao) {
            sair(); // Chave perdida, backup restaurado ou token danificado.
            return null;
        }
    }

    public boolean estaAutenticado() { return tokenValido() != null; }

    public void sair() { prefs.edit().clear().apply(); }
}
