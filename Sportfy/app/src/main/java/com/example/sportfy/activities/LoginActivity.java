package com.example.sportfy.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.sportfy.MainActivity;
import com.example.sportfy.R;
import com.example.sportfy.api.ApiClient;
import com.example.sportfy.api.ApiErrors;
import com.example.sportfy.api.dto.LoginRequest;
import com.example.sportfy.api.dto.TokenResponse;
import com.example.sportfy.data.SessaoApiRepository;
import com.example.sportfy.data.MigracaoV12;
import com.example.sportfy.notificacoes.LembreteScheduler;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/** V12: login exclusivo na API real com JWT. */
public class LoginActivity extends AppCompatActivity {
    private TextInputEditText campoEmail, campoSenha;
    private MaterialButton btnEntrar;
    private SessaoApiRepository sessao;
    private Call<TokenResponse> chamadaLogin;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MigracaoV12.executar(getApplicationContext());
        ApiClient.iniciar(getApplicationContext());
        sessao = new SessaoApiRepository(this);
        if (sessao.estaAutenticado()) { abrirApp(); return; }
        setContentView(R.layout.activity_login);
        View conteudo = findViewById(R.id.conteudoLogin);
        int topo = conteudo.getPaddingTop();
        int fundo = conteudo.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(conteudo, (v, insets) -> {
            int status = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
            int nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
            v.setPadding(v.getPaddingLeft(), topo + status, v.getPaddingRight(), fundo + nav);
            return insets;
        });
        ViewCompat.requestApplyInsets(conteudo);

        campoEmail = findViewById(R.id.edtEmailLogin);
        campoSenha = findViewById(R.id.edtSenhaLogin);
        btnEntrar = findViewById(R.id.btnEntrarLogin);
        btnEntrar.setOnClickListener(v -> entrarNaApi());
        findViewById(R.id.btnIrCadastro).setOnClickListener(v ->
                startActivity(new Intent(this, CadastroActivity.class)));
        ((TextView) findViewById(R.id.txtAvisoSemConta)).setText(
                "Seus eventos e dados de perfil são sincronizados com sua conta Sportfy.");
    }

    private void entrarNaApi() {
        String email = texto(campoEmail).trim();
        String senha = texto(campoSenha);
        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches() || senha.isEmpty()) {
            Toast.makeText(this, "Informe e-mail válido e senha.", Toast.LENGTH_SHORT).show();
            return;
        }
        campoSenha.setText("");
        bloquear(true);
        chamadaLogin = ApiClient.get().entrar(new LoginRequest(email, senha));
        chamadaLogin.enqueue(new Callback<TokenResponse>() {
            @Override public void onResponse(@NonNull Call<TokenResponse> call,
                    @NonNull Response<TokenResponse> response) {
                if (isFinishing() || isDestroyed()) return;
                bloquear(false);
                if (!response.isSuccessful()) {
                    Toast.makeText(LoginActivity.this, ApiErrors.mensagem(response), Toast.LENGTH_LONG).show();
                    return;
                }
                TokenResponse dados = response.body();
                if (dados == null || dados.token == null || dados.expiraEmSegundos == null) {
                    Toast.makeText(LoginActivity.this, "Resposta de login incompleta.", Toast.LENGTH_LONG).show();
                    return;
                }
                try {
                    LembreteScheduler.cancelarTodos(LoginActivity.this);
                    sessao.salvar(dados.token, dados.expiraEmSegundos);
                    abrirApp();
                } catch (Exception ex) {
                    Toast.makeText(LoginActivity.this, "Não foi possível guardar a sessão segura.", Toast.LENGTH_LONG).show();
                }
            }
            @Override public void onFailure(@NonNull Call<TokenResponse> call, @NonNull Throwable t) {
                if (isFinishing() || isDestroyed() || call.isCanceled()) return;
                bloquear(false);
                Toast.makeText(LoginActivity.this,
                        "Sem conexão com a API. Confira Tailscale e tente novamente.", Toast.LENGTH_LONG).show();
            }
        });
    }



    private String texto(TextInputEditText campo) {
        return campo.getText() == null ? "" : campo.getText().toString();
    }
    private void bloquear(boolean bloqueado) {
        btnEntrar.setEnabled(!bloqueado);
    }
    private void abrirApp() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
    @Override protected void onDestroy() {
        if (chamadaLogin != null) chamadaLogin.cancel();
        super.onDestroy();
    }
}
