package com.example.sportfy.fragments;

import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import com.example.sportfy.R;
import com.example.sportfy.api.ChatApiClient;
import java.util.ArrayList;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** V11: tela de dúvidas SportIA integrada ao Spring Boot com JWT. */
public class SportiaFragment extends Fragment {
    private final ArrayList<String> mensagens = new ArrayList<>();
    private final ArrayList<Boolean> enviadas = new ArrayList<>();
    private ChatApiClient.ChatApi api;
    private Call<ChatApiClient.Resposta> chamada;
    private LinearLayout lista;
    private ScrollView rolagem;
    private EditText entrada;
    private Button enviar;
    private ProgressBar carregando;
    private TextView status;
    private boolean aguardando;

    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle estado) {
        View raiz = inflater.inflate(R.layout.fragment_sportia, container, false);
        api = ChatApiClient.criar(requireContext());
        lista = raiz.findViewById(R.id.listaMensagensSportia);
        rolagem = raiz.findViewById(R.id.scrollMensagensSportia);
        entrada = raiz.findViewById(R.id.inputPerguntaSportia);
        enviar = raiz.findViewById(R.id.btnEnviarSportia);
        carregando = raiz.findViewById(R.id.loadingSportia);
        status = raiz.findViewById(R.id.statusSportia);
        raiz.findViewById(R.id.btnVoltarSportia).setOnClickListener(v ->
                getParentFragmentManager().popBackStack());
        enviar.setOnClickListener(v -> enviarPergunta());
        entrada.setOnEditorActionListener((v, actionId, event) -> {
            enviarPergunta();
            return true;
        });
        if (mensagens.isEmpty()) adicionar("Olá! Sou o SportIA 💚 Pergunte como usar o Sportfy!", false);
        else for (int i = 0; i < mensagens.size(); i++) adicionarBolha(mensagens.get(i), enviadas.get(i));
        atualizarStatus();
        return raiz;
    }

    private void adicionar(String texto, boolean doUsuario) {
        mensagens.add(texto);
        enviadas.add(doUsuario);
        adicionarBolha(texto, doUsuario);
    }

    private void adicionarBolha(String texto, boolean doUsuario) {
        if (lista == null) return;
        TextView bolha = new TextView(requireContext());
        int cor = ContextCompat.getColor(requireContext(),
                doUsuario ? R.color.sportfy_verde_escuro : R.color.sportfy_card);
        int textoCor = ContextCompat.getColor(requireContext(), R.color.sportfy_branco);
        GradientDrawable fundo = new GradientDrawable();
        fundo.setColor(cor);
        fundo.setCornerRadius(16 * getResources().getDisplayMetrics().density);
        bolha.setBackground(fundo);
        bolha.setTextColor(textoCor);
        bolha.setTextSize(15);
        int p = Math.round(13 * getResources().getDisplayMetrics().density);
        bolha.setPadding(p, p, p, p);
        bolha.setText(texto);
        bolha.setMaxWidth((int) (getResources().getDisplayMetrics().widthPixels * 0.8f));
        LinearLayout.LayoutParams parametros = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        parametros.gravity = doUsuario ? Gravity.END : Gravity.START;
        int m = Math.round(5 * getResources().getDisplayMetrics().density);
        parametros.setMargins(m, m, m, m);
        lista.addView(bolha, parametros);
        rolagem.post(() -> rolagem.fullScroll(View.FOCUS_DOWN));
    }

    private void enviarPergunta() {
        if (aguardando || entrada == null) return;
        String pergunta = entrada.getText().toString().trim();
        if (pergunta.isEmpty()) { entrada.setError("Digite uma pergunta."); return; }
        if (pergunta.length() > 1000) { entrada.setError("Máximo de 1000 caracteres."); return; }
        adicionar(pergunta, true);
        entrada.setText("");
        aguardando = true;
        atualizarStatus();
        chamada = api.enviar(new ChatApiClient.Pergunta(pergunta));
        chamada.enqueue(new Callback<ChatApiClient.Resposta>() {
            @Override public void onResponse(@NonNull Call<ChatApiClient.Resposta> call,
                                             @NonNull Response<ChatApiClient.Resposta> resposta) {
                if (!isAdded() || lista == null || call.isCanceled()) return;
                aguardando = false;
                atualizarStatus();
                if (resposta.isSuccessful() && resposta.body() != null
                        && resposta.body().resposta != null) {
                    adicionar(resposta.body().resposta, false);
                } else if (resposta.code() == 401 || resposta.code() == 403) {
                    adicionar("Sua sessão expirou. Entre na conta novamente.", false);
                } else if (resposta.code() == 503 || resposta.code() == 504 || resposta.code() == 502) {
                    adicionar("O SportIA está indisponível. Tente novamente daqui a pouco.", false);
                } else {
                    adicionar("Não consegui responder agora (HTTP " + resposta.code() + ").", false);
                }
            }
            @Override public void onFailure(@NonNull Call<ChatApiClient.Resposta> call,
                                            @NonNull Throwable erro) {
                if (!isAdded() || lista == null || call.isCanceled()) return;
                aguardando = false;
                atualizarStatus();
                adicionar("Sem conexão com o assistente. Confira a rede e tente novamente.", false);
            }
        });
    }

    private void atualizarStatus() {
        if (lista == null) return;
        enviar.setEnabled(!aguardando);
        carregando.setVisibility(aguardando ? View.VISIBLE : View.GONE);
        status.setText(aguardando ? "SportIA está pensando..." : "Assistente de dúvidas do Sportfy");
    }

    @Override public void onDestroyView() {
        if (chamada != null) chamada.cancel();
        chamada = null;
        aguardando = false;
        lista = null;
        rolagem = null;
        entrada = null;
        enviar = null;
        carregando = null;
        status = null;
        super.onDestroyView();
    }
}

