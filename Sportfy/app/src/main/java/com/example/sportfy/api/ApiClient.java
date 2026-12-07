package com.example.sportfy.api;

import android.content.Context;
import com.example.sportfy.data.SessaoApiRepository;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/** Cliente da API Sportfy. HTTPS obrigatório em produção; HTTP Tailscale só para DEBUG. */
public final class ApiClient {
    public static final String BASE_URL = "http://100.68.85.13:8080/";
    private static volatile SportfyApi api;

    private ApiClient() { }

    /** Chamar no onCreate da LoginActivity, CadastroActivity e MainActivity. */
    public static synchronized void iniciar(Context context) {
        if (api != null) return;
        SessaoApiRepository sessao = new SessaoApiRepository(context.getApplicationContext());
        OkHttpClient http = new OkHttpClient.Builder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(12, TimeUnit.SECONDS)
                .addInterceptor(chain -> {
                    Request original = chain.request();
                    String token = sessao.tokenValido();
                    boolean rotaAutenticacao = original.url().encodedPath().startsWith("/api/auth/");
                    if (token != null && !rotaAutenticacao) {
                        original = original.newBuilder()
                                .header("Authorization", "Bearer " + token)
                                .build();
                    }
                    return chain.proceed(original);
                })
                .build();
        api = new Retrofit.Builder()
                .baseUrl(BASE_URL)
                .client(http)
                .addConverterFactory(GsonConverterFactory.create())
                .build()
                .create(SportfyApi.class);
    }

    public static SportfyApi get() {
        if (api == null) throw new IllegalStateException("Use ApiClient.iniciar(context) antes de get().");
        return api;
    }
}
