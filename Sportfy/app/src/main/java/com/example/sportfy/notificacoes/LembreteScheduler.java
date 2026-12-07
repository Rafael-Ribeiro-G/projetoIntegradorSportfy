package com.example.sportfy.notificacoes;

import android.content.Context;
import androidx.work.Data;
import androidx.work.ExistingWorkPolicy;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;
import com.example.sportfy.models.Evento;
import java.util.concurrent.TimeUnit;
import android.content.SharedPreferences;
import androidx.work.Constraints;
import androidx.work.NetworkType;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.PeriodicWorkRequest;
import com.example.sportfy.api.PartidaMapper;
import com.example.sportfy.api.dto.PartidaResponse;
import com.example.sportfy.api.dto.MinhasPartidasResponse;
import com.example.sportfy.data.SessaoApiRepository;
import java.util.HashSet;
import java.util.Set;
import java.util.List;

/** Tres lembretes locais por evento: no dia, 2h e 30min antes; execucao aproximada. */
public final class LembreteScheduler {
    public static final String TAG = "sportfy_lembretes_local";
    private static final String PREF = "sportfy_lembrete_api_v107";
    private static final String PREFIXO = "evento_";
    private static final String TRABALHO_SYNC = "sportfy-sync-lembretes-v107";
    private static final long HORA = TimeUnit.HOURS.toMillis(1);
    private static final long MINUTO = TimeUnit.MINUTES.toMillis(1);

    private LembreteScheduler() { }

    private static String chave(Evento evento, String etapa) {
        String id = evento.isDaApi() ? "api-" + evento.getApiId() : "demo-" + evento.getId();
        return "sportfy-lembrete-" + id + "-" + etapa;
    }

    /** Reprograma os tres lembretes sem acumular copias; nao agenda horarios vencidos. */
    public static int agendarPadrao(Context contexto, Evento evento) {
        long inicio = evento.getInicioMillis();
        long agora = System.currentTimeMillis();
        if (inicio <= agora) return 0;
        if (evento.isDaApi()) {
            SharedPreferences prefs = prefs(contexto);
            String anterior = prefs.getString(PREFIXO + evento.getApiId(), null);
            if (assinatura(evento).equals(anterior)) return 0; // Nada mudou: nao duplicar.
        }
        cancelarTrabalhos(contexto, evento);
        long dia = HorarioLembretes.horarioDoDia(inicio, evento.isDaApi());
        long duasHoras = inicio - 2 * HORA;
        long meiaHora = inicio - 30 * MINUTO;
        int total = 0;
        // Caso extremo: um evento as 00:30 teria 'dia' e '30 min' no mesmo minuto.
        // Evita duas notificacoes identicas, priorizando o aviso de 30 min.
        if (dia != meiaHora && agendarSeFuturo(contexto, evento, "dia", dia,
                "Seu evento Sportfy é hoje!", 0, agora)) total++;
        if (agendarSeFuturo(contexto, evento, "duas_horas", duasHoras,
                "Faltam 2 horas para seu evento!", 1, agora)) total++;
        if (agendarSeFuturo(contexto, evento, "trinta_min", meiaHora,
                "Faltam 30 minutos para seu evento!", 2, agora)) total++;
        if (evento.isDaApi()) prefs(contexto).edit()
                .putString(PREFIXO + evento.getApiId(), assinatura(evento)).apply();
        return total;
    }

    /** Mantido para testes da V9.1; nao altera os tres lembretes normais. */
    public static void agendarTeste(Context contexto, Evento evento) {
        enfileirar(contexto, evento, "teste", System.currentTimeMillis() + 15_000L,
                "Teste de notificacao Sportfy", 3);
    }

    private static boolean agendarSeFuturo(Context contexto, Evento evento, String etapa,
                                           long instante, String mensagem, int indice, long agora) {
        if (instante <= agora || instante >= evento.getInicioMillis()) return false;
        enfileirar(contexto, evento, etapa, instante, mensagem, indice);
        return true;
    }

    private static void enfileirar(Context contexto, Evento evento, String etapa,
                                   long instante, String mensagem, int indice) {
        Data dados = new Data.Builder()
                .putString("titulo", evento.getTitulo())
                .putString("horario", evento.getDataHorario())
                .putString("mensagem", mensagem)
                .putString("etapa", etapa)
                .putString("apiId", evento.isDaApi() ? evento.getApiId() : null)
                .putLong("inicioMillis", evento.getInicioMillis())
                .putInt("id", chave(evento, etapa).hashCode() & 0x7fffffff)
                .build();
        OneTimeWorkRequest trabalho = new OneTimeWorkRequest.Builder(LembreteWorker.class)
                .setInputData(dados)
                .setInitialDelay(Math.max(0L, instante - System.currentTimeMillis()), TimeUnit.MILLISECONDS)
                .addTag(TAG)
                .build();
        WorkManager.getInstance(contexto.getApplicationContext())
                .enqueueUniqueWork(chave(evento, etapa), ExistingWorkPolicy.REPLACE, trabalho);
    }

    private static void cancelarTrabalhos(Context contexto, Evento evento) {
        WorkManager wm = WorkManager.getInstance(contexto.getApplicationContext());
        for (String etapa : new String[]{"dia", "duas_horas", "trinta_min"}) {
            wm.cancelUniqueWork(chave(evento, etapa));
        }
    }

