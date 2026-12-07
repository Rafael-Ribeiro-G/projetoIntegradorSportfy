package com.example.sportfy.fragments;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.util.Log;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.text.InputType;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;
import com.bumptech.glide.Glide;
import com.bumptech.glide.load.DataSource;
import com.bumptech.glide.load.engine.GlideException;
import com.bumptech.glide.request.RequestListener;
import com.bumptech.glide.request.target.Target;
import com.example.sportfy.R;
import com.example.sportfy.activities.LoginActivity;
import com.example.sportfy.api.ApiClient;
import com.example.sportfy.api.ApiErrors;
import com.example.sportfy.api.dto.EsporteResponse;
import com.example.sportfy.api.dto.MinhasPartidasResponse;
import com.example.sportfy.api.dto.UsuarioApiResponse;
import com.example.sportfy.api.dto.ConfirmarSenhaRequest;
import com.example.sportfy.data.SessaoApiRepository;
import com.example.sportfy.notificacoes.LembreteScheduler;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import java.util.List;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Perfil V12: apenas a conta autenticada da API; sem dados de demonstração.
 */
public class PerfilFragment extends Fragment {
    private View tela;
    private Call<UsuarioApiResponse> perfilCall;
    private Call<MinhasPartidasResponse> contagensCall;
    private Call<Void> exclusaoCall;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        tela = inflater.inflate(R.layout.fragment_perfil, container, false);
        View conteudo = tela.findViewById(R.id.conteudoPerfil);
        int paddingTopo = conteudo.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(conteudo, (v, insets) -> {
            int barra = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
            v.setPadding(v.getPaddingLeft(), paddingTopo + barra, v.getPaddingRight(), v.getPaddingBottom());
            return insets;
        });
        ViewCompat.requestApplyInsets(conteudo);

