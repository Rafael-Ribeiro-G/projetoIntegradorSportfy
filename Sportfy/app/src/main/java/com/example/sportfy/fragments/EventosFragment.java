package com.example.sportfy.fragments;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.sportfy.R;
import com.example.sportfy.adapter.EventoAdapter;
import com.example.sportfy.models.Evento;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.button.MaterialButton;

import java.util.List;
import java.util.ArrayList;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import com.example.sportfy.api.ApiClient;
import com.example.sportfy.api.ApiErrors;
import com.example.sportfy.api.PartidaMapper;
import com.example.sportfy.api.dto.MinhasPartidasResponse;
import com.example.sportfy.api.dto.PartidaResponse;
import com.example.sportfy.notificacoes.LembreteScheduler;

public class EventosFragment extends Fragment {

    private static final String CHAVE_CRIADOS = "aba_criados";

    private final Handler relogio = new Handler(Looper.getMainLooper());
    private final Runnable atualizarTempo = new Runnable() {
        @Override public void run() {
            if (recyclerEventos == null || !isResumed()) return;
            atualizarListaApi();
            relogio.postDelayed(this, 30_000L);
        }
    };
    private boolean abaCriados = false;
    private RecyclerView recyclerEventos;
    private TextView tabParticipando, tabCriados, txtResumo, txtTituloVazio, txtDescricaoVazio;
    private View estadoVazio;
    private MaterialButton btnAcaoVazia;
    private Call<MinhasPartidasResponse> requisicaoApi;
    private List<PartidaResponse> apiCriadas = new ArrayList<>();
    private List<PartidaResponse> apiParticipando = new ArrayList<>();
    private boolean carregandoApi = false;
    private String erroApi;



    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (savedInstanceState != null) {
            abaCriados = savedInstanceState.getBoolean(CHAVE_CRIADOS, false);
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_eventos, container, false);

        View cabecalho = view.findViewById(R.id.cabecalhoMeusEventos);
        final int paddingTopOriginal = cabecalho.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(cabecalho, (v, insets) -> {
            int topo = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
            v.setPadding(v.getPaddingLeft(), paddingTopOriginal + topo,
                    v.getPaddingRight(), v.getPaddingBottom());
            return insets;
        });
        ViewCompat.requestApplyInsets(cabecalho);

        tabParticipando = view.findViewById(R.id.tabParticipando);
        tabCriados = view.findViewById(R.id.tabCriados);
        txtResumo = view.findViewById(R.id.txtResumoMeusEventos);
        recyclerEventos = view.findViewById(R.id.recyclerMeusEventos);
        estadoVazio = view.findViewById(R.id.estadoVazioEventos);
        txtTituloVazio = view.findViewById(R.id.txtTituloVazio);
        txtDescricaoVazio = view.findViewById(R.id.txtDescricaoVazio);
        btnAcaoVazia = view.findViewById(R.id.btnAcaoVazia);

        recyclerEventos.setLayoutManager(new LinearLayoutManager(requireContext()));
        recyclerEventos.setHasFixedSize(false);

        tabParticipando.setOnClickListener(v -> selecionarAba(false));
        tabCriados.setOnClickListener(v -> selecionarAba(true));
        btnAcaoVazia.setOnClickListener(v -> {
            if (erroApi != null) { carregarMinhasPartidas(); return; }
            BottomNavigationView menu = requireActivity().findViewById(R.id.bottom_navigation);
            menu.setSelectedItemId(abaCriados ? R.id.nav_criar : R.id.nav_explorar);
        });

