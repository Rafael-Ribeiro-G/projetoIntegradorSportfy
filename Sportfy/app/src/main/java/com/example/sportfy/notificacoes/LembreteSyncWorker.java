package com.example.sportfy.notificacoes;

import android.content.Context;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import com.example.sportfy.api.ApiClient;
import com.example.sportfy.api.dto.MinhasPartidasResponse;
import com.example.sportfy.data.SessaoApiRepository;
import java.io.IOException;
import retrofit2.Response;

/** Sincroniza em segundo plano, sem exibir interface ou notificacao imediata. */
public class LembreteSyncWorker extends Worker {
    public LembreteSyncWorker(@NonNull Context contexto, @NonNull WorkerParameters parametros) {
        super(contexto, parametros);
    }

    @NonNull @Override public Result doWork() {
        Context c = getApplicationContext();
        if (isStopped() || !new SessaoApiRepository(c).estaAutenticado()) return Result.success();
        try {
            ApiClient.iniciar(c);
            Response<MinhasPartidasResponse> resposta = ApiClient.get().minhasPartidas().execute();
            if (resposta.code() == 401 || resposta.code() == 403) return Result.success();
            if (!resposta.isSuccessful() || resposta.body() == null) return Result.retry();
            if (!isStopped() && new SessaoApiRepository(c).estaAutenticado())
                LembreteScheduler.sincronizarMinhasPartidas(c, resposta.body());
            return Result.success();
        } catch (IOException e) {
            Log.w("SportfyLembrete", "Sincronizacao pendente: sem conexao", e);
            return Result.retry();
        } catch (Exception e) {
            Log.e("SportfyLembrete", "Nao foi possivel sincronizar", e);
            return Result.failure();
        }
    }
}
