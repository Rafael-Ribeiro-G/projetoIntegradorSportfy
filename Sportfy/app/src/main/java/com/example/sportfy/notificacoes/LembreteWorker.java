package com.example.sportfy.notificacoes;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.util.Log;
import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import com.example.sportfy.MainActivity;
import com.example.sportfy.api.ApiClient;
import com.example.sportfy.api.PartidaMapper;
import com.example.sportfy.api.dto.PartidaResponse;
import com.example.sportfy.data.SessaoApiRepository;
import java.io.IOException;
import retrofit2.Response;

/** Mostra notificacoes locais. Se houver conexao, confere cancelamentos na API. */
public class LembreteWorker extends Worker {
    private static final String CANAL = "sportfy_eventos";
    private static final String LOG = "SportfyLembrete";

    public LembreteWorker(@NonNull Context c, @NonNull WorkerParameters parametros) {
        super(c, parametros);
    }

    @NonNull @Override public Result doWork() {
        Context contexto = getApplicationContext();
        long inicio = getInputData().getLong("inicioMillis", -1L);
        if (isStopped() || (inicio > 0L && System.currentTimeMillis() >= inicio)) {
            return Result.success();
        }
        String apiId = getInputData().getString("apiId");
        if (apiId != null && !apiId.isEmpty()) {
            if (!deveNotificar(contexto, apiId, inicio)) return Result.success();
        }
        if (isStopped()) return Result.success();
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(contexto,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return Result.success();
        }
        if (!NotificationManagerCompat.from(contexto).areNotificationsEnabled()) {
            return Result.success();
        }
        NotificationManager gerente = (NotificationManager)
                contexto.getSystemService(Context.NOTIFICATION_SERVICE);
        if (gerente == null) return Result.failure();
        if (Build.VERSION.SDK_INT >= 26) {
            gerente.createNotificationChannel(new NotificationChannel(CANAL,
                    "Lembretes Sportfy", NotificationManager.IMPORTANCE_DEFAULT));
        }
        String titulo = getInputData().getString("titulo");
        String horario = getInputData().getString("horario");
        String mensagem = getInputData().getString("mensagem");
        int id = getInputData().getInt("id", 0);
        String nome = titulo == null ? "Evento esportivo" : titulo;
        String conteudo = nome + (horario == null ? "" : " • " + horario);
        Intent abrir = new Intent(contexto, MainActivity.class);
        abrir.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent clique = PendingIntent.getActivity(contexto, id, abrir,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder n = new NotificationCompat.Builder(contexto, CANAL)
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .setContentTitle(mensagem == null ? "Lembrete Sportfy" : mensagem)
                .setContentText(conteudo)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(conteudo))
                .setContentIntent(clique)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true);
        try {
            if (!isStopped()) NotificationManagerCompat.from(contexto).notify(id, n.build());
        } catch (SecurityException ex) {
            Log.w(LOG, "Permissao de notificacoes indisponivel", ex);
        }
        return Result.success();
    }

    /**
     * Se o servidor confirmar cancelamento, saida ou remarcacao, suprime o aviso.
     * Sem rede, mantem o lembrete local (o WorkManager funciona offline).
     */
    private boolean deveNotificar(Context contexto, String apiId, long inicioOriginal) {
        try {
            ApiClient.iniciar(contexto);
            Response<PartidaResponse> resposta = ApiClient.get().buscarEvento(apiId).execute();
            if (resposta.code() == 404 || resposta.code() == 410) {
                LembreteScheduler.cancelarUuid(contexto, apiId);
                return false;
            }
            if (!resposta.isSuccessful() || resposta.body() == null) return true;
            PartidaResponse atual = resposta.body();
            if ("CANCELADA".equalsIgnoreCase(atual.situacao)
                    || "ENCERRADA".equalsIgnoreCase(atual.situacao)
                    || "EM_ANDAMENTO".equalsIgnoreCase(atual.situacao)
                    || Boolean.FALSE.equals(atual.usuarioParticipa)) {
                LembreteScheduler.cancelarUuid(contexto, apiId);
                return false;
            }
            long inicioAtual = PartidaMapper.parseMillis(atual.dataHoraInicio);
            if (inicioAtual > 0 && inicioAtual != inicioOriginal) {
                // O aviso antigo nao toca; agenda os tres com a data atualizada.
                LembreteScheduler.sincronizarEvento(contexto, atual);
                return false;
            }
            return true;
        } catch (IOException e) {
            Log.w(LOG, "Sem rede para validar evento: lembrete local mantido", e);
            return true;
        } catch (RuntimeException e) {
            Log.w(LOG, "Nao foi possivel validar evento, lembrete local mantido", e);
            return true;
        }
    }
}
