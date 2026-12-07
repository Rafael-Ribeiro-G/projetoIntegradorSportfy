package com.example.sportfy.fragments;

import android.Manifest;
import android.app.DatePickerDialog;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.location.LocationManager;
import android.os.Build;
import android.os.SystemClock;
import android.util.Log;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.CheckBox;
import android.widget.ProgressBar;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.example.sportfy.R;
import com.example.sportfy.adapter.EventoAdapter;
import com.example.sportfy.api.ApiClient;
import com.example.sportfy.api.PartidaMapper;
import com.example.sportfy.api.dto.EsporteResponse;
import com.example.sportfy.api.dto.PaginaResponse;
import com.example.sportfy.api.dto.PartidaResponse;
import com.example.sportfy.models.Evento;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * V10.8: filtros consultam o PostgreSQL pelo backend; nao filtram somente os
 * primeiros 50 registros baixados. V12 utiliza apenas dados da API.
 */
public class ExplorarFragment extends Fragment {
    private static final int TAMANHO_PAGINA = 20;
    private static final String ESTADO_BUSCA = "explorar_busca";
    private static final String ESTADO_DIA = "explorar_dia";
    private static final String ESTADO_ESPORTE = "explorar_esporte";
    private static final long ATRASO_BUSCA_MS = 450L;
    private static final TimeZone ZONA_BRASILIA = TimeZone.getTimeZone("America/Sao_Paulo");

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final List<Evento> eventosApi = new ArrayList<>();
    private final List<EsporteResponse> esportes = new ArrayList<>();

    private final Runnable buscarComAtraso = () -> consultarPrimeiraPagina();
    private final Runnable atualizarTempo = new Runnable() {
        @Override public void run() {
            if (!isAdded() || adapter == null) return;
            // Remove eventos encerrados mesmo se a pessoa ficar nesta tela.
            adapter.filtrar("", "Todos");
            if (txtSemEventos != null) {
                txtSemEventos.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
            }
            handler.postDelayed(this, 30_000L);
        }
    };

    private RecyclerView recycler;
    private SwipeRefreshLayout swipeRefreshEventos;
    private EventoAdapter adapter;
    private EditText edtBusca;
    private TextView txtSemEventos, btnMaisEventos, btnEscolherData, btnAbrirFiltros;
    private TextView btnLimparBusca, btnTentarNovamente;
    private ProgressBar progressoApi;
    private boolean falhaBusca;
    private String filtroConfirmado;
    private Spinner spinnerEsportes;
    private CheckBox checkPertoMim;
    private View painelFiltros;
    private Call<PaginaResponse<PartidaResponse>> chamadaEventos;
    private Call<List<EsporteResponse>> chamadaEsportes;
    private boolean carregando;
    private boolean ultimaPagina = true;
    private boolean inicializandoFiltros = true;
    private boolean atualizandoCheckLocalizacao;
    private int paginaAtual = -1;
    private Integer esporteId;
    private String esporteNome = "Todos";
    private String diaSelecionado; // yyyy-MM-dd, data local de Brasilia
    private Double latitude, longitude;

    private final ActivityResultLauncher<String[]> permissaoLocalizacao =
            registerForActivityResult(new ActivityResultContracts.RequestMultiplePermissions(), resultado -> {
                if (!isAdded() || checkPertoMim == null || !checkPertoMim.isChecked()) return;
                boolean permitido = Boolean.TRUE.equals(resultado.get(Manifest.permission.ACCESS_COARSE_LOCATION))
                        || Boolean.TRUE.equals(resultado.get(Manifest.permission.ACCESS_FINE_LOCATION));
                if (!permitido) {
                    falhaLocalizacao("Autorize a localizacao no Android para buscar por proximidade.");
                    return;
                }
                tentarObterPosicao();
            });
    private final Handler localizacaoHandler = new Handler(Looper.getMainLooper());
    private Runnable timeoutLocalizacao;
    private int numeroBuscaLocalizacao;


