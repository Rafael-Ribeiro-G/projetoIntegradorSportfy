package com.example.sportfy.fragments;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.example.sportfy.R;
import com.example.sportfy.adapter.ParticipanteApiAdapter;
import com.example.sportfy.api.ApiClient;
import com.example.sportfy.api.ApiErrors;
import com.example.sportfy.api.PartidaMapper;
import com.example.sportfy.api.dto.ParticipanteApiResponse;
import com.example.sportfy.api.dto.PartidaResponse;
import com.example.sportfy.api.dto.UsuarioApiResponse;
import com.example.sportfy.data.SessaoApiRepository;
import com.example.sportfy.models.Evento;
import com.example.sportfy.notificacoes.LembreteScheduler;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Detalhes REAL: inscrever/sair/cancelar, listar participantes e lembretes. */
public class DetalhesEventoApiFragment extends Fragment {
    private static final String ARG_UUID = "uuid";
    private String uuid;
    private String usuarioId;
    private PartidaResponse partida;
    private Evento eventoVisual;
    private boolean enviando;
    private boolean carregandoParticipantes;
    private boolean permissaoSolicitada;
    private Call<PartidaResponse> consulta, operacao;
    private Call<UsuarioApiResponse> consultaUsuario;
    private Call<List<ParticipanteApiResponse>> consultaParticipantes;
    private List<ParticipanteApiResponse> participantes = new ArrayList<>();
    private ParticipanteApiAdapter participantesAdapter;
    private MaterialButton btnParticipar, btnLembrete, btnTodos, btnEditarEvento;
    private TextView txtSituacao;

