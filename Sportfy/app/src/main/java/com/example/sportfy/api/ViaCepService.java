package com.example.sportfy.api;

import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Consulta CEP fora da thread principal: ViaCEP com BrasilAPI como alternativa. */
public final class ViaCepService {
    private static final String TAG = "SportfyCEP";
    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    private ViaCepService() { }

    public interface Callback {
        void onSucesso(Resposta endereco);
        void onErro(String mensagem);
    }

    public static class Resposta {
        public final String cep, logradouro, bairro, cidade, uf;
        public Resposta(String cep, String logradouro, String bairro, String cidade, String uf) {
            this.cep = cep;
            this.logradouro = logradouro;
            this.bairro = bairro;
            this.cidade = cidade;
            this.uf = uf;
        }
    }

    public static void buscar(String cepDigitado, Callback callback) {
        final String cep = cepDigitado == null ? "" : cepDigitado.replaceAll("\\D", "");
        if (!cep.matches("\\d{8}")) {
            MAIN.post(() -> callback.onErro("Informe um CEP com oito números."));
            return;
        }
        EXECUTOR.execute(() -> {
            String motivoViaCep = "";
            try {
                Resposta via = consultarViaCep(cep);
                MAIN.post(() -> callback.onSucesso(via));
                return;
            } catch (Exception ex) {
                motivoViaCep = resumo(ex);
                Log.w(TAG, "ViaCEP falhou para CEP informado; tentando provedor alternativo", ex);
            }
            try {
                Resposta brasil = consultarBrasilApi(cep);
                MAIN.post(() -> callback.onSucesso(brasil));
            } catch (Exception ex) {
                Log.w(TAG, "BrasilAPI tambem falhou; formulario manual continua disponivel", ex);
                final String resultado = "Consulta indisponível (ViaCEP: " + motivoViaCep
                        + "; alternativa: " + resumo(ex) + "). Preencha manualmente.";
                MAIN.post(() -> callback.onErro(resultado));
            }
        });
    }

    private static Resposta consultarViaCep(String cep) throws Exception {
        JSONObject json = lerJson("https://viacep.com.br/ws/" + cep + "/json/");
        if (json.optBoolean("erro", false)) throw new IOException("CEP não encontrado");
        return new Resposta(cep, json.optString("logradouro", ""),
                json.optString("bairro", ""), json.optString("localidade", ""), json.optString("uf", ""));
    }

    private static Resposta consultarBrasilApi(String cep) throws Exception {
        JSONObject json = lerJson("https://brasilapi.com.br/api/cep/v1/" + cep);
        return new Resposta(cep, json.optString("street", ""),
                json.optString("neighborhood", ""), json.optString("city", ""), json.optString("state", ""));
    }

    private static JSONObject lerJson(String endereco) throws Exception {
        HttpURLConnection conexao = null;
        try {
            conexao = (HttpURLConnection) new URL(endereco).openConnection();
            conexao.setRequestMethod("GET");
            conexao.setConnectTimeout(3000);
            conexao.setReadTimeout(3000);
            conexao.setInstanceFollowRedirects(true);
            conexao.setRequestProperty("Accept", "application/json");
            int status = conexao.getResponseCode();
            if (status != 200) throw new IOException("HTTP " + status);
            StringBuilder corpo = new StringBuilder();
            try (BufferedReader leitor = new BufferedReader(
                    new InputStreamReader(conexao.getInputStream(), StandardCharsets.UTF_8))) {
                String linha;
                while ((linha = leitor.readLine()) != null) {
                    corpo.append(linha);
                    if (corpo.length() > 40_000) throw new IOException("Resposta muito grande");
                }
            }
            return new JSONObject(corpo.toString());
        } finally {
            if (conexao != null) conexao.disconnect();
        }
    }

    private static String resumo(Exception e) {
        String mensagem = e.getMessage();
        if (mensagem == null || mensagem.trim().isEmpty()) return e.getClass().getSimpleName();
        return mensagem.length() > 130 ? mensagem.substring(0, 130) : mensagem;
    }
}
