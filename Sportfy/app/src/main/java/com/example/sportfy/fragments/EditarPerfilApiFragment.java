package com.example.sportfy.fragments;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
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

import com.bumptech.glide.Glide;
import com.example.sportfy.R;
import com.example.sportfy.api.ApiClient;
import com.example.sportfy.api.ApiErrors;
import com.example.sportfy.api.UriImagemRequestBody;
import com.example.sportfy.api.dto.AtualizarPerfilRequest;
import com.example.sportfy.api.dto.EsporteResponse;
import com.example.sportfy.api.dto.ImagemUploadResponse;
import com.example.sportfy.api.dto.UsuarioApiResponse;
import com.example.sportfy.data.SessaoApiRepository;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;
import com.google.android.material.textfield.TextInputEditText;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import okhttp3.MultipartBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * V10.5: altera o perfil REAL via GET/PUT /api/usuarios/me.
 * Mantém os dados existentes ao carregar antes de permitir salvar.
 * O editor da demonstração permanece no EditarPerfilFragment antigo.
 */
public class EditarPerfilApiFragment extends Fragment {
    private View raiz;
    private TextInputEditText edtNome, edtTelefone, edtNivel, edtBio;
    private TextView status, avatar;
    private ImageView imagem;
    private ChipGroup chips;
    private MaterialButton salvar;

    private UsuarioApiResponse perfil;
    private final List<EsporteResponse> esportes = new ArrayList<>();
    private boolean perfilCarregado, esportesCarregados, salvando, removerFoto;
    private String fotoNovaUri;
    private String fotoJaEnviadaUri, fotoJaEnviadaUrl;

    private Call<UsuarioApiResponse> chamadaPerfil, chamadaSalvar;
    private Call<List<EsporteResponse>> chamadaEsportes;
    private Call<ImagemUploadResponse> chamadaUpload;

