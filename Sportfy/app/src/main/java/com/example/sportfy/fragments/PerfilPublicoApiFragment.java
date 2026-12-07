package com.example.sportfy.fragments;

import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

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
import com.example.sportfy.api.ApiClient;
import com.example.sportfy.api.ApiErrors;
import com.example.sportfy.api.dto.EsporteResponse;
import com.example.sportfy.api.dto.UsuarioApiResponse;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.List;
import java.util.Locale;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** Exibe SOMENTE os dados publicos devolvidos por GET /api/usuarios/{id}. */
public class PerfilPublicoApiFragment extends Fragment {
    private static final String ARG_USUARIO_ID = "usuario_id";
    private View tela;
    private Call<UsuarioApiResponse> consulta;

    public static PerfilPublicoApiFragment novaInstancia(String id) {
        PerfilPublicoApiFragment fragment = new PerfilPublicoApiFragment();
        Bundle args = new Bundle();
        args.putString(ARG_USUARIO_ID, id);
        fragment.setArguments(args);
        return fragment;
    }

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater,
                                                 @Nullable ViewGroup container, @Nullable Bundle state) {
        tela = inflater.inflate(R.layout.fragment_perfil_publico_api, container, false);
        tela.findViewById(R.id.btnVoltarPerfilPublico).setOnClickListener(v ->
                getParentFragmentManager().popBackStack());

        View conteudo = tela.findViewById(R.id.conteudoPerfilPublico);
        int paddingInicial = conteudo.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(conteudo, (v, insets) -> {
            int topo = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
            v.setPadding(v.getPaddingLeft(), paddingInicial + topo,
                    v.getPaddingRight(), v.getPaddingBottom());
            return insets;
        });
        ViewCompat.requestApplyInsets(conteudo);

        String id = requireArguments().getString(ARG_USUARIO_ID);
        if (id == null || id.trim().isEmpty()) {
            txt(R.id.txtNomePublico, "Participante não encontrado");
            return tela;
        }
        txt(R.id.txtNomePublico, "Carregando perfil...");
        txt(R.id.txtBioPublico, "Buscando informações públicas no Sportfy.");
        consulta = ApiClient.get().perfilPublico(id);
        consulta.enqueue(new Callback<UsuarioApiResponse>() {
            @Override public void onResponse(@NonNull Call<UsuarioApiResponse> call,
                                             @NonNull Response<UsuarioApiResponse> resposta) {
                if (!isAdded() || tela == null || call.isCanceled()) return;
                if (!resposta.isSuccessful() || resposta.body() == null) {
                    txt(R.id.txtNomePublico, "Perfil indisponível");
                    txt(R.id.txtBioPublico, ApiErrors.mensagem(resposta));
                    return;
                }
                preencher(resposta.body());
            }

            @Override public void onFailure(@NonNull Call<UsuarioApiResponse> call,
                                            @NonNull Throwable erro) {
                if (!isAdded() || tela == null || call.isCanceled()) return;
                txt(R.id.txtNomePublico, "Não foi possível abrir o perfil");
                txt(R.id.txtBioPublico, "Confira a conexão com o servidor e tente novamente.");
            }
        });
        return tela;
    }

    private void preencher(UsuarioApiResponse usuario) {
        String nome = usuario.nome == null || usuario.nome.trim().isEmpty()
                ? "Atleta Sportfy" : usuario.nome.trim();
        txt(R.id.txtNomePublico, nome);
        txt(R.id.txtBioPublico, usuario.bio == null || usuario.bio.trim().isEmpty()
                ? "Este atleta ainda não cadastrou uma biografia." : usuario.bio);
        txt(R.id.txtNivelPublico, usuario.nivelHabilidade == null
                ? "Nível de habilidade não informado"
                : "Nível de habilidade: " + usuario.nivelHabilidade + "/5");

        final TextView iniciais = tela.findViewById(R.id.txtAvatarPublico);
        final ImageView foto = tela.findViewById(R.id.imgFotoPublico);
        String[] partes = nome.split("\\s+");
        String abreviado = partes[0].substring(0,1)
                + (partes.length > 1 ? partes[partes.length - 1].substring(0,1) : "");
        iniciais.setText(abreviado.toUpperCase(new Locale("pt", "BR")));
        Glide.with(this).clear(foto);
        iniciais.setVisibility(View.VISIBLE);
        foto.setVisibility(View.GONE);
        String fotoUrl = usuario.fotoUrl == null ? "" : usuario.fotoUrl.trim();
        Log.d("SportfyFoto", "Perfil público: fotoUrl "
                + (fotoUrl.isEmpty() ? "não cadastrada" : "recebida: " + fotoUrl));
        if (fotoUrl.startsWith("https://") || fotoUrl.startsWith("http://")) {
            foto.setVisibility(View.INVISIBLE); // mantem as dimensões para o Glide
            Glide.with(this).load(fotoUrl).centerCrop()
                    .listener(new RequestListener<Drawable>() {
                        @Override public boolean onLoadFailed(@Nullable GlideException ex,
                                                              Object model, Target<Drawable> target, boolean isFirst) {
                            Log.e("SportfyFoto", "Falha ao baixar a foto do perfil público", ex);
                            if (tela != null) {
                                foto.setVisibility(View.GONE);
                                iniciais.setVisibility(View.VISIBLE);
                            }
                            return false;
                        }
                        @Override public boolean onResourceReady(Drawable resource,
                                                                 Object model, Target<Drawable> target, DataSource source, boolean isFirst) {
                            Log.d("SportfyFoto", "Foto do perfil público carregada com sucesso");
                            if (tela != null) {
                                iniciais.setVisibility(View.GONE);
                                foto.setVisibility(View.VISIBLE);
                            }
                            return false;
                        }
                    }).into(foto);
        }

        ChipGroup grupo = tela.findViewById(R.id.groupEsportesPublico);
        grupo.removeAllViews();
        List<EsporteResponse> esportes = usuario.esportesFavoritos;
        boolean vazio = esportes == null || esportes.isEmpty();
        tela.findViewById(R.id.txtEsportesVaziosPublico).setVisibility(vazio ? View.VISIBLE : View.GONE);
        if (!vazio) {
            for (EsporteResponse esporte : esportes) {
                if (esporte == null || esporte.nome == null || esporte.nome.trim().isEmpty()) continue;
                Chip chip = new Chip(requireContext());
                chip.setText(esporte.nome);
                chip.setCheckable(false);
                chip.setClickable(false);
                chip.setTextColor(ContextCompat.getColor(requireContext(), R.color.sportfy_verde));
                chip.setChipBackgroundColor(ColorStateList.valueOf(
                        ContextCompat.getColor(requireContext(), R.color.sportfy_card)));
                grupo.addView(chip);
            }
        }
    }

    private void txt(int id, String valor) {
        if (tela != null) ((TextView) tela.findViewById(id)).setText(valor);
    }

    @Override public void onDestroyView() {
        if (consulta != null) consulta.cancel();
        tela = null;
        super.onDestroyView();
    }
}