    private final ActivityResultLauncher<String> pedirNotificacao = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), concedida -> {
                if (concedida) sincronizarLembretesSilenciosamente();
                else if (isAdded()) aviso("Permita notificações nas configurações do Android.");
            });

    public static DetalhesEventoApiFragment novaInstancia(String uuid) {
        DetalhesEventoApiFragment f = new DetalhesEventoApiFragment();
        Bundle b = new Bundle(); b.putString(ARG_UUID, uuid); f.setArguments(b);
        return f;
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater,
                                                 @Nullable ViewGroup container, @Nullable Bundle state) {
        View v = inflater.inflate(R.layout.fragment_detalhes_evento, container, false);
        uuid = requireArguments().getString(ARG_UUID);
        View header = v.findViewById(R.id.headerDetalhes);
        int top = header.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(header, (w, insets) -> {
            int barra = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
            w.setPadding(w.getPaddingLeft(), top + barra, w.getPaddingRight(), w.getPaddingBottom());
            return insets;
        });
        ViewCompat.requestApplyInsets(header);
        v.findViewById(R.id.btnVoltar).setOnClickListener(w -> getParentFragmentManager().popBackStack());

        txtSituacao = v.findViewById(R.id.txtSituacao);
        btnParticipar = v.findViewById(R.id.btnParticipar);
        btnLembrete = v.findViewById(R.id.btnLembrete);
        btnEditarEvento = v.findViewById(R.id.btnEditarEventoApi);
        btnTodos = v.findViewById(R.id.btnVerTodosParticipantes);
        btnParticipar.setEnabled(false);
        btnParticipar.setText("Carregando evento...");
        btnLembrete.setVisibility(View.GONE);
        btnParticipar.setOnClickListener(w -> executarAcao());
        btnEditarEvento.setVisibility(View.GONE);
        btnEditarEvento.setOnClickListener(w -> {
            if (partida == null || uuid == null || enviando) return;
            getParentFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, CriarEventoApiFragment.novaEdicao(uuid))
                    .addToBackStack("editar_evento_api")
                    .commit();
        });
        btnTodos.setVisibility(View.GONE);
        btnTodos.setOnClickListener(w -> mostrarTodos());
        participantesAdapter = new ParticipanteApiAdapter(this::abrirPerfilPublico);
        RecyclerView recycler = v.findViewById(R.id.recyclerParticipantes);
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setNestedScrollingEnabled(false);
        recycler.setAdapter(participantesAdapter);
        txt(v, R.id.txtResumoListaParticipantes, "Buscando participantes...");
        txt(v, R.id.txtSituacao, "Carregando evento...");
        consultarUsuario();
        return v;
    }

    @Override public void onResume() {
        super.onResume();
        // Atualiza os dados ao voltar da edicao, sem reiniciar a Activity.
        if (getView() != null) carregarEvento();
    }

    private boolean autenticado() {
        return isAdded() && new SessaoApiRepository(requireContext()).estaAutenticado();
    }

    private void consultarUsuario() {
        if (!autenticado()) return;
        consultaUsuario = ApiClient.get().meuPerfil();
        consultaUsuario.enqueue(new Callback<UsuarioApiResponse>() {
            @Override public void onResponse(@NonNull Call<UsuarioApiResponse> c,
                                             @NonNull Response<UsuarioApiResponse> r) {
                if (!isAdded() || getView() == null || c.isCanceled()) return;
                if (r.isSuccessful() && r.body() != null) usuarioId = r.body().id;
                atualizarBotao();
            }
            @Override public void onFailure(@NonNull Call<UsuarioApiResponse> c, @NonNull Throwable e) { }
        });
    }

    private void carregarEvento() {
        if (uuid == null || uuid.trim().isEmpty()) return;
        if (consulta != null) consulta.cancel();
        consulta = ApiClient.get().buscarEvento(uuid);
        consulta.enqueue(new Callback<PartidaResponse>() {
            @Override public void onResponse(@NonNull Call<PartidaResponse> c,
                                             @NonNull Response<PartidaResponse> r) {
                if (!isAdded() || getView() == null || c.isCanceled()) return;
                if (!r.isSuccessful() || r.body() == null) {
                    txtSituacao.setText("Erro ao carregar: " + ApiErrors.mensagem(r));
                    return;
                }
                partida = r.body();
                preencher(getView(), partida);
                atualizarBotao();
                carregarParticipantes();
                // Reagenda se usuario participa; tambem cobre eventos criados antes da V10.6.
                if (Boolean.TRUE.equals(partida.usuarioParticipa)
                        && eventoVisual != null && eventoVisual.getInicioMillis() > System.currentTimeMillis()
                        && !"CANCELADA".equalsIgnoreCase(partida.situacao)) {
                    if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(requireContext(),
                            Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                        if (!permissaoSolicitada) {
                            permissaoSolicitada = true;
                            pedirNotificacao.launch(Manifest.permission.POST_NOTIFICATIONS);
                        }
                    } else sincronizarLembretesSilenciosamente();
                }
            }
            @Override public void onFailure(@NonNull Call<PartidaResponse> c, @NonNull Throwable e) {
                if (isAdded() && getView() != null && !c.isCanceled())
                    txtSituacao.setText("Sem conexão. Verifique sua internet e tente novamente.");
            }
        });
    }

    private void preencher(View v, PartidaResponse p) {
        eventoVisual = PartidaMapper.converter(p);
        if ("CANCELADA".equalsIgnoreCase(p.situacao)
                || "ENCERRADA".equalsIgnoreCase(p.situacao)
                || Boolean.FALSE.equals(p.usuarioParticipa)) {
            LembreteScheduler.cancelar(requireContext(), eventoVisual);
        }
        Evento e = eventoVisual;
        txt(v, R.id.txtDetalheTitulo, e.getTitulo());
        txt(v, R.id.txtDetalheEsporte, e.getEsporte().toUpperCase(new Locale("pt", "BR")));
        txt(v, R.id.txtDetalheDescricao, e.getDescricao());
        txt(v, R.id.txtDetalheData, e.getDataHorario());
        txt(v, R.id.txtDetalheOrganizador, e.getOrganizador());
        txt(v, R.id.txtDetalheLocal, e.getLocal());
        txt(v, R.id.txtDetalheParticipantes, e.isSemLimite()
                ? e.getParticipantes() + " participantes • sem limite"
                : e.getParticipantes() + " de " + e.getCapacidade() + " participantes");
        txt(v, R.id.txtDetalheVagas, e.isSemLimite() ? "Sem limite de vagas"
                : e.getVagasDisponiveis() + " vagas disponíveis");
        txt(v, R.id.txtHeroEmoji, "🏅");
        String endereco = p.local == null ? null : p.local.endereco;
        txt(v, R.id.txtDetalheEndereco, endereco == null ? "Endereço indisponível" : endereco);
        String nomeLocal = p.local == null || p.local.nome == null ? "" : p.local.nome;
        String busca = nomeLocal + (endereco == null || endereco.trim().isEmpty() ? "" : ", " + endereco);
        MaterialButton mapa = v.findViewById(R.id.btnVerMapa);
        mapa.setEnabled(!busca.trim().isEmpty());
        mapa.setOnClickListener(w -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(
                        "https://www.google.com/maps/search/?api=1&query=" + Uri.encode(busca))));
            } catch (ActivityNotFoundException ex) { aviso("Nenhum app disponível para mapa."); }
        });
        ImageView capa = v.findViewById(R.id.imgDetalheCapa);
        capa.setVisibility(View.GONE);
        v.findViewById(R.id.txtHeroEmoji).setVisibility(View.VISIBLE);
        v.findViewById(R.id.txtHeroSlogan).setVisibility(View.VISIBLE);
        if (e.getImagemUrl() != null && !e.getImagemUrl().trim().isEmpty()) {
            capa.setVisibility(View.VISIBLE);
            v.findViewById(R.id.txtHeroEmoji).setVisibility(View.GONE);
            v.findViewById(R.id.txtHeroSlogan).setVisibility(View.GONE);
            Glide.with(this).load(e.getImagemUrl()).centerCrop().into(capa);
            capa.setOnClickListener(w -> FotoEventoApiDialogFragment.novaInstancia(e.getImagemUrl())
                    .show(getParentFragmentManager(), "foto_capa_api"));
        }
    }

    private void atualizarBotao() {
        if (partida == null || btnParticipar == null) return;
        boolean dono = usuarioId != null && partida.criador != null
                && usuarioId.equals(partida.criador.id);
        String situacao = partida.situacao == null ? "" : partida.situacao;
        boolean participando = Boolean.TRUE.equals(partida.usuarioParticipa);
        boolean terminou = "ENCERRADA".equals(situacao) || "CANCELADA".equals(situacao);
        boolean iniciou = "EM_ANDAMENTO".equals(situacao);
        boolean lotada = "LOTADA".equals(situacao);
        btnParticipar.setEnabled(!enviando && autenticado() && (!terminou && (dono || (participando && !iniciou) || (!participando && !lotada && !iniciou))));
        btnParticipar.setText(!autenticado() ? "Entre na sua conta para participar" :
                dono ? "Cancelar evento (organizador)" :
                participando ? (iniciou || terminou ? "Você participa deste evento" : "Sair do evento") :
                lotada ? "Evento lotado" :
                iniciou ? "Evento já começou" :
                terminou ? "Evento encerrado" : "Participar do evento");
        btnLembrete.setVisibility(View.GONE); // 100% automatico na conta real.
        btnEditarEvento.setVisibility(autenticado() && dono && !terminou && !iniciou
                ? View.VISIBLE : View.GONE);
        txtSituacao.setText(rotuloSituacao(situacao)
                + (dono ? " • Organizado por você" : ""));
    }

    private String rotuloSituacao(String situacao) {
        if ("ABERTA".equalsIgnoreCase(situacao)) return "Inscrições abertas";
        if ("LOTADA".equalsIgnoreCase(situacao)) return "Vagas esgotadas";
        if ("EM_ANDAMENTO".equalsIgnoreCase(situacao)) return "Evento em andamento";
        if ("ENCERRADA".equalsIgnoreCase(situacao)) return "Evento encerrado";
        if ("CANCELADA".equalsIgnoreCase(situacao)) return "Evento cancelado";
        return "Informações do evento";
    }

    private void executarAcao() {
        if (partida == null || enviando || !autenticado()) return;
        boolean dono = usuarioId != null && partida.criador != null && usuarioId.equals(partida.criador.id);
        if (dono) {
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Cancelar este evento?")
                    .setMessage("O evento será cancelado e não aceitará novas participações.")
                    .setNegativeButton("Voltar", null)
                    .setPositiveButton("Cancelar evento", (d,w) -> cancelarEvento())
                    .show();
            return;
        }
        boolean participa = Boolean.TRUE.equals(partida.usuarioParticipa);
        if (participa) {
            new MaterialAlertDialogBuilder(requireContext())
                    .setTitle("Sair do evento?")
                    .setMessage("Você deixará de participar deste evento.")
                    .setNegativeButton("Continuar inscrito", null)
                    .setPositiveButton("Sair", (d,w) -> alterarParticipacao(false))
                    .show();
        } else alterarParticipacao(true);
    }

    private void alterarParticipacao(boolean entrar) {
        enviando = true; atualizarBotao();
        operacao = entrar ? ApiClient.get().participar(uuid) : ApiClient.get().sairDoEvento(uuid);
        operacao.enqueue(new Callback<PartidaResponse>() {
            @Override public void onResponse(@NonNull Call<PartidaResponse> c,
                                             @NonNull Response<PartidaResponse> r) {
                if (!isAdded() || getView() == null || c.isCanceled()) return;
                enviando = false;
                if (!r.isSuccessful() || r.body() == null) {
                    aviso(ApiErrors.mensagem(r)); atualizarBotao(); return;
                }
                if (!entrar && eventoVisual != null)
                    LembreteScheduler.cancelar(requireContext(), eventoVisual);
                aviso(entrar ? "Você entrou no evento!" : "Você saiu do evento.");
                carregarEvento();
                if (entrar) {
                    eventoVisual = PartidaMapper.converter(r.body());
                    // Inscricao confirmada: agenda automaticamente os horarios fixos.
                    sincronizarLembretesSilenciosamente();
                }
            }
            @Override public void onFailure(@NonNull Call<PartidaResponse> c, @NonNull Throwable e) {
                if (!isAdded() || getView() == null || c.isCanceled()) return;
                enviando = false;
                aviso("Falha de conexão. Reabra o evento para confirmar sua inscrição.");
                carregarEvento();
            }
        });
    }

    private void cancelarEvento() {
        enviando = true; atualizarBotao();
        Call<Void> call = ApiClient.get().cancelarEvento(uuid);
        call.enqueue(new Callback<Void>() {
            @Override public void onResponse(@NonNull Call<Void> c, @NonNull Response<Void> r) {
                if (!isAdded() || getView() == null) return;
                enviando = false;
                if (!r.isSuccessful()) { aviso(ApiErrors.mensagem(r)); atualizarBotao(); return; }
                if (eventoVisual != null) LembreteScheduler.cancelar(requireContext(), eventoVisual);
                aviso("Evento cancelado.");
                getParentFragmentManager().popBackStack();
            }
            @Override public void onFailure(@NonNull Call<Void> c, @NonNull Throwable e) {
                if (!isAdded() || getView() == null) return;
                enviando = false;
                aviso("Falha de conexão. Consulte o evento antes de tentar novamente.");
                carregarEvento();
            }
        });
    }

    private void carregarParticipantes() {
        if (!autenticado()) {
            txt(getView(), R.id.txtResumoListaParticipantes, "Entre na sua conta para ver os participantes.");
            getView().findViewById(R.id.recyclerParticipantes).setVisibility(View.GONE);
            btnTodos.setVisibility(View.GONE);
            return;
        }
        if (consultaParticipantes != null) consultaParticipantes.cancel();
        carregandoParticipantes = true;
        consultaParticipantes = ApiClient.get().listarParticipantes(uuid);
        consultaParticipantes.enqueue(new Callback<List<ParticipanteApiResponse>>() {
            @Override public void onResponse(@NonNull Call<List<ParticipanteApiResponse>> c,
                                             @NonNull Response<List<ParticipanteApiResponse>> r) {
                if (!isAdded() || getView() == null || c.isCanceled()) return;
                carregandoParticipantes = false;
                if (!r.isSuccessful() || r.body() == null) {
                    txt(getView(), R.id.txtResumoListaParticipantes, "Participantes: " + ApiErrors.mensagem(r));
                    return;
                }
                participantes = r.body();
                List<ParticipanteApiResponse> previa = participantes.subList(0, Math.min(5, participantes.size()));
                participantesAdapter.atualizar(previa);
                txt(getView(), R.id.txtResumoListaParticipantes, participantes.size() + " participante(s) confirmados");
                getView().findViewById(R.id.recyclerParticipantes).setVisibility(View.VISIBLE);
                getView().findViewById(R.id.txtListaParticipantesVazia)
                        .setVisibility(participantes.isEmpty() ? View.VISIBLE : View.GONE);
                btnTodos.setVisibility(participantes.size() > 5 ? View.VISIBLE : View.GONE);
            }
            @Override public void onFailure(@NonNull Call<List<ParticipanteApiResponse>> c, @NonNull Throwable e) {
                if (!isAdded() || getView() == null || c.isCanceled()) return;
                carregandoParticipantes = false;
                txt(getView(), R.id.txtResumoListaParticipantes, "Sem conexão para listar participantes.");
            }
        });
    }

    private void mostrarTodos() {
        if (carregandoParticipantes) return;
        View conteudo = LayoutInflater.from(requireContext())
                .inflate(R.layout.dialog_participantes_sportfy, null, false);
        RecyclerView lista = conteudo.findViewById(R.id.recyclerDialogParticipantes);
        lista.setLayoutManager(new LinearLayoutManager(requireContext()));
        androidx.appcompat.app.AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setView(conteudo).create();
        ParticipanteApiAdapter adapter = new ParticipanteApiAdapter(p -> {
            dialog.dismiss();
            abrirPerfilPublico(p);
        });
        adapter.atualizar(participantes);
        lista.setAdapter(adapter);
        conteudo.findViewById(R.id.btnFecharDialogParticipantes).setOnClickListener(w -> dialog.dismiss());
        dialog.show();
    }

    private void abrirPerfilPublico(ParticipanteApiResponse usuario) {
        if (!isAdded() || usuario == null || usuario.id == null || usuario.id.trim().isEmpty()) return;
        getParentFragmentManager().beginTransaction()
                .replace(R.id.fragment_container, PerfilPublicoApiFragment.novaInstancia(usuario.id))
                .addToBackStack("perfil_publico_api")
                .commit();
    }

    /** Teste independente dos tres horarios; so executado sob pedido do usuario. */
    /** Sem botao nem toast: so pede a permissao Android quando indispensavel. */
    private void sincronizarLembretesSilenciosamente() {
        if (!isAdded() || eventoVisual == null || partida == null) return;
        if (!Boolean.TRUE.equals(partida.usuarioParticipa)) return;
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            if (!permissaoSolicitada) {
                permissaoSolicitada = true;
                pedirNotificacao.launch(Manifest.permission.POST_NOTIFICATIONS);
            }
            return;
        }
        try {
            LembreteScheduler.sincronizarEvento(requireContext(), partida);
        } catch (Exception ex) {
            android.util.Log.w("SportfyLembrete", "Nao foi possivel sincronizar lembrete", ex);
        }
    }

    private void aviso(String texto) {
        if (isAdded()) Toast.makeText(requireContext(), texto, Toast.LENGTH_LONG).show();
    }
    private void txt(View v, int id, String valor) {
        if (v != null) ((TextView)v.findViewById(id)).setText(valor == null ? "" : valor);
    }
    @Override public void onDestroyView() {
        if (consulta != null) consulta.cancel();
        if (operacao != null) operacao.cancel();
        if (consultaUsuario != null) consultaUsuario.cancel();
        if (consultaParticipantes != null) consultaParticipantes.cancel();
        btnParticipar = null; btnLembrete = null; btnTodos = null;
        btnEditarEvento = null; txtSituacao = null;
        super.onDestroyView();
    }
}