    private final ActivityResultLauncher<String[]> fotoPicker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null || !telaAtiva()) return;
                try {
                    requireContext().getContentResolver().takePersistableUriPermission(
                            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (SecurityException ignored) {
                    // Nem todo seletor de arquivos concede permissões persistentes.
                }
                fotoNovaUri = uri.toString();
                removerFoto = false;
                fotoJaEnviadaUri = null;
                fotoJaEnviadaUrl = null;
                mostrarImagem(uri);
                status.setText("Foto selecionada; será enviada quando você salvar.");
            });

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        raiz = inflater.inflate(R.layout.fragment_editar_perfil_api, container, false);
        View cabecalho = raiz.findViewById(R.id.headerEditarPerfilApi);
        final int topo = cabecalho.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(cabecalho, (v, insets) -> {
            int alto = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
            v.setPadding(v.getPaddingLeft(), topo + alto,
                    v.getPaddingRight(), v.getPaddingBottom());
            return insets;
        });
        ViewCompat.requestApplyInsets(cabecalho);

        edtNome = raiz.findViewById(R.id.edtNomeEditarApi);
        edtTelefone = raiz.findViewById(R.id.edtTelefoneEditarApi);
        edtNivel = raiz.findViewById(R.id.edtNivelEditarApi);
        edtBio = raiz.findViewById(R.id.edtBioEditarApi);
        status = raiz.findViewById(R.id.txtStatusEditarApi);
        avatar = raiz.findViewById(R.id.txtAvatarEditarApi);
        imagem = raiz.findViewById(R.id.imgFotoEditarApi);
        chips = raiz.findViewById(R.id.groupEsportesEditarApi);
        salvar = raiz.findViewById(R.id.btnSalvarEditarApi);

        raiz.findViewById(R.id.btnVoltarEditarApi).setOnClickListener(v -> voltar());
        raiz.findViewById(R.id.btnEscolherFotoApi).setOnClickListener(v ->
                fotoPicker.launch(new String[]{"image/jpeg", "image/png", "image/webp"}));
        raiz.findViewById(R.id.btnRemoverFotoApi).setOnClickListener(v -> {
            fotoNovaUri = null;
            removerFoto = true;
            fotoJaEnviadaUri = null;
            fotoJaEnviadaUrl = null;
            imagem.setImageDrawable(null);
            imagem.setVisibility(View.GONE);
            avatar.setVisibility(View.VISIBLE);
            status.setText("A foto será removida ao salvar as alterações.");
        });
        salvar.setOnClickListener(v -> iniciarSalvamento());
        return raiz;
    }

    @Override public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        if (!new SessaoApiRepository(requireContext()).estaAutenticado()) {
            status.setText("Sua sessão expirou. Faça login novamente.");
            return;
        }
        carregarPerfil();
        carregarEsportes();
    }

    private boolean telaAtiva() {
        return isAdded() && raiz != null && getView() == raiz;
    }

    private void carregarPerfil() {
        status.setText("Carregando os dados do seu perfil...");
        chamadaPerfil = ApiClient.get().meuPerfil();
        chamadaPerfil.enqueue(new Callback<UsuarioApiResponse>() {
            @Override public void onResponse(@NonNull Call<UsuarioApiResponse> call,
                                             @NonNull Response<UsuarioApiResponse> response) {
                if (!telaAtiva() || call.isCanceled()) return;
                if (!response.isSuccessful() || response.body() == null) {
                    status.setText("Não foi possível carregar seu perfil: " + ApiErrors.mensagem(response));
                    return;
                }
                perfil = response.body();
                if (perfil.nome == null || perfil.nome.trim().isEmpty()) {
                    status.setText("O servidor retornou um perfil sem nome. Não é seguro editar.");
                    return;
                }
                edtNome.setText(perfil.nome);
                edtTelefone.setText(perfil.telefone == null ? "" : perfil.telefone);
                edtNivel.setText(perfil.nivelHabilidade == null ? "" : perfil.nivelHabilidade.toString());
                edtBio.setText(perfil.bio == null ? "" : perfil.bio);
                atualizarAvatar(perfil.nome);
                if (fotoNovaUri != null) {
                    mostrarImagem(Uri.parse(fotoNovaUri));
                } else if (!removerFoto && perfil.fotoUrl != null
                        && (perfil.fotoUrl.startsWith("http://")
                        || perfil.fotoUrl.startsWith("https://"))) {
                    mostrarImagem(perfil.fotoUrl);
                }
                perfilCarregado = true;
                prepararSePronto();
            }
            @Override public void onFailure(@NonNull Call<UsuarioApiResponse> call,
                                            @NonNull Throwable erro) {
                if (telaAtiva() && !call.isCanceled())
                    status.setText("Falha ao carregar perfil. Verifique o Tailscale e abra a tela novamente.");
            }
        });
    }

    private void carregarEsportes() {
        chamadaEsportes = ApiClient.get().listarEsportes();
        chamadaEsportes.enqueue(new Callback<List<EsporteResponse>>() {
            @Override public void onResponse(@NonNull Call<List<EsporteResponse>> call,
                                             @NonNull Response<List<EsporteResponse>> response) {
                if (!telaAtiva() || call.isCanceled()) return;
                if (!response.isSuccessful() || response.body() == null) {
                    status.setText("Não foi possível carregar esportes. Reabra a tela para tentar novamente.");
                    return;
                }
                esportes.clear();
                for (EsporteResponse esporte : response.body()) {
                    if (esporte != null && esporte.id != null && esporte.nome != null) {
                        esportes.add(esporte);
                    }
                }
                esportesCarregados = true;
                prepararSePronto();
            }
            @Override public void onFailure(@NonNull Call<List<EsporteResponse>> call,
                                            @NonNull Throwable erro) {
                if (telaAtiva() && !call.isCanceled())
                    status.setText("Sem conexão para carregar os esportes. Reabra a tela e tente novamente.");
            }
        });
    }

    private void prepararSePronto() {
        if (!perfilCarregado || !esportesCarregados || !telaAtiva()) return;
        Set<Integer> favoritos = new HashSet<>();
        if (perfil.esportesFavoritos != null) {
            for (EsporteResponse esporte : perfil.esportesFavoritos) {
                if (esporte != null && esporte.id != null) favoritos.add(esporte.id);
            }
        }
        // Não permitir salvar se o servidor tiver favoritos ausentes do catálogo atual.
        // Do contrário a lista enviada apagaria essas associações sem aviso.
        Set<Integer> encontrados = new HashSet<>();
        chips.removeAllViews();
        for (EsporteResponse esporte : esportes) {
            Chip chip = new Chip(requireContext());
            chip.setText(esporte.nome);
            chip.setTag(esporte.id);
            chip.setCheckable(true);
            chip.setChecked(favoritos.contains(esporte.id));
            chip.setChipBackgroundColor(ColorStateList.valueOf(
                    ContextCompat.getColor(requireContext(), R.color.sportfy_card)));
            chip.setTextColor(ContextCompat.getColor(requireContext(), R.color.sportfy_verde));
            chips.addView(chip);
            encontrados.add(esporte.id);
        }
        if (!encontrados.containsAll(favoritos)) {
            status.setText("Há esportes favoritos ausentes do catálogo. Não salve antes de atualizar a API.");
            return;
        }
        salvar.setEnabled(true);
        status.setText("Atualize os campos e toque em Salvar alterações.");
    }

    private static String valor(TextInputEditText campo) {
        return campo.getText() == null ? "" : campo.getText().toString().trim();
    }

    private void iniciarSalvamento() {
        if (salvando || !perfilCarregado || !esportesCarregados) return;
        String nome = valor(edtNome);
        if (nome.length() < 2 || nome.length() > 100) {
            edtNome.setError("Nome deve ter entre 2 e 100 caracteres."); return;
        }
        String nivelTexto = valor(edtNivel);
        Integer nivel = null;
        if (!nivelTexto.isEmpty()) {
            try { nivel = Integer.parseInt(nivelTexto); }
            catch (NumberFormatException ignored) { edtNivel.setError("Use um número de 1 a 5."); return; }
            if (nivel < 1 || nivel > 5) { edtNivel.setError("Use um número de 1 a 5."); return; }
        }
        if (valor(edtBio).length() > 500) { edtBio.setError("No máximo 500 caracteres."); return; }
        String telefone = valor(edtTelefone);
        if (telefone.length() > 20) { edtTelefone.setError("No máximo 20 caracteres."); return; }

        List<Integer> selecionados = new ArrayList<>();
        for (int i = 0; i < chips.getChildCount(); i++) {
            View item = chips.getChildAt(i);
            if (item instanceof Chip && ((Chip)item).isChecked()) {
                Object tag = item.getTag();
                if (tag instanceof Integer) selecionados.add((Integer) tag);
            }
        }
        if (selecionados.size() > 20) {
            status.setText("Escolha no máximo 20 esportes favoritos."); return;
        }
        AtualizarPerfilRequest req = new AtualizarPerfilRequest();
        req.nome = nome;
        req.telefone = telefone.isEmpty() ? null : telefone;
        req.nivelHabilidade = nivel;
        String bio = valor(edtBio);
        req.bio = bio.isEmpty() ? null : bio;
        req.fotoUrl = removerFoto ? null : perfil.fotoUrl;
        req.esportesFavoritosIds = selecionados;
        salvando = true;
        salvar.setEnabled(false);
        salvar.setText("Salvando...");
        if (fotoNovaUri != null && !removerFoto) {
            enviarFotoAntes(req);
        } else {
            salvarPerfil(req);
        }
    }

    private void enviarFotoAntes(AtualizarPerfilRequest req) {
        if (fotoNovaUri.equals(fotoJaEnviadaUri) && fotoJaEnviadaUrl != null) {
            req.fotoUrl = fotoJaEnviadaUrl;
            salvarPerfil(req);
            return;
        }
        status.setText("Enviando foto de perfil...");
        try {
            Uri uri = Uri.parse(fotoNovaUri);
            UriImagemRequestBody corpo = new UriImagemRequestBody(
                    requireContext().getContentResolver(), uri);
            String extensao = "jpg";
            if (corpo.contentType() != null) {
                String tipo = corpo.contentType().toString();
                if ("image/png".equals(tipo)) extensao = "png";
                else if ("image/webp".equals(tipo)) extensao = "webp";
            }
            MultipartBody.Part parte = MultipartBody.Part.createFormData(
                    "arquivo", "perfil_sportfy." + extensao, corpo);
            chamadaUpload = ApiClient.get().enviarImagem(parte);
            chamadaUpload.enqueue(new Callback<ImagemUploadResponse>() {
                @Override public void onResponse(@NonNull Call<ImagemUploadResponse> call,
                                                 @NonNull Response<ImagemUploadResponse> resposta) {
                    if (!telaAtiva() || call.isCanceled()) return;
                    if (!resposta.isSuccessful() || resposta.body() == null
                            || resposta.body().url == null || resposta.body().url.trim().isEmpty()) {
                        falhou("Não foi possível enviar a foto: " + ApiErrors.mensagem(resposta));
                        return;
                    }
                    fotoJaEnviadaUri = fotoNovaUri;
                    fotoJaEnviadaUrl = resposta.body().url;
                    Log.d("SportfyFoto", "Upload da foto concluído: " + fotoJaEnviadaUrl);
                    req.fotoUrl = fotoJaEnviadaUrl;
                    salvarPerfil(req);
                }
                @Override public void onFailure(@NonNull Call<ImagemUploadResponse> call,
                                                @NonNull Throwable erro) {
                    if (telaAtiva() && !call.isCanceled())
                        falhou("Falha no envio da foto. Confira a rede Tailscale e o formato JPG/PNG/WEBP.");
                }
            });
        } catch (IllegalArgumentException | SecurityException erro) {
            falhou("Não foi possível ler a foto selecionada: " + erro.getMessage());
        }
    }

    private void salvarPerfil(AtualizarPerfilRequest req) {
        status.setText("Salvando dados do perfil no servidor...");
        chamadaSalvar = ApiClient.get().atualizarMeuPerfil(req);
        chamadaSalvar.enqueue(new Callback<UsuarioApiResponse>() {
            @Override public void onResponse(@NonNull Call<UsuarioApiResponse> call,
                                             @NonNull Response<UsuarioApiResponse> resposta) {
                if (!telaAtiva() || call.isCanceled()) return;
                if (!resposta.isSuccessful() || resposta.body() == null) {
                    falhou("Não foi possível salvar o perfil: " + ApiErrors.mensagem(resposta));
                    return;
                }
                salvando = false;
                // A API pode salvar os outros campos e devolver uma fotoUrl vazia.
                // Não exibir sucesso da foto sem verificar o retorno do PUT.
                String urlRetornada = resposta.body().fotoUrl;
                if (req.fotoUrl != null && !req.fotoUrl.trim().isEmpty()
                        && (urlRetornada == null || urlRetornada.trim().isEmpty())) {
                    Log.w("SportfyFoto", "PUT do perfil retornou fotoUrl vazia após upload");
                    Toast.makeText(requireContext(),
                            "Perfil salvo, mas a API não confirmou a foto. Veja o Logcat.",
                            Toast.LENGTH_LONG).show();
                } else {
                    Log.d("SportfyFoto", "PUT do perfil concluído; fotoUrl "
                            + (urlRetornada == null ? "vazia" : "presente"));
                    Toast.makeText(requireContext(), "Perfil atualizado no Sportfy!", Toast.LENGTH_SHORT).show();
                }
                voltar();
            }
            @Override public void onFailure(@NonNull Call<UsuarioApiResponse> call,
                                            @NonNull Throwable erro) {
                if (telaAtiva() && !call.isCanceled())
                    falhou("Não foi possível confirmar o salvamento. Confira sua conexão e tente novamente.");
            }
        });
    }

    private void falhou(String mensagem) {
        salvando = false;
        if (!telaAtiva()) return;
        salvar.setEnabled(true);
        salvar.setText("Salvar alterações");
        status.setText(mensagem);
    }

    private void mostrarImagem(Object urlOuUri) {
        if (!telaAtiva()) return;
        imagem.setVisibility(View.VISIBLE);
        avatar.setVisibility(View.GONE);
        Glide.with(this).load(urlOuUri).into(imagem);
    }

    private void atualizarAvatar(String nome) {
        String[] partes = nome.trim().split("\\s+");
        String iniciais = partes.length > 0 && !partes[0].isEmpty()
                ? partes[0].substring(0, 1).toUpperCase() : "S";
        if (partes.length > 1 && !partes[partes.length - 1].isEmpty())
            iniciais += partes[partes.length - 1].substring(0, 1).toUpperCase();
        avatar.setText(iniciais);
    }

    private void voltar() {
        if (!isAdded()) return;
        getParentFragmentManager().popBackStack();
    }

    @Override public void onDestroyView() {
        if (chamadaPerfil != null) chamadaPerfil.cancel();
        if (chamadaEsportes != null) chamadaEsportes.cancel();
        if (chamadaUpload != null) chamadaUpload.cancel();
        if (chamadaSalvar != null) chamadaSalvar.cancel();
        raiz = null;
        super.onDestroyView();
    }
}
