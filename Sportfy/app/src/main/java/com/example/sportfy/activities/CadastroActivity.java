package com.example.sportfy.activities;

import android.content.Intent;
import android.os.Bundle;
import android.util.Patterns;
import android.view.View;
import android.widget.Toast;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import com.example.sportfy.MainActivity;
import com.example.sportfy.R;
import com.example.sportfy.api.ApiClient;
import com.example.sportfy.api.ApiErrors;
import com.example.sportfy.api.dto.RegistroRequest;
import com.example.sportfy.api.dto.TokenResponse;
import com.example.sportfy.data.SessaoApiRepository;
import com.example.sportfy.notificacoes.LembreteScheduler;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class CadastroActivity extends AppCompatActivity {
    private TextInputEditText nome, email, senha, confirmacao;
    private MaterialButton btnCriar;
    private Call<TokenResponse> chamada;
    private SessaoApiRepository sessao;

    @Override protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        ApiClient.iniciar(getApplicationContext());
        sessao = new SessaoApiRepository(this);
        setContentView(R.layout.activity_cadastro);
        View conteudo = findViewById(R.id.conteudoCadastro);
        int topo = conteudo.getPaddingTop();
        int fundo = conteudo.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(conteudo, (v, insets) -> {
            int status = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
            int nav = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
            v.setPadding(v.getPaddingLeft(), topo + status, v.getPaddingRight(), fundo + nav);
            return insets;
        });
        ViewCompat.requestApplyInsets(conteudo);
        nome = findViewById(R.id.edtNomeCadastro);
        email = findViewById(R.id.edtEmailCadastro);
        senha = findViewById(R.id.edtSenhaCadastro);
        confirmacao = findViewById(R.id.edtConfirmarSenhaCadastro);
        btnCriar = findViewById(R.id.btnCriarConta);
        btnCriar.setOnClickListener(v -> cadastrarReal());
        findViewById(R.id.btnVoltarLogin).setOnClickListener(v -> finish());
    }

    private String texto(TextInputEditText campo) {
        return campo.getText() == null ? "" : campo.getText().toString();
    }
    private boolean validar() {
        String n = texto(nome).trim(), e = texto(email).trim();
        String s = texto(senha), c = texto(confirmacao);
        if (n.length() < 2 || !Patterns.EMAIL_ADDRESS.matcher(e).matches()) {
            Toast.makeText(this, "Informe nome (2+ caracteres) e e-mail válido.", Toast.LENGTH_LONG).show();
            return false;
        }
        if (s.length() < 8 || s.length() > 72 || !s.matches("(?s)(?=.*[A-Za-z])(?=.*[0-9]).*")) {
            senha.setError("8 a 72 caracteres, com letras e números.");
            return false;
        }
        if (!s.equals(c)) {
            confirmacao.setError("As senhas precisam ser iguais.");
            return false;
        }
        return true;
    }

    private void cadastrarReal() {
        if (!validar()) return;
        String nomeValor = texto(nome).trim();
        String emailValor = texto(email).trim();
        String senhaValor = texto(senha);
        senha.setText(""); confirmacao.setText("");
        bloquear(true);
        chamada = ApiClient.get().registrar(new RegistroRequest(nomeValor, emailValor, senhaValor));
        chamada.enqueue(new Callback<TokenResponse>() {
            @Override public void onResponse(@NonNull Call<TokenResponse> call,
                    @NonNull Response<TokenResponse> response) {
                if (isFinishing() || isDestroyed()) return;
                bloquear(false);
                if (!response.isSuccessful()) {
                    Toast.makeText(CadastroActivity.this, ApiErrors.mensagem(response), Toast.LENGTH_LONG).show();
                    return;
                }
                TokenResponse dados = response.body();
                if (dados == null || dados.token == null || dados.expiraEmSegundos == null) {
                    Toast.makeText(CadastroActivity.this, "Cadastro criado, mas não recebemos a sessão. Entre pelo login.", Toast.LENGTH_LONG).show();
                    return;
                }
                try {
                    LembreteScheduler.cancelarTodos(CadastroActivity.this);
                    sessao.salvar(dados.token, dados.expiraEmSegundos);
                    abrirApp();
                } catch (Exception e) {
                    Toast.makeText(CadastroActivity.this, "Conta criada! Entre novamente pelo login.", Toast.LENGTH_LONG).show();
                }
            }
            @Override public void onFailure(@NonNull Call<TokenResponse> call, @NonNull Throwable t) {
                if (isFinishing() || isDestroyed() || call.isCanceled()) return;
                bloquear(false);
                Toast.makeText(CadastroActivity.this,
                        "Não foi possível conectar. Confira a conexão e tente login antes de cadastrar novamente.", Toast.LENGTH_LONG).show();
            }
        });
    }



    private void bloquear(boolean valor) {
        btnCriar.setEnabled(!valor);
    }
    private void abrirApp() {
        Intent intent = new Intent(this, MainActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
        finish();
    }
    @Override protected void onDestroy() {
        if (chamada != null) chamada.cancel();
        super.onDestroy();
    }
}