        selecionarAba(abaCriados);
        return view;
    }

    @Override
    public void onResume() {
        super.onResume();
        // Recarrega a lista quando o usuario retorna de Detalhes e muda a inscricao.
        if (recyclerEventos != null) {
            carregarMinhasPartidas();
            relogio.removeCallbacks(atualizarTempo);
            relogio.postDelayed(atualizarTempo, 30_000L);
        }
    }

    @Override public void onPause() {
        relogio.removeCallbacks(atualizarTempo);
        super.onPause();
    }

    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        outState.putBoolean(CHAVE_CRIADOS, abaCriados);
        super.onSaveInstanceState(outState);
    }

    @Override
    public void onDestroyView() {
        relogio.removeCallbacks(atualizarTempo);
        if (requisicaoApi != null) requisicaoApi.cancel();
        super.onDestroyView();
        recyclerEventos = null;
        tabParticipando = null;
        tabCriados = null;
        txtResumo = null;
        estadoVazio = null;
        btnAcaoVazia = null;
        txtTituloVazio = null;
        txtDescricaoVazio = null;
    }

    private void selecionarAba(boolean criados) {
        abaCriados = criados;
        atualizarAparenciaDaAba(tabParticipando, !criados);
        atualizarAparenciaDaAba(tabCriados, criados);
        atualizarListaApi();
    }


    private void carregarMinhasPartidas() {
        if (requisicaoApi != null) requisicaoApi.cancel();
        carregandoApi = true;
        erroApi = null;
        atualizarListaApi();
        requisicaoApi = ApiClient.get().minhasPartidas();
        requisicaoApi.enqueue(new Callback<MinhasPartidasResponse>() {
            @Override public void onResponse(@NonNull Call<MinhasPartidasResponse> call,
                    @NonNull Response<MinhasPartidasResponse> response) {
                if (!isAdded() || recyclerEventos == null || call.isCanceled()) return;
                carregandoApi = false;
                if (!response.isSuccessful() || response.body() == null) {
                    erroApi = response.code() == 401 ? "Sessão expirada. Faça login novamente."
                            : ApiErrors.mensagem(response);
                } else {
                    apiCriadas = response.body().criadas == null
                            ? new ArrayList<>() : response.body().criadas;
                    apiParticipando = response.body().participando == null
                            ? new ArrayList<>() : response.body().participando;
                    LembreteScheduler.sincronizarMinhasPartidas(
                            requireContext().getApplicationContext(), response.body());
                }
                atualizarListaApi();
            }
            @Override public void onFailure(@NonNull Call<MinhasPartidasResponse> call, @NonNull Throwable t) {
                if (!isAdded() || recyclerEventos == null || call.isCanceled()) return;
                carregandoApi = false;
                erroApi = "Não foi possível consultar Meus Eventos. Confira o Tailscale e abra esta aba novamente.";
                atualizarListaApi();
            }
        });
    }

    private void atualizarListaApi() {
        List<Evento> eventos = new ArrayList<>();
        if (!carregandoApi && erroApi == null) {
            List<PartidaResponse> dados = abaCriados ? apiCriadas : apiParticipando;
            for (PartidaResponse p : dados) {
                if (p != null && p.id != null
                        && !"CANCELADA".equalsIgnoreCase(p.situacao)) {
                    // A API preserva partidas canceladas no banco para histórico.
                    // Meus Eventos deve exibir apenas os eventos ativos.
                    Evento convertido = PartidaMapper.converter(p);
                    // O backend pode incluir eventos passados em Meus Eventos:
                    // mantemos só os ativos nesta aba, sem apagar o histórico do banco.
                    if (!convertido.estaEncerrado()) eventos.add(convertido);
                }
            }
        }
        recyclerEventos.setAdapter(new EventoAdapter(eventos, evento ->
                getParentFragmentManager().beginTransaction()
                        .replace(R.id.fragment_container,
                                DetalhesEventoApiFragment.novaInstancia(evento.getApiId()))
                        .addToBackStack("detalhes_evento_api")
                        .commit()));
        boolean vazio = eventos.isEmpty();
        recyclerEventos.setVisibility(vazio ? View.GONE : View.VISIBLE);
        estadoVazio.setVisibility(vazio ? View.VISIBLE : View.GONE);
        txtResumo.setText(carregandoApi ? "Carregando eventos..." :
                erroApi != null ? "Falha na consulta da API" :
                        eventos.size() + (abaCriados ? " evento(s) criado(s)" : " participação(ões)"));
        txtTituloVazio.setText(carregandoApi ? "Consultando..." :
                erroApi != null ? "Não foi possível carregar" :
                        abaCriados ? "Nenhum evento criado" : "Você ainda não participa de eventos");
        txtDescricaoVazio.setText(carregandoApi ? "Aguarde um instante." :
                erroApi != null ? erroApi :
                        abaCriados ? "Crie um evento na aba Criar." : "Encontre um evento em Explorar!");
        btnAcaoVazia.setText(erroApi != null ? "Tentar novamente" : abaCriados ? "Criar evento" : "Explorar");
    }

    private void atualizarAparenciaDaAba(TextView aba, boolean selecionada) {
        aba.setBackgroundResource(selecionada
                ? R.drawable.bg_sportfy_chip_ativo : R.drawable.bg_sportfy_chip);
        aba.setTextColor(ContextCompat.getColor(requireContext(), selecionada
                ? R.color.sportfy_preto : R.color.sportfy_branco));
        aba.setSelected(selecionada);
    }


}