    @Nullable @Override
    public View onCreateView(@NonNull LayoutInflater inflater,
                             @Nullable ViewGroup container, @Nullable Bundle state) {
        View view = inflater.inflate(R.layout.fragment_explorar, container, false);
        recycler = view.findViewById(R.id.recyclerEventos);
        swipeRefreshEventos = view.findViewById(R.id.swipeRefreshEventos);
        swipeRefreshEventos.setColorSchemeResources(R.color.sportfy_verde);
        swipeRefreshEventos.setOnRefreshListener(this::consultarPrimeiraPagina);
        edtBusca = view.findViewById(R.id.edtBusca);
        txtSemEventos = view.findViewById(R.id.txtSemEventos);
        btnMaisEventos = view.findViewById(R.id.btnMaisEventos);
        btnEscolherData = view.findViewById(R.id.btnEscolherData);
        btnAbrirFiltros = view.findViewById(R.id.btnAbrirFiltros);
        spinnerEsportes = view.findViewById(R.id.spinnerEsportes);
        checkPertoMim = view.findViewById(R.id.checkPertoMim);
        painelFiltros = view.findViewById(R.id.painelFiltros);
        progressoApi = view.findViewById(R.id.progressoApi);
        btnLimparBusca = view.findViewById(R.id.btnLimparBusca);
        btnTentarNovamente = view.findViewById(R.id.btnTentarNovamente);
        btnTentarNovamente.setOnClickListener(v -> consultarPrimeiraPagina());
        btnLimparBusca.setOnClickListener(v -> edtBusca.setText(""));
        edtBusca.setOnEditorActionListener((campo, actionId, event) -> {
            InputMethodManager teclado = (InputMethodManager)
                    requireContext().getSystemService(Context.INPUT_METHOD_SERVICE);
            if (teclado != null) teclado.hideSoftInputFromWindow(campo.getWindowToken(), 0);
            edtBusca.clearFocus();
            consultarPrimeiraPagina();
            return true;
        });
        if (state != null) {
            diaSelecionado = state.getString(ESTADO_DIA);
            if (state.containsKey(ESTADO_ESPORTE)) {
                int guardado = state.getInt(ESTADO_ESPORTE, -1);
                esporteId = guardado < 0 ? null : guardado;
            }
            edtBusca.setText(state.getString(ESTADO_BUSCA, ""));
            if (diaSelecionado != null) btnEscolherData.setText(formatarDia(diaSelecionado) + "  ▾");
        }
        atualizarLimparBusca();

        adapter = new EventoAdapter(new ArrayList<>(), evento -> {
            Fragment detalhes = DetalhesEventoApiFragment.novaInstancia(evento.getApiId());
            getParentFragmentManager().beginTransaction()
                    .replace(R.id.fragment_container, detalhes)
                    .addToBackStack("detalhes_evento")
                    .commit();
        });
        recycler.setLayoutManager(new LinearLayoutManager(requireContext()));
        recycler.setAdapter(adapter);

        btnMaisEventos.setOnClickListener(v -> buscarPagina(paginaAtual + 1));
        btnAbrirFiltros.setOnClickListener(v -> {
            boolean abrir = painelFiltros.getVisibility() != View.VISIBLE;
            painelFiltros.setVisibility(abrir ? View.VISIBLE : View.GONE);
            btnAbrirFiltros.setText(abrir ? "☷  Ocultar filtros  ▴" : "☷  Filtros: esporte, data e localização  ▾");
        });

        configurarSpinners();
        btnEscolherData.setOnClickListener(v -> abrirCalendario());
        view.findViewById(R.id.btnLimparFiltros).setOnClickListener(v -> limparFiltros());
        checkPertoMim.setOnCheckedChangeListener((button, marcado) -> {
            if (atualizandoCheckLocalizacao) return;
            if (!marcado) {
                numeroBuscaLocalizacao++;
                cancelarTimeoutLocalizacao();
                latitude = null;
                longitude = null;
                mudouFiltro();
            } else if (!temPermissaoLocalizacao()) {
                permissaoLocalizacao.launch(new String[]{Manifest.permission.ACCESS_COARSE_LOCATION,
                        Manifest.permission.ACCESS_FINE_LOCATION});
            } else {
                tentarObterPosicao();
            }
        });
        edtBusca.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                atualizarLimparBusca();
                mudouFiltro();
            }
            @Override public void afterTextChanged(Editable s) { }
        });

        inicializandoFiltros = false;
        listarEsportes();
        consultarPrimeiraPagina();
        return view;
    }

    private void configurarSpinners() {
        esportes.clear();
        atualizarSpinnerEsportes();
    }

    private void atualizarSpinnerEsportes() {
        if (spinnerEsportes == null || !isAdded()) return;
        List<String> nomes = new ArrayList<>();
        nomes.add("Todos os esportes");
        int posicaoAnterior = 0;
        for (int i = 0; i < esportes.size(); i++) {
            EsporteResponse esporte = esportes.get(i);
            nomes.add(esporte.nome);
            if (esporteId != null && esporteId.equals(esporte.id)) {
                posicaoAnterior = i + 1;
                esporteNome = esporte.nome;
            }
        }
        // Sem modalidades recebidas, nao apagar selecao recuperada ao girar a tela.
        spinnerEsportes.setOnItemSelectedListener(null);
        ArrayAdapter<String> lista = new ArrayAdapter<>(requireContext(),
                R.layout.item_spinner_sportfy, nomes);
        lista.setDropDownViewResource(R.layout.item_spinner_sportfy);
        spinnerEsportes.setAdapter(lista);
        spinnerEsportes.setSelection(posicaoAnterior);
        spinnerEsportes.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View v, int pos, long id) {
                if (esportes.isEmpty() || inicializandoFiltros) return;
                Integer novoId = pos == 0 ? null : esportes.get(pos - 1).id;
                String novoNome = pos == 0 ? "Todos" : esportes.get(pos - 1).nome;
                if (igual(esporteId, novoId) && esporteNome.equals(novoNome)) return;
                esporteId = novoId;
                esporteNome = novoNome;
                mudouFiltro();
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
    }

    private void listarEsportes() {
        chamadaEsportes = ApiClient.get().listarEsportes();
        chamadaEsportes.enqueue(new Callback<List<EsporteResponse>>() {
            @Override public void onResponse(@NonNull Call<List<EsporteResponse>> call,
                                             @NonNull Response<List<EsporteResponse>> response) {
                if (!isAdded() || adapter == null || call.isCanceled() || !response.isSuccessful() || response.body() == null) return;
                esportes.clear();
                for (EsporteResponse esporte : response.body()) {
                    if (esporte != null && esporte.id != null && esporte.nome != null) esportes.add(esporte);
                }
                atualizarSpinnerEsportes();
            }
            @Override public void onFailure(@NonNull Call<List<EsporteResponse>> call, @NonNull Throwable erro) {
                if (isAdded()) definirEstado("Sem lista de esportes; busca por texto continua disponivel.");
            }
        });
    }

    private void atualizarLimparBusca() {
        if (edtBusca != null && btnLimparBusca != null) {
            btnLimparBusca.setVisibility(edtBusca.length() == 0 ? View.GONE : View.VISIBLE);
        }
    }

    private void estadoCarregamento(boolean ativo, boolean primeiraPagina) {
        if (progressoApi != null) progressoApi.setVisibility(ativo && primeiraPagina
                && (swipeRefreshEventos == null || !swipeRefreshEventos.isRefreshing())
                ? View.VISIBLE : View.GONE);
        if (!ativo && swipeRefreshEventos != null) swipeRefreshEventos.setRefreshing(false);
        if (btnTentarNovamente != null && ativo) btnTentarNovamente.setVisibility(View.GONE);
        if (btnMaisEventos != null) btnMaisEventos.setEnabled(!ativo);
    }

    private void mostrarFalhaConsulta(String mensagem, int pagina) {
        falhaBusca = true;
        estadoCarregamento(false, pagina == 0);
        definirEstado(mensagem);
        if (pagina == 0 && eventosApi.isEmpty()) {
            txtSemEventos.setText("Nao foi possivel carregar os eventos. Confira sua conexao com a API.");
            txtSemEventos.setVisibility(View.VISIBLE);
            btnTentarNovamente.setVisibility(View.VISIBLE);
        } else if (pagina > 0) {
            btnMaisEventos.setVisibility(View.VISIBLE);
        }
    }

    private static boolean igual(Object a, Object b) { return a == b || (a != null && a.equals(b)); }

    private void mudouFiltro() {
        if (inicializandoFiltros || adapter == null) return;
        handler.removeCallbacks(buscarComAtraso);
        // Nao oferecer paginacao com parametros de uma consulta anterior.
        if (btnMaisEventos != null) btnMaisEventos.setVisibility(View.GONE);
        handler.postDelayed(buscarComAtraso, ATRASO_BUSCA_MS);
    }



    private String identificarFiltros() {
        return edtBusca.getText().toString().trim() + "|" + esporteId + "|"
                + diaSelecionado + "|" + latitude + "|" + longitude;
    }

    private void consultarPrimeiraPagina() {
        handler.removeCallbacks(buscarComAtraso);
        if (!isAdded() || adapter == null) return;
        if (chamadaEventos != null) chamadaEventos.cancel();
        carregando = false;
        paginaAtual = -1;
        ultimaPagina = true;
        // Se os filtros mudaram, zerar resultados para nao mostrar eventos incorretos.
        // Se e um refresh do MESMO filtro, preservar ate a resposta ou erro de rede.
        if (filtroConfirmado == null || !filtroConfirmado.equals(identificarFiltros())) {
            eventosApi.clear();
            adapter.atualizarEventos(new ArrayList<>());
            adapter.filtrar("", "Todos");
        }
        btnMaisEventos.setVisibility(View.GONE);
        btnTentarNovamente.setVisibility(View.GONE);
        txtSemEventos.setVisibility(View.GONE);
        falhaBusca = false;
        buscarPagina(0);
    }

    private void buscarPagina(int pagina) {
        if (!isAdded() || adapter == null || carregando || (!ultimaPagina && pagina != paginaAtual + 1) ||
                (ultimaPagina && pagina > 0)) return;
        carregando = true;
        estadoCarregamento(true, pagina == 0);
        btnMaisEventos.setVisibility(View.GONE);
        txtSemEventos.setVisibility(View.GONE);
        definirEstado("Buscando eventos no servidor...");
        String texto = edtBusca.getText().toString().trim();
        if (texto.isEmpty()) texto = null;
        String inicio = diaSelecionado == null ? null : diaSelecionado + "T00:00:00";
        String fim = diaSelecionado == null ? null : diaSelecionado + "T23:59:59";
        chamadaEventos = ApiClient.get().buscarEventosFiltrados(texto, esporteId, null,
                inicio, fim, latitude, longitude, latitude == null ? null : 10.0,
                pagina, TAMANHO_PAGINA);
        chamadaEventos.enqueue(new Callback<PaginaResponse<PartidaResponse>>() {
            @Override public void onResponse(@NonNull Call<PaginaResponse<PartidaResponse>> call,
                                             @NonNull Response<PaginaResponse<PartidaResponse>> response) {
                if (!isAdded() || adapter == null || call.isCanceled() || call != chamadaEventos) return;
                carregando = false;
                estadoCarregamento(false, pagina == 0);
                if (!response.isSuccessful() || response.body() == null || response.body().conteudo == null) {
                    mostrarFalhaConsulta("Falha ao buscar eventos (HTTP " + response.code() + "). Tente novamente.", pagina);
                    return;
                }
                if (pagina == 0) eventosApi.clear();
                paginaAtual = pagina;
                if (pagina == 0) filtroConfirmado = identificarFiltros();
                falhaBusca = false;
                btnTentarNovamente.setVisibility(View.GONE);
                for (PartidaResponse e : response.body().conteudo) {
                    if (e != null && e.id != null) eventosApi.add(PartidaMapper.converter(e));
                }
                ultimaPagina = !Boolean.FALSE.equals(response.body().ultima);
                adapter.atualizarEventos(eventosApi);
                // Os filtros da API ja foram aplicados pelo PostgreSQL, nao filtrar novamente apenas a pagina.
                adapter.filtrar("", "Todos");
                txtSemEventos.setVisibility(adapter.getItemCount() == 0 ? View.VISIBLE : View.GONE);
                if (adapter.getItemCount() == 0 && checkPertoMim != null && checkPertoMim.isChecked()) {
                    txtSemEventos.setText("Nenhum evento encontrado neste raio. Eventos sem coordenadas no cadastro tambem nao aparecem aqui.");
                } else if (adapter.getItemCount() == 0) {
                    txtSemEventos.setText("Nenhum evento encontrado com esses filtros.");
                }
                btnMaisEventos.setVisibility(ultimaPagina ? View.GONE : View.VISIBLE);
                // Busca concluida: sem mensagens tecnicas na interface.
            }
            @Override public void onFailure(@NonNull Call<PaginaResponse<PartidaResponse>> call,
                                            @NonNull Throwable erro) {
                if (!isAdded() || adapter == null || call.isCanceled() || call != chamadaEventos) return;
                carregando = false;
                mostrarFalhaConsulta("Falha de conexao. Verifique o Tailscale e tente novamente.", pagina);
            }
        });
    }

    private void abrirCalendario() {
        Calendar agora = Calendar.getInstance(ZONA_BRASILIA);
        if (diaSelecionado != null) {
            String[] data = diaSelecionado.split("-");
            agora.set(Integer.parseInt(data[0]), Integer.parseInt(data[1]) - 1, Integer.parseInt(data[2]));
        }
        new DatePickerDialog(requireContext(), (date, ano, mes, dia) -> {
            diaSelecionado = String.format(Locale.ROOT, "%04d-%02d-%02d", ano, mes + 1, dia);
            btnEscolherData.setText(formatarDia(diaSelecionado) + "  ▾");
            mudouFiltro();
        }, agora.get(Calendar.YEAR), agora.get(Calendar.MONTH), agora.get(Calendar.DAY_OF_MONTH)).show();
    }

    private String formatarDia(String iso) {
        String[] d = iso.split("-");
        return d[2] + "/" + d[1] + "/" + d[0];
    }

    private void limparFiltros() {
        handler.removeCallbacks(buscarComAtraso);
        edtBusca.setText("");
        spinnerEsportes.setSelection(0);
        diaSelecionado = null;
        btnEscolherData.setText("Qualquer dia  ▾");
        numeroBuscaLocalizacao++;
        cancelarTimeoutLocalizacao();
        atualizandoCheckLocalizacao = true;
        checkPertoMim.setChecked(false);
        atualizandoCheckLocalizacao = false;
        latitude = null;
        longitude = null;
        esporteId = null;
        esporteNome = "Todos";
        consultarPrimeiraPagina();
    }

    /** Permissao aproximada e suficiente para o filtro de 10 km. */
    private boolean temPermissaoLocalizacao() {
        if (!isAdded()) return false;
        return ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION)
                == PackageManager.PERMISSION_GRANTED
                || ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
                == PackageManager.PERMISSION_GRANTED;
    }

    private boolean temPermissaoPrecisa() {
        return isAdded() && ContextCompat.checkSelfPermission(requireContext(),
                Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    private void cancelarTimeoutLocalizacao() {
        if (timeoutLocalizacao != null) {
            localizacaoHandler.removeCallbacks(timeoutLocalizacao);
            timeoutLocalizacao = null;
        }
    }

    /** Primeiro tenta uma posicao recente; depois pede uma nova ao Android. */
    private void tentarObterPosicao() {
        if (!isAdded() || !temPermissaoLocalizacao()) return;
        LocationManager lm = (LocationManager) requireContext().getSystemService(Context.LOCATION_SERVICE);
        if (lm == null) { falhaLocalizacao("O dispositivo nao oferece servico de localizacao."); return; }
        final int tentativa = ++numeroBuscaLocalizacao;
        cancelarTimeoutLocalizacao();
        Location melhor = null;
        try {
            String[] provedores = {LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER,
                    LocationManager.PASSIVE_PROVIDER};
            for (String provedor : provedores) {
                if (LocationManager.GPS_PROVIDER.equals(provedor) && !temPermissaoPrecisa()) continue;
                if (!lm.isProviderEnabled(provedor)) continue;
                Location candidata = lm.getLastKnownLocation(provedor);
                if (candidata != null && (melhor == null || candidata.getElapsedRealtimeNanos() > melhor.getElapsedRealtimeNanos())) {
                    melhor = candidata;
                }
            }
        } catch (SecurityException | IllegalArgumentException e) {
            Log.w("SportfyGeo", "Erro ao ler a posicao armazenada", e);
        }
        if (melhor != null && SystemClock.elapsedRealtimeNanos() - melhor.getElapsedRealtimeNanos()
                < 15L * 60 * 1_000_000_000L) {
            usarPosicao(melhor, tentativa);
            return;
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            falhaLocalizacao("Posicao nao disponivel. Ative o GPS e reabra o aplicativo.");
            return;
        }
        final int[] pendentes = {0};
        try {
            if (lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)) {
                pendentes[0]++;
                lm.getCurrentLocation(LocationManager.NETWORK_PROVIDER, null,
                        requireContext().getMainExecutor(), atual -> receberPosicao(atual, tentativa));
            }
            if (temPermissaoPrecisa() && lm.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
                pendentes[0]++;
                lm.getCurrentLocation(LocationManager.GPS_PROVIDER, null,
                        requireContext().getMainExecutor(), atual -> receberPosicao(atual, tentativa));
            }
        } catch (SecurityException | IllegalArgumentException e) {
            Log.w("SportfyGeo", "Erro ao solicitar a posicao atual", e);
        }
        if (pendentes[0] == 0) {
            falhaLocalizacao("Ative a localizacao no Android/emulador e tente novamente.");
            return;
        }
        definirEstado("Localizando seu dispositivo. Aguarde alguns segundos...");
        timeoutLocalizacao = () -> {
            if (tentativa == numeroBuscaLocalizacao && latitude == null && isAdded()) {
                falhaLocalizacao("Nao foi possivel obter sua posicao. Confira a localizacao do emulador/celular.");
            }
        };
        localizacaoHandler.postDelayed(timeoutLocalizacao, 12_000L);
    }

    private void receberPosicao(Location loc, int tentativa) {
        if (!isAdded() || checkPertoMim == null || !checkPertoMim.isChecked()
                || tentativa != numeroBuscaLocalizacao || latitude != null) return;
        if (loc != null) usarPosicao(loc, tentativa);
    }

    private void usarPosicao(Location loc, int tentativa) {
        if (!isAdded() || checkPertoMim == null || !checkPertoMim.isChecked()
                || tentativa != numeroBuscaLocalizacao) return;
        cancelarTimeoutLocalizacao();
        latitude = loc.getLatitude();
        longitude = loc.getLongitude();
        Log.i("SportfyGeo", "Posicao do dispositivo adquirida; iniciando filtro de 10 km");
        mudouFiltro();
    }

    private void falhaLocalizacao(String mensagem) {
        if (!isAdded()) return;
        numeroBuscaLocalizacao++;
        cancelarTimeoutLocalizacao();
        atualizandoCheckLocalizacao = true;
        if (checkPertoMim != null) checkPertoMim.setChecked(false);
        atualizandoCheckLocalizacao = false;
        latitude = null;
        longitude = null;
        Toast.makeText(requireContext(), mensagem, Toast.LENGTH_LONG).show();
    }



    private void definirEstado(String s) {
        // Diagnostico apenas no Logcat: sem status de API na tela final.
        Log.d("SportfyExplorar", s);
    }



    @Override
    public void onSaveInstanceState(@NonNull Bundle outState) {
        if (edtBusca != null) outState.putString(ESTADO_BUSCA, edtBusca.getText().toString());
        outState.putString(ESTADO_DIA, diaSelecionado);
        outState.putInt(ESTADO_ESPORTE, esporteId == null ? -1 : esporteId);
        super.onSaveInstanceState(outState);
    }

    @Override public void onResume() {
        super.onResume();
        if (adapter != null) {
            if (!carregando) consultarPrimeiraPagina();
            handler.removeCallbacks(atualizarTempo);
            handler.postDelayed(atualizarTempo, 30_000L);
        }
    }

    @Override public void onPause() {
        handler.removeCallbacks(atualizarTempo);
        super.onPause();
    }

    @Override public void onDestroyView() {
        handler.removeCallbacks(atualizarTempo);
        handler.removeCallbacks(buscarComAtraso);
        numeroBuscaLocalizacao++;
        cancelarTimeoutLocalizacao();
        if (chamadaEventos != null) chamadaEventos.cancel();
        if (chamadaEsportes != null) chamadaEsportes.cancel();
        chamadaEventos = null;
        chamadaEsportes = null;
        adapter = null;
        recycler = null;
        if (swipeRefreshEventos != null) swipeRefreshEventos.setOnRefreshListener(null);
        swipeRefreshEventos = null;
        edtBusca = null;
        txtSemEventos = null;
        btnMaisEventos = null;
        btnLimparBusca = null;
        btnTentarNovamente = null;
        progressoApi = null;
        btnEscolherData = null;
        btnAbrirFiltros = null;
        spinnerEsportes = null;
        painelFiltros = null;
        checkPertoMim = null;
        super.onDestroyView();
    }
}