        tela.findViewById(R.id.btnEditarPerfil).setOnClickListener(v -> {
            Fragment edicao = new EditarPerfilApiFragment();
            getParentFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, edicao)
                    .addToBackStack("editar_perfil").commit();
        });

        tela.findViewById(R.id.btnSairPerfil).setOnClickListener(v ->
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Sair da conta?")
                        .setMessage("Você precisará fazer login novamente com sua conta Sportfy.")
                        .setNegativeButton("Cancelar", null)
                        .setPositiveButton("Sair", (dialog, which) -> {
                            LembreteScheduler.cancelarTodos(requireContext());
                            new SessaoApiRepository(requireContext()).sair();
                            irParaLogin();
                        }).show());

        tela.findViewById(R.id.btnGerenciarConta).setOnClickListener(v ->
                new MaterialAlertDialogBuilder(requireContext())
                        .setTitle("Privacidade e segurança")
                        .setMessage("Você pode encerrar sua conta e solicitar a exclusão dos dados "
                                + "associados a ela. Essa ação é permanente.")
                        .setNegativeButton("Voltar", null)
                        .setPositiveButton("Excluir minha conta", (dialogo, qual) -> confirmarExclusaoReal())
                        .show());
        FloatingActionButton fab = tela.findViewById(R.id.fabChatbot);
        fab.setOnClickListener(v -> {
            getParentFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, new SportiaFragment())
                    .addToBackStack("sportia")
                    .commit();
        });
        return tela;
    }

    @Override public void onResume() {
        super.onResume();
        if (tela == null) return;
        prepararPerfilReal();
        carregarPerfilApi();
        carregarContagens();
    }

    private void prepararPerfilReal() {
        txt(R.id.txtNomePerfil, "Carregando seu perfil...");
        txt(R.id.txtUsuarioPerfil, "Sportfy");
        txt(R.id.txtBioPerfil, "Carregando informações...");
        txt(R.id.txtTotalParticipando, "—");
        txt(R.id.txtTotalCriados, "—");
        txt(R.id.txtTotalEsportes, "—");
        txt(R.id.txtAvatarPerfil, "S");
        tela.findViewById(R.id.txtAvatarPerfil).setVisibility(View.VISIBLE);
        tela.findViewById(R.id.imgFotoPerfil).setVisibility(View.GONE);
        ((ChipGroup)tela.findViewById(R.id.groupEsportesPerfil)).removeAllViews();
        tela.findViewById(R.id.txtEsportesVazios).setVisibility(View.GONE);
    }

    private void carregarPerfilApi() {
        if (perfilCall != null) perfilCall.cancel();
        perfilCall = ApiClient.get().meuPerfil();
        perfilCall.enqueue(new Callback<UsuarioApiResponse>() {
            @Override public void onResponse(@NonNull Call<UsuarioApiResponse> call,
                                             @NonNull Response<UsuarioApiResponse> response) {
                if (!isAdded() || tela == null || call.isCanceled()) return;
                if (response.code() == 401) { sessaoExpirada(); return; }
                if (!response.isSuccessful() || response.body() == null) {
                    txt(R.id.txtNomePerfil, "Falha ao carregar perfil");
                    txt(R.id.txtBioPerfil, ApiErrors.mensagem(response));
                    return;
                }
                preencherPerfilRemoto(response.body());
            }
            @Override public void onFailure(@NonNull Call<UsuarioApiResponse> call, @NonNull Throwable t) {
                if (isAdded() && tela != null && !call.isCanceled()) {
                    txt(R.id.txtNomePerfil, "Sem conexão com seu perfil");
                    txt(R.id.txtBioPerfil, "Confira o Tailscale e tente abrir o Perfil novamente.");
                }
            }
        });
    }

    private void carregarContagens() {
        if (contagensCall != null) contagensCall.cancel();
        contagensCall = ApiClient.get().minhasPartidas();
        contagensCall.enqueue(new Callback<MinhasPartidasResponse>() {
            @Override public void onResponse(@NonNull Call<MinhasPartidasResponse> call,
                                             @NonNull Response<MinhasPartidasResponse> response) {
                if (!isAdded() || tela == null || call.isCanceled()) return;
                if (response.isSuccessful() && response.body() != null) {
                    txt(R.id.txtTotalCriados, String.valueOf(contarEventosAtivos(response.body().criadas)));
                    txt(R.id.txtTotalParticipando, String.valueOf(contarEventosAtivos(response.body().participando)));
                }
            }
            @Override public void onFailure(@NonNull Call<MinhasPartidasResponse> call, @NonNull Throwable t) { }
        });
    }

    private int contarEventosAtivos(List<com.example.sportfy.api.dto.PartidaResponse> lista) {
        if (lista == null) return 0;
        int total = 0;
        for (com.example.sportfy.api.dto.PartidaResponse p : lista) {
            if (p != null && !"CANCELADA".equalsIgnoreCase(p.situacao)) total++;
        }
        return total;
    }

    private void preencherPerfilRemoto(UsuarioApiResponse u) {
        String nome = u.nome == null ? "Atleta Sportfy" : u.nome;
        txt(R.id.txtNomePerfil, nome);
        txt(R.id.txtUsuarioPerfil, u.email == null ? "Sportfy" : u.email);
        txt(R.id.txtBioPerfil, u.bio == null || u.bio.trim().isEmpty()
                ? "Adicione uma biografia ao seu perfil." : u.bio);
        txt(R.id.txtAvatarPerfil, iniciais(nome));
        ImageView foto = tela.findViewById(R.id.imgFotoPerfil);
        TextView avatar = tela.findViewById(R.id.txtAvatarPerfil);
        // A imagem não pode ficar GONE durante o carregamento: o Glide precisa
        // das dimensões da ImageView para concluir a requisição.
        Glide.with(this).clear(foto);
        foto.setVisibility(View.GONE);
        avatar.setVisibility(View.VISIBLE);
        String fotoUrl = u.fotoUrl == null ? "" : u.fotoUrl.trim();
        Log.d("SportfyFoto", "Perfil próprio: fotoUrl "
                + (fotoUrl.isEmpty() ? "não cadastrada" : "recebida: " + fotoUrl));
        if (fotoUrl.startsWith("https://") || fotoUrl.startsWith("http://")) {
            foto.setVisibility(View.INVISIBLE); // ocupa espaço, mas deixa as iniciais visíveis
            Glide.with(this).load(fotoUrl).centerCrop().listener(new RequestListener<Drawable>() {
                @Override public boolean onLoadFailed(@Nullable GlideException e, Object model,
                                                      Target<Drawable> target, boolean isFirstResource) {
                    Log.e("SportfyFoto", "Falha ao baixar a foto do perfil próprio", e);
                    if (isAdded() && tela != null) {
                        foto.setVisibility(View.GONE);
                        avatar.setVisibility(View.VISIBLE);
                    }
                    return false;
                }
                @Override public boolean onResourceReady(Drawable resource, Object model,
                                                         Target<Drawable> target, DataSource dataSource, boolean isFirstResource) {
                    Log.d("SportfyFoto", "Foto do perfil próprio carregada com sucesso");
                    if (isAdded() && tela != null) {
                        avatar.setVisibility(View.GONE);
                        foto.setVisibility(View.VISIBLE);
                    }
                    return false;
                }
            }).into(foto);
        }
        ChipGroup grupo = tela.findViewById(R.id.groupEsportesPerfil);
        grupo.removeAllViews();
        if (u.esportesFavoritos != null) {
            for (EsporteResponse esporte : u.esportesFavoritos) {
                if (esporte == null || esporte.nome == null) continue;
                adicionarChip(grupo, esporte.nome);
            }
        }
        int total = u.esportesFavoritos == null ? 0 : u.esportesFavoritos.size();
        txt(R.id.txtTotalEsportes, String.valueOf(total));
        tela.findViewById(R.id.txtEsportesVazios).setVisibility(total == 0 ? View.VISIBLE : View.GONE);
    }

    private String iniciais(String nome) {
        String[] partes = nome.trim().split("\\s+");
        if (partes.length == 0 || partes[0].isEmpty()) return "S";
        String primeiro = partes[0].substring(0, 1).toUpperCase();
        if (partes.length == 1) return primeiro;
        return primeiro + partes[partes.length - 1].substring(0, 1).toUpperCase();
    }

    private void txt(int id, String valor) { ((TextView)tela.findViewById(id)).setText(valor); }

    private void adicionarChip(ChipGroup grupo, String nomeEsporte) {
        Chip chip = new Chip(requireContext());
        chip.setText(nomeEsporte);
        chip.setClickable(false);
        chip.setCheckable(false);
        chip.setChipBackgroundColor(ColorStateList.valueOf(
                ContextCompat.getColor(requireContext(), R.color.sportfy_card)));
        chip.setTextColor(ContextCompat.getColor(requireContext(), R.color.sportfy_verde));
        grupo.addView(chip);
    }





    /** Exclui de verdade no servidor apenas apos senha e confirmacao explicita. */
    private void confirmarExclusaoReal() {
        if (!isAdded() || exclusaoCall != null) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Excluir minha conta Sportfy?")
                .setMessage("Essa ação é permanente. O servidor também removerá os eventos que você criou. "
                        + "Para continuar, confirme sua senha.")
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Continuar", (dialogo, qual) -> pedirSenhaParaExcluir())
                .show();
    }

    private void pedirSenhaParaExcluir() {
        EditText senha = new EditText(requireContext());
        senha.setHint("Senha atual");
        senha.setSingleLine(true);
        senha.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        int margem = (int) (20 * getResources().getDisplayMetrics().density);
        senha.setPadding(margem, margem, margem, margem);
        androidx.appcompat.app.AlertDialog dialogo = new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Confirmação de exclusão")
                .setMessage("Digite a senha da sua conta para excluir seus dados do servidor.")
                .setView(senha)
                .setNegativeButton("Cancelar", null)
                .setPositiveButton("Excluir definitivamente", null)
                .create();
        dialogo.setOnShowListener(ignorado -> dialogo.getButton(
                androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String valor = senha.getText() == null ? "" : senha.getText().toString();
            if (valor.isEmpty()) {
                senha.setError("Informe sua senha atual.");
                return;
            }
            if (exclusaoCall != null) return;
            dialogo.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(false);
            exclusaoCall = ApiClient.get().excluirMinhaConta(new ConfirmarSenhaRequest(valor));
            senha.setText("");
            exclusaoCall.enqueue(new Callback<Void>() {
                @Override public void onResponse(@NonNull Call<Void> call,
                                                 @NonNull Response<Void> response) {
                    exclusaoCall = null;
                    if (!isAdded() || tela == null) return;
                    if (response.isSuccessful()) {
                        dialogo.dismiss();
                        Toast.makeText(requireContext(), "Conta excluída no servidor.", Toast.LENGTH_LONG).show();
                        LembreteScheduler.cancelarTodos(requireContext());
                        new SessaoApiRepository(requireContext()).sair();
                        irParaLogin();
                    } else {
                        dialogo.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                        Toast.makeText(requireContext(), ApiErrors.mensagem(response), Toast.LENGTH_LONG).show();
                    }
                }
                @Override public void onFailure(@NonNull Call<Void> call, @NonNull Throwable erro) {
                    exclusaoCall = null;
                    if (!isAdded() || tela == null || call.isCanceled()) return;
                    dialogo.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                    Toast.makeText(requireContext(),
                            "Não foi possível confirmar a exclusão. Verifique a conexão e seu perfil no servidor.",
                            Toast.LENGTH_LONG).show();
                }
            });
        }));
        dialogo.show();
    }

    private void sessaoExpirada() {
        Toast.makeText(requireContext(), "Sessão expirada. Entre novamente.", Toast.LENGTH_LONG).show();
        LembreteScheduler.cancelarTodos(requireContext());
        new SessaoApiRepository(requireContext()).sair();
        irParaLogin();
    }
    private void irParaLogin() {
        Intent login = new Intent(requireContext(), LoginActivity.class);
        login.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(login);
        requireActivity().finish();
    }

    @Override public void onDestroyView() {
        if (perfilCall != null) perfilCall.cancel();
        if (contagensCall != null) contagensCall.cancel();
        if (exclusaoCall != null) exclusaoCall.cancel();
        exclusaoCall = null;
        tela = null;
        super.onDestroyView();
    }
}
