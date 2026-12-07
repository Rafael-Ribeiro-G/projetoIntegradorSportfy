package com.example.sportfy.api;

import android.content.Context;
import com.example.sportfy.data.SessaoApiRepository;
import java.util.concurrent.TimeUnit;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import retrofit2.Call;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;
import retrofit2.http.Body;
import retrofit2.http.POST;

/** Cliente separado: respostas da IA podem levar mais que as consultas normais. */
public final class ChatApiClient {
    private ChatApiClient() { }

    public static final class Pergunta {
        public final String pergunta;
        public Pergunta(String pergunta) { this.pergunta = pergunta; }
    }
    public static final class Resposta {
        public String resposta;
    }
    public interface ChatApi {
        @POST("api/chatbot/mensagem")
        Call<Resposta> enviar(@Body Pergunta body);
    }
    public static ChatApi criar(Context context) {
        SessaoApiRepository sessao = new SessaoApiRepository(context.getApplicationContext());
        OkHttpClient http = new OkHttpClient.Builder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(45, TimeUnit.SECONDS)
                .addInterceptor(chain -> {
                    Request req = chain.request();
                    String jwt = sessao.tokenValido();
                    if (jwt != null) req = req.newBuilder()
                            .header("Authorization", "Bearer " + jwt).build();
                    return chain.proceed(req);
                }).build();
        return new Retrofit.Builder()
                .baseUrl(ApiClient.BASE_URL)
                .client(http)
                .addConverterFactory(GsonConverterFactory.create())
                .build().create(ChatApi.class);
    }
}
