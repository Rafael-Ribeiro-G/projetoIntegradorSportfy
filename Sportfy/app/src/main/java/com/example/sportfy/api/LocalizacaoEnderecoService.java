package com.example.sportfy.api;

import android.content.Context;
import android.location.Address;
import android.location.Geocoder;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.annotation.Nullable;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Geocodifica um endereco de evento sem bloquear a UI e sem API key.
 * Usa Android Geocoder e CEP v2 (BrasilAPI) em paralelo: o primeiro resultado valido vence.
 * Em caso de falha, devolve null; o evento pode ser publicado sem posicao.
 */
public final class LocalizacaoEnderecoService {
    private static final String TAG = "SportfyGeo";
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static final class Coordenadas {
        public final double latitude;
        public final double longitude;
        public Coordenadas(double latitude, double longitude) {
            this.latitude = latitude;
            this.longitude = longitude;
        }
    }

    public interface Callback { void concluir(@Nullable Coordenadas coordenadas); }

    private LocalizacaoEnderecoService() { }

    public static void buscar(Context contexto, String endereco, String cep, Callback callback) {
        Context app = contexto.getApplicationContext();
        AtomicBoolean finalizado = new AtomicBoolean(false);
        AtomicInteger pendentes = new AtomicInteger(2);
        new Thread(() -> finalizar(geocoderAndroid(app, endereco), finalizado, pendentes, callback),
                "sportfy-geocoder").start();
        new Thread(() -> finalizar(brasilApiCep(cep), finalizado, pendentes, callback),
                "sportfy-brasilapi-geo").start();
    }

    private static void finalizar(@Nullable Coordenadas coordenadas, AtomicBoolean finalizado,
                                 AtomicInteger pendentes, Callback callback) {
        if (coordenadas != null) {
            if (finalizado.compareAndSet(false, true)) {
                Log.i(TAG, "Coordenadas do endereco encontradas.");
                MAIN.post(() -> callback.concluir(coordenadas));
            }
            return;
        }
        if (pendentes.decrementAndGet() == 0 && finalizado.compareAndSet(false, true)) {
            Log.w(TAG, "Endereco sem coordenadas. Proximidade indisponivel para este local.");
            MAIN.post(() -> callback.concluir(null));
        }
    }

    @Nullable private static Coordenadas geocoderAndroid(Context contexto, String endereco) {
        if (endereco == null || endereco.trim().length() < 8 || !Geocoder.isPresent()) return null;
        try {
            Geocoder geocoder = new Geocoder(contexto, new Locale("pt", "BR"));
            // Chamada bloqueante apenas nesta thread, nunca na interface.
            @SuppressWarnings("deprecation")
            List<Address> achados = geocoder.getFromLocationName(endereco.trim(), 1);
            if (achados == null || achados.isEmpty()) return null;
            Address a = achados.get(0);
            return validar(a.getLatitude(), a.getLongitude());
        } catch (Exception e) {
            Log.w(TAG, "Geocoder Android nao encontrou endereco: " + e.getClass().getSimpleName());
            return null;
        }
    }

    @Nullable private static Coordenadas brasilApiCep(String cep) {
        if (cep == null || !cep.matches("\\d{8}")) return null;
        HttpURLConnection conexao = null;
        try {
            URL url = new URL("https://brasilapi.com.br/api/cep/v2/" + cep);
            conexao = (HttpURLConnection) url.openConnection();
            conexao.setRequestMethod("GET");
            conexao.setRequestProperty("Accept", "application/json");
            conexao.setRequestProperty("User-Agent", "Sportfy-Android/10.8.2");
            conexao.setConnectTimeout(3500);
            conexao.setReadTimeout(4000);
            if (conexao.getResponseCode() != 200) return null;
            StringBuilder texto = new StringBuilder();
            try (BufferedReader leitor = new BufferedReader(new InputStreamReader(
                    conexao.getInputStream(), StandardCharsets.UTF_8))) {
                String linha;
                while ((linha = leitor.readLine()) != null && texto.length() < 25000) texto.append(linha);
            }
            JSONObject raiz = new JSONObject(texto.toString());
            JSONObject localizacao = raiz.optJSONObject("location");
            JSONObject coordenadas = localizacao == null ? null : localizacao.optJSONObject("coordinates");
            if (coordenadas == null) return null;
            String lat = coordenadas.optString("latitude", "");
            String lon = coordenadas.optString("longitude", "");
            if (lat.isEmpty() || lon.isEmpty()) return null;
            return validar(Double.parseDouble(lat), Double.parseDouble(lon));
        } catch (Exception e) {
            Log.w(TAG, "BrasilAPI CEP v2 sem coordenadas: " + e.getClass().getSimpleName());
            return null;
        } finally {
            if (conexao != null) conexao.disconnect();
        }
    }

    /** Rejeita resultados obviamente incorretos (fora do Brasil). */
    @Nullable private static Coordenadas validar(double latitude, double longitude) {
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude)) return null;
        if (latitude < -34.0 || latitude > 6.0 || longitude < -75.0 || longitude > -32.0) return null;
        return new Coordenadas(latitude, longitude);
    }
}