    /** Chamar apos sair de evento, cancelar evento ou descobrir que esta CANCELADO. */
    public static void cancelar(Context contexto, Evento evento) {
        cancelarTrabalhos(contexto, evento);
        if (evento.isDaApi()) prefs(contexto).edit().remove(PREFIXO + evento.getApiId()).apply();
        WorkManager.getInstance(contexto.getApplicationContext())
                .cancelUniqueWork(chave(evento, "teste"));
        if (!evento.isDaApi()) cancelar(contexto, evento.getId()); // formatos antigos da DEMO
        // Remove avisos ja exibidos no aparelho para o evento cancelado.
        android.app.NotificationManager notificacoes = (android.app.NotificationManager)
                contexto.getSystemService(Context.NOTIFICATION_SERVICE);
        if (notificacoes != null) {
            for (String etapa : new String[]{"dia", "duas_horas", "trinta_min", "teste"}) {
                notificacoes.cancel(chave(evento, etapa).hashCode() & 0x7fffffff);
            }
        }
    }

    public static void cancelar(Context contexto, long id) {
        WorkManager wm = WorkManager.getInstance(contexto.getApplicationContext());
        for (String etapa : new String[]{"dia", "duas_horas", "trinta_min", "teste"}) {
            wm.cancelUniqueWork("sportfy-lembrete-demo-" + id + "-" + etapa);
            wm.cancelUniqueWork("sportfy-lembrete-" + id + "-" + etapa);
        }
        wm.cancelUniqueWork("sportfy-lembrete-" + id); // V9 anterior
    }

    /** Ao sair da conta, nao entregar lembretes de outro usuario no mesmo celular. */
    public static void cancelarTodos(Context contexto) {
        WorkManager wm = WorkManager.getInstance(contexto.getApplicationContext());
        wm.cancelAllWorkByTag(TAG);
        wm.cancelUniqueWork(TRABALHO_SYNC);
        prefs(contexto).edit().clear().apply();
    }

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    private static String assinatura(Evento e) {
        return e.getInicioMillis() + "|" + e.getTitulo() + "|" + e.getDataHorario();
    }

    /** Atualiza silenciosamente um evento vindo do servidor. */
    public static void sincronizarEvento(Context c, PartidaResponse p) {
        if (p == null || p.id == null) return;
        Evento e = PartidaMapper.converter(p);
        boolean cancelado = "CANCELADA".equalsIgnoreCase(p.situacao)
                || "ENCERRADA".equalsIgnoreCase(p.situacao)
                || "EM_ANDAMENTO".equalsIgnoreCase(p.situacao);
        if (cancelado || Boolean.FALSE.equals(p.usuarioParticipa)
                || e.getInicioMillis() <= System.currentTimeMillis()) {
            cancelar(c, e);
        } else {
            agendarPadrao(c, e);
        }
    }

    /** Respeita exclusoes, inscricoes removidas e alteracoes feitas em outro celular. */
    public static void sincronizarMinhasPartidas(Context c, MinhasPartidasResponse resposta) {
        if (resposta == null || !new SessaoApiRepository(c).estaAutenticado()) return;
        Set<String> vigentes = new HashSet<>();
        processarLista(c, resposta.criadas, vigentes);
        processarLista(c, resposta.participando, vigentes);
        SharedPreferences estado = prefs(c);
        for (String key : estado.getAll().keySet()) {
            if (key.startsWith(PREFIXO) && !vigentes.contains(key.substring(PREFIXO.length()))) {
                cancelarUuid(c, key.substring(PREFIXO.length()));
            }
        }
    }

    private static void processarLista(Context c, List<PartidaResponse> partidas, Set<String> vigentes) {
        if (partidas == null) return;
        for (PartidaResponse p : partidas) {
            if (p == null || p.id == null) continue;
            Evento e = PartidaMapper.converter(p);
            boolean ativo = e.getInicioMillis() > System.currentTimeMillis()
                    && !"CANCELADA".equalsIgnoreCase(p.situacao)
                    && !"ENCERRADA".equalsIgnoreCase(p.situacao)
                    && !"EM_ANDAMENTO".equalsIgnoreCase(p.situacao);
            if (ativo) vigentes.add(p.id);
            if (ativo) agendarPadrao(c, e);
            else cancelar(c, e);
        }
    }

    public static void cancelarUuid(Context c, String uuid) {
        if (uuid == null || uuid.isEmpty()) return;
        WorkManager wm = WorkManager.getInstance(c.getApplicationContext());
        String base = "sportfy-lembrete-api-" + uuid + "-";
        for (String etapa : new String[]{"dia", "duas_horas", "trinta_min", "teste"}) {
            String chave = base + etapa;
            wm.cancelUniqueWork(chave);
            android.app.NotificationManager nm = (android.app.NotificationManager)
                    c.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) nm.cancel(chave.hashCode() & 0x7fffffff);
        }
        prefs(c).edit().remove(PREFIXO + uuid).apply();
    }

    /** Checagem em segundo plano (aproximada; o Android decide quando executar). */
    public static void iniciarSincronizacao(Context c) {
        if (!new SessaoApiRepository(c).estaAutenticado()) return;
        Constraints rede = new Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED).build();
        PeriodicWorkRequest tarefa = new PeriodicWorkRequest.Builder(
                LembreteSyncWorker.class, 1, TimeUnit.HOURS)
                .setConstraints(rede)
                .addTag(TAG)
                .build();
        WorkManager.getInstance(c.getApplicationContext()).enqueueUniquePeriodicWork(
                TRABALHO_SYNC, ExistingPeriodicWorkPolicy.KEEP, tarefa);
    }
}
