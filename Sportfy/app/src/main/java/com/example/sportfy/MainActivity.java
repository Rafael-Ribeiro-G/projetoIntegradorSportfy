package com.example.sportfy;

import android.os.Bundle;
import android.util.Log;
import androidx.annotation.NonNull;
import com.example.sportfy.api.PartidaMapper;
import com.example.sportfy.api.dto.MinhasPartidasResponse;
import com.example.sportfy.api.dto.PartidaResponse;
import com.example.sportfy.models.Evento;
import com.example.sportfy.notificacoes.LembreteScheduler;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;
import java.util.List;
import android.content.Intent;
import com.example.sportfy.activities.LoginActivity;
import com.example.sportfy.data.SessaoApiRepository;
import com.example.sportfy.data.MigracaoV12;
import com.example.sportfy.api.ApiClient;
import android.view.View;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.example.sportfy.fragments.ExplorarFragment;
import com.example.sportfy.fragments.EventosFragment;
import com.example.sportfy.fragments.CriarEventoApiFragment;
import com.example.sportfy.fragments.PerfilFragment;

public class MainActivity extends AppCompatActivity {
    private static final String CHAVE_ABA = "aba_atual";
    private BottomNavigationView bottomNavigation;
    private long ultimoSync;


    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        MigracaoV12.executar(getApplicationContext());

        // V12: apenas sessao real com JWT. Login e cadastro usam exclusivamente a API.
        ApiClient.iniciar(getApplicationContext());
        if (!new SessaoApiRepository(this).estaAutenticado()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        setContentView(R.layout.activity_main);

        bottomNavigation = findViewById(R.id.bottom_navigation);

        // Ao abrir Detalhes, ocultamos a barra. Ao voltar, ela reaparece.
        getSupportFragmentManager().addOnBackStackChangedListener(this::atualizarBarra);

        bottomNavigation.setOnItemSelectedListener(item -> {
            Fragment fragment;
            int id = item.getItemId();
            if (id == R.id.nav_explorar) {
                fragment = new ExplorarFragment();
            } else if (id == R.id.nav_eventos) {
                fragment = new EventosFragment();
            } else if (id == R.id.nav_criar) {
                fragment = new CriarEventoApiFragment();
            } else if (id == R.id.nav_perfil) {
                fragment = new PerfilFragment();
            } else {
                return false;
            }

            getSupportFragmentManager().popBackStackImmediate(
                    null, FragmentManager.POP_BACK_STACK_INCLUSIVE);
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, fragment)
                    .commit();
            atualizarBarra();
            return true;
        });

        if (savedInstanceState == null) {
            getSupportFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, new ExplorarFragment())
                    .commit();
        } else {
            int aba = savedInstanceState.getInt(CHAVE_ABA, R.id.nav_explorar);
            if (bottomNavigation.getMenu().findItem(aba) != null) {
                bottomNavigation.getMenu().findItem(aba).setChecked(true);
            }
        }
        atualizarBarra();
        LembreteScheduler.iniciarSincronizacao(getApplicationContext());
        recuperarLembretesDaApi();
        ultimoSync = System.currentTimeMillis();
    }

    /** Recupera avisos apos novo login/reinstalacao de agendamentos, sem bloquear a Home. */
    private void recuperarLembretesDaApi() {
        ApiClient.get().minhasPartidas().enqueue(new Callback<MinhasPartidasResponse>() {
            @Override public void onResponse(@NonNull Call<MinhasPartidasResponse> call,
                    @NonNull Response<MinhasPartidasResponse> resposta) {
                if (!resposta.isSuccessful() || resposta.body() == null
                        || !new SessaoApiRepository(MainActivity.this).estaAutenticado()) return;
                LembreteScheduler.sincronizarMinhasPartidas(
                        getApplicationContext(), resposta.body());
            }
            @Override public void onFailure(@NonNull Call<MinhasPartidasResponse> call,
                    @NonNull Throwable erro) {
                Log.w("SportfyLembrete", "Sem conexao para sincronizar os lembretes", erro);
            }
        });
    }

    @Override protected void onResume() {
        super.onResume();
        if (bottomNavigation != null
                && new SessaoApiRepository(this).estaAutenticado()
                && System.currentTimeMillis() - ultimoSync >= 5 * 60_000L) {
            ultimoSync = System.currentTimeMillis();
            recuperarLembretesDaApi();
        }
    }

    private void atualizarBarra() {
        boolean estaEmDetalhes = getSupportFragmentManager().getBackStackEntryCount() > 0;
        bottomNavigation.setVisibility(estaEmDetalhes ? View.GONE : View.VISIBLE);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putInt(CHAVE_ABA, bottomNavigation.getSelectedItemId());
        super.onSaveInstanceState(outState);
    }
}
