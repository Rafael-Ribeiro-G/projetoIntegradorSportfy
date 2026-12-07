package com.example.sportfy.fragments;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ArrayAdapter;
import android.widget.AutoCompleteTextView;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.fragment.app.Fragment;

import com.example.sportfy.R;
import com.example.sportfy.api.ApiClient;
import com.example.sportfy.api.ApiErrors;
import com.example.sportfy.api.LocalizacaoEnderecoService;
import com.example.sportfy.api.PartidaMapper;
import com.example.sportfy.notificacoes.LembreteScheduler;
import com.example.sportfy.api.UriImagemRequestBody;
import com.example.sportfy.api.ViaCepService;
import com.example.sportfy.api.dto.EsporteResponse;
import com.example.sportfy.api.dto.EventoCriarRequest;
import com.example.sportfy.api.dto.ImagemUploadResponse;
import com.example.sportfy.api.dto.LocalCriarRequest;
import com.example.sportfy.api.dto.LocalResponse;
import com.example.sportfy.api.dto.PartidaResponse;
import com.bumptech.glide.Glide;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

import okhttp3.MultipartBody;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

/**
 * Formulario real de criacao e edicao de eventos.
 * Sem seleção de locais nem quadras: sempre cadastra um local para o endereço
 * informado e depois publica um evento SEM quadra.
 */
public class CriarEventoApiFragment extends Fragment {
    private static final String ARG_EDITAR_UUID = "editar_uuid";
    private static final String K_CEP = "cep_validado";

    /** Mesmo formulario da demonstracao: usa PUT apenas se aberto pelo criador. */
    public static CriarEventoApiFragment novaEdicao(String uuid) {
        CriarEventoApiFragment tela = new CriarEventoApiFragment();
        Bundle args = new Bundle();
        args.putString(ARG_EDITAR_UUID, uuid);
        tela.setArguments(args);
        return tela;
    }

    private static final String K_FOTO = "foto_uri";
    private static final String K_FOTO_REMOVIDA = "foto_removida";
    private static final String K_PONTO_CHAVE = "local_mapa_chave";
    private static final String K_PONTO_LAT = "local_mapa_lat";
    private static final String K_PONTO_LON = "local_mapa_lon";
    private static final String K_ANO = "ano";
    private static final String K_MES = "mes";
    private static final String K_DIA = "dia";
    private static final String K_HI = "hi";
    private static final String K_MI = "mi";
    private static final String K_HF = "hf";
    private static final String K_MF = "mf";

    private View raiz;
    private EditText edtTitulo, edtDescricao, edtNomeLocal, edtCep, edtLogradouro,
            edtNumero, edtComplemento, edtBairro, edtCidade, edtUf, edtCapacidade;
    private AutoCompleteTextView autoEsporte;
    private TextView txtStatusCep, txtData, txtHoraInicio, txtHoraFim, txtStatusPublicacao, btnRemoverFoto;
    private MaterialButton btnBuscarCep, btnPublicar;
    private ImageView imgFotoPreview;
    private final List<EsporteResponse> esportes = new ArrayList<>();
    private EsporteResponse esporteSelecionado;
    private String cepValidado = "";
    private String fotoUri;
    private int ano=-1, mes=-1, dia=-1, inicioHora=-1, inicioMin=-1, fimHora=-1, fimMin=-1;
    private boolean enviando;
    private boolean restaurandoEdicao;
    private boolean fotoRemovida;
    private String editarUuid;
    private PartidaResponse original;
    private String[] snapshotEndereco;
    private Call<PartidaResponse> chamadaCarregarEdicao;
    private Call<List<EsporteResponse>> chamadaEsportes;
    private Call<ImagemUploadResponse> chamadaFoto;
    private Call<LocalResponse> chamadaLocal;
    private Call<PartidaResponse> chamadaEvento;

    // Se uma etapa concluiu e outra falhou, reutilizamos os resultados ao tentar novamente.
    private String fotoJaEnviadaUri, fotoJaEnviadaUrl;
    private String localJaCriadoChave, localJaCriadoId;
    private String enderecoGeocodificado;
    private LocalizacaoEnderecoService.Coordenadas coordenadasEndereco;
    // Posicao escolhida expressamente pelo organizador, sempre associada ao endereco atual.
    private LocalizacaoEnderecoService.Coordenadas posicaoConfirmada;
    private String chavePosicaoConfirmada;
    private TextView txtPosicaoEvento;
    private MaterialButton btnMarcarNoMapa;
    private final Handler geoHandler = new Handler(Looper.getMainLooper());
    private Runnable geoTimeout;
    private int geoSequencia;


    // A pesquisa de CEP é opcional. Mesmo se o ViaCEP falhar, o endereço pode
    // ser preenchido manualmente para não bloquear a publicação de eventos.
    private static final long TEMPO_MAXIMO_CEP_MS = 12_000L;
    private final Handler cepHandler = new Handler(Looper.getMainLooper());
    private Runnable cepTimeout;
    private int cepSequencia = 0;
    private String cepEmConsulta;


    private final ActivityResultLauncher<String[]> fotoPicker = registerForActivityResult(
            new ActivityResultContracts.OpenDocument(), uri -> {
                if (uri == null || !telaAtiva()) return;
                try {
                    requireContext().getContentResolver().takePersistableUriPermission(
                            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION);
                } catch (SecurityException ignored) {
                    // Alguns provedores mantêm permissão temporária válida para esta tela.
                }
                fotoUri = uri.toString();
                fotoRemovida = false;
                fotoJaEnviadaUri = null;
                fotoJaEnviadaUrl = null;
                imgFotoPreview.setImageURI(uri);
                imgFotoPreview.setVisibility(View.VISIBLE);
                btnRemoverFoto.setVisibility(View.VISIBLE);
                mostrarStatusFormulario("Foto selecionada. Ela será enviada ao publicar.");
            });

    @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater,
                                                   @Nullable ViewGroup container,
                                                   @Nullable Bundle savedInstanceState) {
        raiz = inflater.inflate(R.layout.fragment_criar_evento_api, container, false);
        editarUuid = getArguments() == null ? null : getArguments().getString(ARG_EDITAR_UUID);
        restaurandoEdicao = editarUuid != null && savedInstanceState != null;
        if (editarUuid != null) {
            ((TextView) raiz.findViewById(R.id.txtCabecalhoCriarApi)).setText("Editar evento");
            ((TextView) raiz.findViewById(R.id.txtSubcabecalhoCriarApi))
                    .setText("Atualize as informações e salve seu evento.");
        }
        View cabecalho = raiz.findViewById(R.id.cabecalhoCriarEvento);
        final int topoOriginal = cabecalho.getPaddingTop();
        ViewCompat.setOnApplyWindowInsetsListener(cabecalho, (v, insets) -> {
            int statusBar = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top;
            v.setPadding(v.getPaddingLeft(), topoOriginal + statusBar,
                    v.getPaddingRight(), v.getPaddingBottom());
            return insets;
        });
        ViewCompat.requestApplyInsets(cabecalho);

        edtTitulo = raiz.findViewById(R.id.edtTitulo);
        edtDescricao = raiz.findViewById(R.id.edtDescricao);
        edtNomeLocal = raiz.findViewById(R.id.edtNomeLocal);
        edtCep = raiz.findViewById(R.id.edtCep);
        edtLogradouro = raiz.findViewById(R.id.edtLogradouro);
        edtNumero = raiz.findViewById(R.id.edtNumero);
        edtComplemento = raiz.findViewById(R.id.edtComplemento);
        edtBairro = raiz.findViewById(R.id.edtBairro);
        edtCidade = raiz.findViewById(R.id.edtCidade);
        edtUf = raiz.findViewById(R.id.edtUf);
        edtCapacidade = raiz.findViewById(R.id.edtCapacidade);
        autoEsporte = raiz.findViewById(R.id.autoEsporte);
        txtStatusCep = raiz.findViewById(R.id.txtStatusCep);
        txtData = raiz.findViewById(R.id.txtDataEvento);
        txtHoraInicio = raiz.findViewById(R.id.txtHoraInicio);
        txtHoraFim = raiz.findViewById(R.id.txtHoraFim);
        txtStatusPublicacao = raiz.findViewById(R.id.txtStatusCriarApi);
        btnBuscarCep = raiz.findViewById(R.id.btnBuscarCep);
        btnPublicar = raiz.findViewById(R.id.btnPublicar);
        imgFotoPreview = raiz.findViewById(R.id.imgFotoPreview);
        btnRemoverFoto = raiz.findViewById(R.id.btnRemoverFotoApi);
        txtPosicaoEvento = raiz.findViewById(R.id.txtPosicaoEvento);
        btnMarcarNoMapa = raiz.findViewById(R.id.btnMarcarNoMapa);
        btnMarcarNoMapa.setOnClickListener(v -> abrirMapaParaEndereco());

        edtCep.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                String atual = apenasDigitos(s.toString());
                // Evita que uma busca do CEP anterior preencha este endereço.
                if (cepEmConsulta != null && !cepEmConsulta.equals(atual)) {
                    cepSequencia++;
                    encerrarBuscaCep();
                    cepEmConsulta = null;
                    txtStatusCep.setText("CEP alterado. Busque novamente ou preencha manualmente.");
                }
                if (!cepValidado.isEmpty() && !cepValidado.equals(atual)) {
                    cepValidado = "";
                    // Preserva o que o usuário digitou: não limpar o endereço inteiro.
                    txtStatusCep.setText("Confira o endereço após alterar o CEP.");
                }
            }
            @Override public void afterTextChanged(Editable s) { }
        });

        TextWatcher enderecoWatcher = new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                if (posicaoConfirmada != null && !chaveEnderecoAtual().equals(chavePosicaoConfirmada)) {
                    posicaoConfirmada = null;
                    chavePosicaoConfirmada = null;
                    atualizarResumoPosicao();
                }
            }
            @Override public void afterTextChanged(Editable s) { }
        };
        for (EditText campo : new EditText[]{edtNomeLocal, edtCep, edtLogradouro,
                edtNumero, edtComplemento, edtBairro, edtCidade, edtUf}) {
            campo.addTextChangedListener(enderecoWatcher);
        }

        btnBuscarCep.setOnClickListener(v -> consultarCep());
        txtData.setOnClickListener(v -> escolherData());
        txtHoraInicio.setOnClickListener(v -> escolherHora(true));
        txtHoraFim.setOnClickListener(v -> escolherHora(false));
        raiz.findViewById(R.id.btnEscolherFoto).setOnClickListener(v -> fotoPicker.launch(
                new String[]{"image/jpeg", "image/png", "image/webp"}));
        btnRemoverFoto.setOnClickListener(v -> {
            fotoRemovida = true;
            fotoUri = null;
            fotoJaEnviadaUri = null;
            fotoJaEnviadaUrl = null;
            imgFotoPreview.setImageDrawable(null);
            imgFotoPreview.setVisibility(View.GONE);
            btnRemoverFoto.setVisibility(View.GONE);
        });
        btnPublicar.setOnClickListener(v -> publicar());
        btnPublicar.setText(editarUuid == null ? "Publicar evento" : "Salvar alterações");
        carregarEsportes();
        return raiz;
    }

    private boolean telaAtiva() {
        return isAdded() && raiz != null && getView() == raiz;
    }

    /** Mostra avisos de erro apenas quando sao uteis.
     *  Se o aviso tiver sido retirado do XML, nenhuma tela deve sofrer crash. */
    private void mostrarStatusFormulario(String mensagem) {
        if (txtStatusPublicacao == null) return;
        String texto = mensagem == null ? "" : mensagem.trim();
        String m = texto.toLowerCase(Locale.ROOT);
        boolean falha = m.startsWith("erro") || m.startsWith("falha")
                || m.startsWith("não foi possível") || m.startsWith("nao foi possivel")
                || m.startsWith("sem conexão") || m.startsWith("nenhuma modalidade")
                || m.startsWith("este evento");
        if (falha) txtStatusPublicacao.setText(texto);
        txtStatusPublicacao.setVisibility(falha ? View.VISIBLE : View.GONE);
    }

    private void carregarEsportes() {
        btnPublicar.setEnabled(false);
        mostrarStatusFormulario("Carregando modalidades da API...");
        chamadaEsportes = ApiClient.get().listarEsportes();
        chamadaEsportes.enqueue(new Callback<List<EsporteResponse>>() {
            @Override public void onResponse(@NonNull Call<List<EsporteResponse>> c,
                                              @NonNull Response<List<EsporteResponse>> r) {
                if (!telaAtiva() || c.isCanceled()) return;
                if (!r.isSuccessful() || r.body() == null || r.body().isEmpty()) {
                    mostrarStatusFormulario("Não foi possível carregar as modalidades: " + ApiErrors.mensagem(r));
                    return;
                }
                esportes.clear();
                List<String> nomes = new ArrayList<>();
                for (EsporteResponse e : r.body()) {
                    if (e.id != null && e.nome != null) {
                        esportes.add(e);
                        nomes.add(e.nome);
                    }
                }
                if (esportes.isEmpty()) {
                    mostrarStatusFormulario("Nenhuma modalidade disponível no servidor.");
                    return;
                }
                autoEsporte.setAdapter(new ArrayAdapter<>(requireContext(),
                        android.R.layout.simple_dropdown_item_1line, nomes));
                autoEsporte.setOnClickListener(v -> autoEsporte.showDropDown());
                autoEsporte.setOnFocusChangeListener((v, foco) -> {
                    if (foco) autoEsporte.showDropDown();
                });
                autoEsporte.setOnItemClickListener((parent, view, pos, id) -> {
                    esporteSelecionado = esportes.get(pos);
                    autoEsporte.setText(esporteSelecionado.nome, false);
                });
                if (editarUuid == null) {
                    btnPublicar.setEnabled(true);
                    mostrarStatusFormulario("Modalidades carregadas. Preencha o evento para publicar.");
                } else carregarEventoEdicao();
            }
            @Override public void onFailure(@NonNull Call<List<EsporteResponse>> c, @NonNull Throwable t) {
                if (telaAtiva() && !c.isCanceled())
                    mostrarStatusFormulario("Sem conexão para carregar modalidades. Tente abrir a tela novamente.");
            }
        });
    }

    private static String apenasDigitos(String texto) {
        return texto.replaceAll("\\D", "");
    }
    private String texto(EditText campo) { return campo.getText().toString().trim(); }
    private boolean obrigatorio(EditText campo) {
        if (texto(campo).isEmpty()) {
            campo.setError("Campo obrigatório"); campo.requestFocus(); return false;
        }
        return true;
    }
    private void limparEndereco() {
        if (edtLogradouro == null) return;
        edtLogradouro.setText(""); edtBairro.setText(""); edtCidade.setText(""); edtUf.setText("");
    }
    private void encerrarBuscaCep() {
        if (cepTimeout != null) {
            cepHandler.removeCallbacks(cepTimeout);
            cepTimeout = null;
        }
        if (btnBuscarCep != null) {
            btnBuscarCep.setEnabled(true);
            btnBuscarCep.setText("Buscar");
        }
    }

    /** Consulta a partida apenas uma vez para preencher o formulario de edicao. */
    private void carregarEventoEdicao() {
        btnPublicar.setEnabled(false);
        mostrarStatusFormulario("Carregando evento para edicao...");
        chamadaCarregarEdicao = ApiClient.get().buscarEvento(editarUuid);
        chamadaCarregarEdicao.enqueue(new Callback<PartidaResponse>() {
            @Override public void onResponse(@NonNull Call<PartidaResponse> c,
                                               @NonNull Response<PartidaResponse> r) {
                if (!telaAtiva() || c.isCanceled()) return;
                if (!r.isSuccessful() || r.body() == null || r.body().local == null
                        || r.body().esporte == null) {
                    mostrarStatusFormulario("Nao foi possivel editar: " + ApiErrors.mensagem(r));
                    return;
                }
                PartidaResponse p = r.body();
                if ("CANCELADA".equalsIgnoreCase(p.situacao)
                        || "EM_ANDAMENTO".equalsIgnoreCase(p.situacao)
                        || "ENCERRADA".equalsIgnoreCase(p.situacao)) {
                    mostrarStatusFormulario("Este evento ja comecou ou foi cancelado.");
                    return;
                }
                original = p;
                if (!restaurandoEdicao) preencherEdicao(p);
                else {
                    preencherSnapshotOriginal(p);
                    if (fotoUri == null && !fotoRemovida && p.imagemUrl != null
                            && !p.imagemUrl.isEmpty()) {
                        imgFotoPreview.setVisibility(View.VISIBLE);
                        btnRemoverFoto.setVisibility(View.VISIBLE);
                        Glide.with(CriarEventoApiFragment.this).load(p.imagemUrl)
                                .centerCrop().into(imgFotoPreview);
                    }
                }
                atualizarResumoPosicao();
                btnPublicar.setEnabled(true);
                btnPublicar.setText("Salvar alterações");
                mostrarStatusFormulario("Altere o que quiser e salve. O endereco so muda se voce editar seus campos.");
            }
            @Override public void onFailure(@NonNull Call<PartidaResponse> c, @NonNull Throwable e) {
                if (telaAtiva() && !c.isCanceled())
                    mostrarStatusFormulario("Falha ao carregar o evento. Verifique sua conexão.");
            }
        });
    }

    private String[] camposEndereco() {
        return new String[] {texto(edtNomeLocal), texto(edtCep), texto(edtLogradouro),
                texto(edtNumero), texto(edtComplemento), texto(edtBairro),
                texto(edtCidade), texto(edtUf)};
    }

    private boolean enderecoAlterado() {
        return snapshotEndereco != null
                && !java.util.Arrays.equals(snapshotEndereco, camposEndereco());
    }

    private void preencherSnapshotOriginal(PartidaResponse p) {
        // Na recriacao apos rotacao, os EditTexts sao restaurados pelo Android.
        snapshotEndereco = extrairEndereco(p);
        selecionarEsporteEdicao(p);
    }

    private void preencherEdicao(PartidaResponse p) {
        edtTitulo.setText(p.titulo == null ? "" : p.titulo);
        edtDescricao.setText(p.descricao == null ? "" : p.descricao);
        String[] endereco = extrairEndereco(p);
        edtNomeLocal.setText(endereco[0]); edtCep.setText(endereco[1]);
        edtLogradouro.setText(endereco[2]); edtNumero.setText(endereco[3]);
        edtComplemento.setText(endereco[4]); edtBairro.setText(endereco[5]);
        edtCidade.setText(endereco[6]); edtUf.setText(endereco[7]);
        snapshotEndereco = camposEndereco();
        txtStatusCep.setText(endereco[1].isEmpty()
                ? "Endereco existente preservado. Para mudar, preencha todos os campos."
                : "Endereco existente carregado. CEP e opcional.");
        edtCapacidade.setText(p.maxJogadores == null ? "" : String.valueOf(p.maxJogadores));
        if (p.maxJogadores == null) edtCapacidade.setHint("Sem limite atual: informe 2 a 100");
        selecionarEsporteEdicao(p);
        try {
            String[] data = p.dataHoraInicio.substring(0, 10).split("-");
            ano = Integer.parseInt(data[0]); mes = Integer.parseInt(data[1]) - 1;
            dia = Integer.parseInt(data[2]);
            inicioHora = Integer.parseInt(p.dataHoraInicio.substring(11, 13));
            inicioMin = Integer.parseInt(p.dataHoraInicio.substring(14, 16));
            fimHora = Integer.parseInt(p.dataHoraFim.substring(11, 13));
            fimMin = Integer.parseInt(p.dataHoraFim.substring(14, 16));
            txtData.setText(String.format(Locale.ROOT, "📅  %02d/%02d/%04d", dia, mes + 1, ano));
            txtHoraInicio.setText(String.format(Locale.ROOT, "🕒  %02d:%02d", inicioHora, inicioMin));
            txtHoraFim.setText(String.format(Locale.ROOT, "🕒  %02d:%02d", fimHora, fimMin));
        } catch (RuntimeException err) {
            mostrarStatusFormulario("Verifique as datas antes de salvar a edicao.");
        }
        if (p.imagemUrl != null && !p.imagemUrl.trim().isEmpty()) {
            imgFotoPreview.setVisibility(View.VISIBLE);
            btnRemoverFoto.setVisibility(View.VISIBLE);
            Glide.with(this).load(p.imagemUrl).centerCrop().into(imgFotoPreview);
        }
    }

    private void selecionarEsporteEdicao(PartidaResponse p) {
        esporteSelecionado = null;
        for (EsporteResponse e : esportes) {
            if (p.esporte.id != null && p.esporte.id.equals(e.id)) {
                esporteSelecionado = e;
                autoEsporte.setText(e.nome, false);
                break;
            }
        }
        if (p.quadra != null) {
            // Quadra antiga tem esporte/local fixos: evita 400 por inconsistencia.
            autoEsporte.setEnabled(false);
            for (EditText campo : new EditText[]{edtNomeLocal, edtCep, edtLogradouro,
                    edtNumero, edtComplemento, edtBairro, edtCidade, edtUf})
                campo.setEnabled(false);
            btnBuscarCep.setEnabled(false);
            if (btnMarcarNoMapa != null) btnMarcarNoMapa.setEnabled(false);
            txtStatusCep.setText("Evento com quadra vinculada: edite titulo, foto, data, horarios e vagas.");
        }
    }

    /** O endereco atual pode nao ter sido cadastrado no formato do formulario. */
    private String[] extrairEndereco(PartidaResponse p) {
        String[] campos = new String[]{ p.local == null || p.local.nome == null ? "" : p.local.nome,
                "", "", "", "", "", "", ""};
        if (p.local == null || p.local.endereco == null) return campos;
        String[] partes = p.local.endereco.split(" - ");
        if (partes.length < 4 || !partes[partes.length - 1].startsWith("CEP ")) return campos;
        String[] cidadeUf = partes[partes.length - 2].split("/", 2);
        int virgula = partes[0].lastIndexOf(", ");
        if (virgula < 1 || cidadeUf.length != 2) return campos;
        campos[1] = apenasDigitos(partes[partes.length - 1]);
        campos[2] = partes[0].substring(0, virgula);
        campos[3] = partes[0].substring(virgula + 2);
        campos[5] = partes[partes.length - 3];
        campos[6] = cidadeUf[0]; campos[7] = cidadeUf[1];
        if (partes.length > 4) {
            StringBuilder complemento = new StringBuilder();
            for (int i = 1; i < partes.length - 3; i++) {
                if (complemento.length() > 0) complemento.append(" - ");
                complemento.append(partes[i]);
            }
            campos[4] = complemento.toString();
        }
        return campos;
    }

    private void consultarCep() {
        final String consultado = apenasDigitos(texto(edtCep));
        if (!consultado.matches("\\d{8}")) {
            edtCep.setError("Informe os 8 números do CEP");
            return;
        }

        final int requisicao = ++cepSequencia;
        cepEmConsulta = consultado;
        cepValidado = "";
        btnBuscarCep.setEnabled(false);
        btnBuscarCep.setText("Buscando...");
        txtStatusCep.setText("Consultando CEP...");

        // Mesmo se a rede/DNS não responder, a interface é liberada em até 12 s.
        cepTimeout = () -> {
            if (!telaAtiva() || requisicao != cepSequencia) return;
            cepSequencia++; // Respostas atrasadas não podem substituir dados digitados.
            cepEmConsulta = null;
            encerrarBuscaCep();
            txtStatusCep.setText("A busca demorou. Preencha o endereço manualmente e publique.");
        };
        cepHandler.postDelayed(cepTimeout, TEMPO_MAXIMO_CEP_MS);

        try {
            ViaCepService.buscar(consultado, new ViaCepService.Callback() {
                @Override public void onSucesso(ViaCepService.Resposta resposta) {
                    if (!telaAtiva() || requisicao != cepSequencia) return;
                    encerrarBuscaCep();
                    cepEmConsulta = null;
                    if (!consultado.equals(apenasDigitos(texto(edtCep)))) return;
                    cepValidado = consultado;
                    edtLogradouro.setText(resposta.logradouro);
                    edtBairro.setText(resposta.bairro);
                    edtCidade.setText(resposta.cidade);
                    edtUf.setText(resposta.uf);
                    txtStatusCep.setText("✓ CEP localizado. Confira rua, número e endereço.");
                }

                @Override public void onErro(String mensagem) {
                    if (!telaAtiva() || requisicao != cepSequencia) return;
                    encerrarBuscaCep();
                    cepEmConsulta = null;
                    if (!consultado.equals(apenasDigitos(texto(edtCep)))) return;
                    txtStatusCep.setText(mensagem + " Você pode preencher o endereço manualmente.");
                    aviso("Consulta indisponível. Preencha o endereço manualmente.");
                }
            });
        } catch (RuntimeException e) {
            if (requisicao != cepSequencia) return;
            cepEmConsulta = null;
            encerrarBuscaCep();
            txtStatusCep.setText("Erro na consulta. Preencha o endereço manualmente.");
        }
    }

    private void escolherData() {
        Calendar hoje = Calendar.getInstance(TimeZone.getTimeZone("America/Sao_Paulo"));
        DatePickerDialog d = new DatePickerDialog(requireContext(), (p, y, m, day) -> {
            ano=y; mes=m; dia=day;
            txtData.setText(String.format(Locale.getDefault(), "📅  %02d/%02d/%04d", day, m+1, y));
        }, ano > 0 ? ano : hoje.get(Calendar.YEAR), mes >= 0 ? mes : hoje.get(Calendar.MONTH),
                dia > 0 ? dia : hoje.get(Calendar.DAY_OF_MONTH));
        d.getDatePicker().setMinDate(System.currentTimeMillis() - 60_000L);
        d.show();
    }
    private void escolherHora(boolean inicio) {
        Calendar hoje = Calendar.getInstance(TimeZone.getTimeZone("America/Sao_Paulo"));
        int h = inicio && inicioHora >= 0 ? inicioHora : !inicio && fimHora >= 0 ? fimHora
                : hoje.get(Calendar.HOUR_OF_DAY);
        int m = inicio && inicioMin >= 0 ? inicioMin : !inicio && fimMin >= 0 ? fimMin : 0;
        new TimePickerDialog(requireContext(), (p, hEscolhida, mEscolhido) -> {
            if (inicio) {
                inicioHora = hEscolhida; inicioMin = mEscolhido;
                txtHoraInicio.setText(String.format(Locale.ROOT, "🕒  %02d:%02d", inicioHora, inicioMin));
            } else {
                fimHora = hEscolhida; fimMin = mEscolhido;
                txtHoraFim.setText(String.format(Locale.ROOT, "🕒  %02d:%02d", fimHora, fimMin));
            }
        }, h, m, true).show();
    }
    private String iso(int h, int m) {
        return String.format(Locale.ROOT, "%04d-%02d-%02dT%02d:%02d:00", ano, mes+1, dia, h, m);
    }

    private static class Dados {
        String titulo, descricao, nomeLocal, endereco, fotoUri, inicio, fim, chaveLocal, buscaGeografica, cep;
        int esporteId;
        Integer max;
        String localIdExistente, quadraIdExistente;
    }

    private Dados validar() {
        if (editarUuid != null && original == null) {
            aviso("Aguarde o evento terminar de carregar."); return null;
        }
        boolean mudarLocal = editarUuid == null || enderecoAlterado();
        if (!obrigatorio(edtTitulo) || (mudarLocal && (!obrigatorio(edtNomeLocal)
                || !obrigatorio(edtCep) || !obrigatorio(edtLogradouro)
                || !obrigatorio(edtNumero) || !obrigatorio(edtBairro)
                || !obrigatorio(edtCidade) || !obrigatorio(edtUf)))) return null;
        if (editarUuid == null && !obrigatorio(edtCapacidade)) return null;
        if (texto(edtTitulo).length() > 100 || texto(edtDescricao).length() > 1000) {
            aviso("Confira o limite do titulo (100) e descricao (1000 caracteres)."); return null;
        }
        if (esporteSelecionado == null) {
            autoEsporte.setError("Selecione uma modalidade da lista");
            return null;
        }
        // A API recebe o endereço em texto. O ViaCEP ajuda no preenchimento,
        // mas não é requisito para criar um local ou evento.
        if (mudarLocal && !apenasDigitos(texto(edtCep)).matches("\\d{8}")) {
            edtCep.setError("Informe um CEP com 8 dígitos"); return null;
        }
        if (mudarLocal && !texto(edtUf).matches("[A-Za-z]{2}")) {
            edtUf.setError("UF deve ter duas letras"); return null;
        }
        if (ano < 0 || inicioHora < 0 || fimHora < 0) {
            aviso("Escolha data, horário de início e horário de término."); return null;
        }
        String inicio = iso(inicioHora, inicioMin);
        String fim = iso(fimHora, fimMin);
        if (editarUuid != null && original != null
                && original.dataHoraInicio != null && original.dataHoraFim != null
                && original.dataHoraInicio.length() >= 16 && original.dataHoraFim.length() >= 16
                && inicio.substring(0, 16).equals(original.dataHoraInicio.substring(0, 16))
                && fim.substring(11, 16).equals(original.dataHoraFim.substring(11, 16))) {
            // Preserva o dia do termino quando o evento original vira a madrugada.
            fim = original.dataHoraFim;
        }
        long iniMillis = PartidaMapper.parseMillis(inicio);
        long fimMillis = PartidaMapper.parseMillis(fim);
        if (iniMillis <= System.currentTimeMillis()) {
            aviso("O evento precisa começar no futuro."); return null;
        }
        long duracao = fimMillis - iniMillis;
        if (duracao < 15 * 60_000L || duracao > 12 * 60 * 60_000L) {
            aviso("Término deve ser depois do início, com duração de 15 minutos a 12 horas.");
            return null;
        }
        if (iniMillis > System.currentTimeMillis() + 365L * 24L * 60L * 60L * 1000L) {
            aviso("O evento deve ocorrer em até 1 ano."); return null;
        }
        Integer max = null;
        if (!texto(edtCapacidade).isEmpty()) {
            try { max = Integer.parseInt(texto(edtCapacidade)); }
            catch (NumberFormatException e) { edtCapacidade.setError("Número inválido"); return null; }
            if (max < 2 || max > 100) {
                edtCapacidade.setError("Informe entre 2 e 100 participantes"); return null;
            }
        } else if (editarUuid == null) {
            edtCapacidade.setError("Informe as vagas"); return null;
        }
        String complemento = texto(edtComplemento);
        String end = texto(edtLogradouro) + ", " + texto(edtNumero)
                + (complemento.isEmpty() ? "" : " - " + complemento)
                + " - " + texto(edtBairro) + " - " + texto(edtCidade) + "/"
                + texto(edtUf).toUpperCase(Locale.ROOT) + " - CEP " + apenasDigitos(texto(edtCep));
        if (mudarLocal && end.length() > 300) {
            edtComplemento.setError("Endereço ultrapassou 300 caracteres."); return null;
        }
        Dados d = new Dados();
        d.titulo = texto(edtTitulo);
        d.descricao = texto(edtDescricao).isEmpty() ? null : texto(edtDescricao);
        d.nomeLocal = mudarLocal ? texto(edtNomeLocal) : original.local.nome;
        d.endereco = mudarLocal ? end : original.local.endereco;
        d.esporteId = esporteSelecionado.id;
        d.fotoUri = fotoUri;
        d.inicio = inicio;
        d.fim = fim;
        d.max = max;
        d.chaveLocal = d.nomeLocal + "|" + d.endereco;
        d.cep = apenasDigitos(texto(edtCep));
        d.buscaGeografica = texto(edtLogradouro) + ", " + texto(edtNumero) + ", "
                + texto(edtBairro) + ", " + texto(edtCidade) + ", "
                + texto(edtUf) + ", Brasil";
        d.localIdExistente = mudarLocal ? null : original.local.id;
        d.quadraIdExistente = original == null || original.quadra == null ? null : original.quadra.id;
        return d;
    }

    private void publicar() {
        if (enviando) return;
        Dados d = validar();
        if (d == null) return;
        String info = (editarUuid == null
                ? "Seu evento ficará disponível para os participantes. O endereço será exibido na página do evento."
                : "As alterações aparecerão para os participantes assim que atualizarem os dados do evento.")
                + "\n\n" + d.titulo + "\n" + d.nomeLocal + "\n" + d.endereco
                + "\n" + d.inicio.replace('T', ' ');
        if (cepValidado.isEmpty() && (editarUuid == null || enderecoAlterado())) {
            info += "\n\nATENÇÃO: o CEP não foi confirmado. "
                    + "Confira os dados do endereço antes de publicar.";
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(editarUuid == null ? "Publicar este evento?" : "Salvar alterações no evento?")
                .setMessage(info)
                .setNegativeButton("Voltar", null)
                .setPositiveButton(editarUuid == null ? "Publicar" : "Salvar", (dialog, which) -> iniciarPublicacao(d))
                .show();
    }

    private void emAndamento(String status) {
        if (!telaAtiva()) return;
        mostrarStatusFormulario(status);
        btnPublicar.setEnabled(false);
        btnPublicar.setText(editarUuid == null ? "Publicando..." : "Salvando...");
    }
    private void falhou(String status) {
        enviando = false;
        if (!telaAtiva()) return;
        mostrarStatusFormulario(status);
        btnPublicar.setEnabled(!esportes.isEmpty());
        btnPublicar.setText(editarUuid == null ? "Publicar evento" : "Salvar alterações");
        aviso(status);
    }
    private void iniciarPublicacao(Dados dados) {
        enviando = true;
        if (dados.fotoUri == null) {
            criarLocal(dados, editarUuid != null && !fotoRemovida && original != null
                    ? original.imagemUrl : null);
            return;
        }
        if (dados.fotoUri.equals(fotoJaEnviadaUri) && fotoJaEnviadaUrl != null) {
            criarLocal(dados, fotoJaEnviadaUrl);
            return;
        }
        emAndamento("Enviando foto ao servidor...");
        try {
            Uri uri = Uri.parse(dados.fotoUri);
            UriImagemRequestBody corpo = new UriImagemRequestBody(
                    requireContext().getContentResolver(), uri);
            String extensao = "jpg";
            if (corpo.contentType() != null) {
                if ("image/png".equals(corpo.contentType().toString())) extensao = "png";
                if ("image/webp".equals(corpo.contentType().toString())) extensao = "webp";
            }
            MultipartBody.Part parte = MultipartBody.Part.createFormData("arquivo",
                    "capa_sportfy." + extensao, corpo);
            chamadaFoto = ApiClient.get().enviarImagem(parte);
            chamadaFoto.enqueue(new Callback<ImagemUploadResponse>() {
                @Override public void onResponse(@NonNull Call<ImagemUploadResponse> c,
                                                @NonNull Response<ImagemUploadResponse> r) {
                    if (!telaAtiva() || c.isCanceled()) return;
                    if (!r.isSuccessful() || r.body() == null || r.body().url == null) {
                        falhou("Não foi possível enviar a foto: " + ApiErrors.mensagem(r)); return;
                    }
                    fotoJaEnviadaUri = dados.fotoUri;
                    fotoJaEnviadaUrl = r.body().url;
                    criarLocal(dados, fotoJaEnviadaUrl);
                }
                @Override public void onFailure(@NonNull Call<ImagemUploadResponse> c,
                                               @NonNull Throwable t) {
                    if (telaAtiva() && !c.isCanceled())
                        falhou("Falha ao enviar a foto. Confira formato (JPG/PNG/WEBP), 5 MB e conexão.");
                }
            });
        } catch (IllegalArgumentException e) {
            falhou(e.getMessage());
        }
    }
    /** Mesma chave usada durante o envio: invalida marcacoes de enderecos antigos. */
    private String chaveEnderecoAtual() {
        if (original != null && original.local != null && snapshotEndereco != null
                && !enderecoAlterado()) {
            return original.local.nome + "|" + original.local.endereco;
        }
        String complemento = texto(edtComplemento);
        String end = texto(edtLogradouro) + ", " + texto(edtNumero)
                + (complemento.isEmpty() ? "" : " - " + complemento)
                + " - " + texto(edtBairro) + " - " + texto(edtCidade) + "/"
                + texto(edtUf).toUpperCase(Locale.ROOT) + " - CEP "
                + apenasDigitos(texto(edtCep));
        return texto(edtNomeLocal) + "|" + end;
    }

    private boolean temEnderecoParaMapa() {
        if (texto(edtLogradouro).isEmpty() || texto(edtNumero).isEmpty()
                || texto(edtCidade).isEmpty() || texto(edtUf).length() != 2) {
            aviso("Preencha rua, numero, cidade e UF antes de marcar o local no mapa.");
            return false;
        }
        return true;
    }

    private void atualizarResumoPosicao() {
        if (txtPosicaoEvento == null) return;
        if (posicaoConfirmada != null && chaveEnderecoAtual().equals(chavePosicaoConfirmada)) {
            txtPosicaoEvento.setText("Localizacao confirmada no mapa. Este ponto sera usado na busca por distancia.");
            return;
        }
        if (original != null && original.local != null
                && original.local.latitude != null && original.local.longitude != null
                && !enderecoAlterado()) {
            txtPosicaoEvento.setText("Este evento ja possui uma posicao. Voce pode ajusta-la no mapa.");
            return;
        }
        txtPosicaoEvento.setText("Confirme o ponto no mapa para melhorar a busca por proximidade.");
    }

    /** Marcacao opcional antes de publicar. NUNCA usa o GPS pessoal como endereco do evento. */
    private void abrirMapaParaEndereco() {
        if (enviando || !temEnderecoParaMapa()) return;
        final String chave = chaveEnderecoAtual();
        LocalizacaoEnderecoService.Coordenadas inicial = null;
        if (chave.equals(chavePosicaoConfirmada)) inicial = posicaoConfirmada;
        else if (original != null && original.local != null && !enderecoAlterado()
                && original.local.latitude != null && original.local.longitude != null) {
            inicial = new LocalizacaoEnderecoService.Coordenadas(
                    original.local.latitude, original.local.longitude);
        } else if (chave.equals(enderecoGeocodificado)) inicial = coordenadasEndereco;
        if (inicial != null) {
            abrirSeletorPosicao(chave, inicial, null, null);
            return;
        }
        btnMarcarNoMapa.setEnabled(false);
        txtPosicaoEvento.setText("Buscando o endereco para abrir o mapa...");
        final String query = texto(edtLogradouro) + ", " + texto(edtNumero) + ", "
                + texto(edtBairro) + ", " + texto(edtCidade) + ", " + texto(edtUf) + ", Brasil";
        final String cep = apenasDigitos(texto(edtCep));
        // Nao esperar indefinidamente pelo Geocoder/servico de CEP.
        final int seq = ++geoSequencia;
        if (geoTimeout != null) geoHandler.removeCallbacks(geoTimeout);
        geoTimeout = () -> {
            if (!telaAtiva() || seq != geoSequencia) return;
            geoSequencia++;
            btnMarcarNoMapa.setEnabled(true);
            abrirSeletorPosicao(chave, null, null, null);
        };
        geoHandler.postDelayed(geoTimeout, 8_000L);
        LocalizacaoEnderecoService.buscar(requireContext().getApplicationContext(), query, cep,
                posicao -> {
                    if (!telaAtiva() || seq != geoSequencia) return;
                    geoHandler.removeCallbacks(geoTimeout);
                    geoTimeout = null;
                    btnMarcarNoMapa.setEnabled(true);
                    if (chave.equals(chaveEnderecoAtual())) {
                        enderecoGeocodificado = chave;
                        coordenadasEndereco = posicao;
                    }
                    abrirSeletorPosicao(chave, posicao, null, null);
                });
    }

    private void abrirSeletorPosicao(String chave,
                                     @Nullable LocalizacaoEnderecoService.Coordenadas inicial,
                                     @Nullable Dados pendente, @Nullable String imagemUrl) {
        if (!telaAtiva()) return;
        SeletorMapaEvento.abrir(requireContext(), inicial, selecionada -> {
            if (!telaAtiva()) return;
            // Se o endereco mudou enquanto o mapa estava aberto, nao reutilizar o ponto.
            if (!chave.equals(chaveEnderecoAtual())) {
                falhou("O endereco foi alterado. Confirme o novo ponto no mapa.");
                return;
            }
            posicaoConfirmada = selecionada;
            chavePosicaoConfirmada = chave;
            enderecoGeocodificado = chave;
            coordenadasEndereco = selecionada;
            atualizarResumoPosicao();
            if (pendente != null) criarLocalComCoordenadas(pendente, imagemUrl);
        }, () -> {
            if (pendente != null) falhou("Publicacao interrompida. Confira a localizacao e tente novamente.");
            else atualizarResumoPosicao();
        });
    }

    private void decidirSemCoordenadas(Dados d, @Nullable String imagemUrl) {
        if (!telaAtiva()) return;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle("Nao encontramos o ponto do evento")
                .setMessage("O endereco foi preenchido, mas nao conseguimos obter sua posicao. "
                        + "Marque-o no mapa para que os participantes possam encontra-lo pelo filtro de proximidade.")
                .setPositiveButton("Marcar no mapa", (dialog, which) -> {
                    abrirSeletorPosicao(d.chaveLocal, null, d, imagemUrl);
                })
                .setNeutralButton("Publicar sem proximidade", (dialog, which) -> {
                    // Decisao expressa: o evento sera encontrado por nome/cidade, mas nao por raio.
                    criarLocalComCoordenadas(d, imagemUrl);
                })
                .setNegativeButton("Revisar endereco", (dialog, which) -> {
                    falhou("Confira o endereco ou marque a localizacao antes de publicar.");
                })
                .setOnCancelListener(dialog -> falhou("Confira o endereco antes de publicar."))
                .show();
    }

    /** Geocodificacao em segundo plano; sem coordenadas exige uma escolha explicita. */
    private void criarLocal(Dados d, @Nullable String imagemUrl) {
        if (posicaoConfirmada != null && d.chaveLocal.equals(chavePosicaoConfirmada)) {
            coordenadasEndereco = posicaoConfirmada;
            enderecoGeocodificado = d.chaveLocal;
            criarLocalComCoordenadas(d, imagemUrl);
            return;
        }
        if (d.localIdExistente != null && original != null && original.local != null
                && original.local.latitude != null && original.local.longitude != null) {
            // Edicao sem alteracao do endereco: preserva a localizacao ja salva.
            criarEvento(d, imagemUrl, d.localIdExistente);
            return;
        }
        if (d.chaveLocal.equals(enderecoGeocodificado)) {
            if (coordenadasEndereco == null) decidirSemCoordenadas(d, imagemUrl);
            else criarLocalComCoordenadas(d, imagemUrl);
            return;
        }
        emAndamento("Localizando o endereco para eventos proximos...");
        final int sequencia = ++geoSequencia;
        if (geoTimeout != null) geoHandler.removeCallbacks(geoTimeout);
        geoTimeout = () -> {
            if (!telaAtiva() || sequencia != geoSequencia) return;
            geoSequencia++;
            enderecoGeocodificado = d.chaveLocal;
            coordenadasEndereco = null;
            decidirSemCoordenadas(d, imagemUrl);
        };
        geoHandler.postDelayed(geoTimeout, 9_000L);
        LocalizacaoEnderecoService.buscar(requireContext().getApplicationContext(), d.buscaGeografica,
                d.cep, resultado -> {
                    if (!telaAtiva() || sequencia != geoSequencia) return;
                    geoHandler.removeCallbacks(geoTimeout);
                    geoTimeout = null;
                    enderecoGeocodificado = d.chaveLocal;
                    coordenadasEndereco = resultado;
                    if (resultado == null) decidirSemCoordenadas(d, imagemUrl);
                    else criarLocalComCoordenadas(d, imagemUrl);
                });
    }

    private void criarLocalComCoordenadas(Dados d, @Nullable String imagemUrl) {
        if (d.localIdExistente != null) {
            // Eventos antigos criados sem coordenadas podem ser corrigidos ao editar.
            // Somente o dono do local pode fazer o PUT: se nao for, salva-se o evento mesmo assim.
            if (coordenadasEndereco != null && original != null && original.local != null
                    && (original.local.latitude == null || original.local.longitude == null
                    || (posicaoConfirmada != null && d.chaveLocal.equals(chavePosicaoConfirmada)))) {
                emAndamento("Atualizando a posicao do local anterior...");
                LocalCriarRequest atualizar = new LocalCriarRequest(d.nomeLocal, d.endereco,
                        original.local.tipo == null ? "OUTRO" : original.local.tipo,
                        !Boolean.FALSE.equals(original.local.publico),
                        coordenadasEndereco.latitude, coordenadasEndereco.longitude);
                chamadaLocal = ApiClient.get().atualizarLocal(d.localIdExistente, atualizar);
                chamadaLocal.enqueue(new Callback<LocalResponse>() {
                    @Override public void onResponse(@NonNull Call<LocalResponse> c,
                                                      @NonNull Response<LocalResponse> r) {
                        if (!telaAtiva() || c.isCanceled()) return;
                        if (!r.isSuccessful()) {
                            falhou("Nao foi possivel salvar a posicao do local antigo: "
                                    + ApiErrors.mensagem(r) + ". O evento nao foi alterado.");
                            return;
                        }
                        criarEvento(d, imagemUrl, d.localIdExistente);
                    }
                    @Override public void onFailure(@NonNull Call<LocalResponse> c, @NonNull Throwable t) {
                        if (telaAtiva() && !c.isCanceled())
                            falhou("Falha ao atualizar o local anterior. Tente novamente quando houver conexao.");
                    }
                });
            } else criarEvento(d, imagemUrl, d.localIdExistente);
            return;
        }
        if (d.chaveLocal.equals(localJaCriadoChave) && localJaCriadoId != null) {
            criarEvento(d, imagemUrl, localJaCriadoId);
            return;
        }
        emAndamento(coordenadasEndereco == null ?
                "Nao foi possivel localizar o endereco no mapa. Cadastrando mesmo assim..." :
                "Cadastrando endereco e coordenadas no servidor...");
        String tipo = original != null && original.local != null && original.local.tipo != null
                ? original.local.tipo : "OUTRO";
        boolean publico = original == null || original.local == null
                || !Boolean.FALSE.equals(original.local.publico);
        Double lat = coordenadasEndereco == null ? null : coordenadasEndereco.latitude;
        Double lon = coordenadasEndereco == null ? null : coordenadasEndereco.longitude;
        chamadaLocal = ApiClient.get().criarLocal(
                new LocalCriarRequest(d.nomeLocal, d.endereco, tipo, publico, lat, lon));
        chamadaLocal.enqueue(new Callback<LocalResponse>() {
            @Override public void onResponse(@NonNull Call<LocalResponse> c,
                                              @NonNull Response<LocalResponse> r) {
                if (!telaAtiva() || c.isCanceled()) return;
                if (!r.isSuccessful() || r.body() == null || r.body().id == null) {
                    falhou("Erro ao cadastrar o endereco: " + ApiErrors.mensagem(r)); return;
                }
                localJaCriadoChave = d.chaveLocal;
                localJaCriadoId = r.body().id;
                criarEvento(d, imagemUrl, localJaCriadoId);
            }
            @Override public void onFailure(@NonNull Call<LocalResponse> c,
                                             @NonNull Throwable t) {
                if (telaAtiva() && !c.isCanceled())
                    falhou("Nao foi possivel confirmar o endereco. Verifique o servidor antes de repetir.");
            }
        });
    }
    private void criarEvento(Dados d, @Nullable String imagemUrl, String localId) {
        emAndamento(editarUuid == null ? "Publicando evento..."
                : "Salvando alterações...");
        EventoCriarRequest req = new EventoCriarRequest();
        req.localId = localId;
        req.esporteId = d.esporteId;
        req.quadraId = d.quadraIdExistente; // Para edicao de evento antigo com quadra, preserva o vinculo.
        req.titulo = d.titulo;
        req.descricao = d.descricao;
        req.imagemUrl = imagemUrl;
        req.dataHoraInicio = d.inicio;
        req.dataHoraFim = d.fim;
        req.maxJogadores = d.max;
        chamadaEvento = editarUuid == null
                ? ApiClient.get().criarEvento(req) : ApiClient.get().editarEvento(editarUuid, req);
        chamadaEvento.enqueue(new Callback<PartidaResponse>() {
            @Override public void onResponse(@NonNull Call<PartidaResponse> c,
                                              @NonNull Response<PartidaResponse> r) {
                if (!telaAtiva() || c.isCanceled()) return;
                enviando = false;
                btnPublicar.setEnabled(true);
                btnPublicar.setText(editarUuid == null ? "Publicar evento" : "Salvar alterações");
                if (!r.isSuccessful() || r.body() == null || r.body().id == null) {
                    mostrarStatusFormulario("Erro ao salvar: " + ApiErrors.mensagem(r));
                    return;
                }
                // Organizador ja esta confirmado pelo backend: programa seus lembretes.
                // A tela Detalhes solicitara permissao no Android 13+ se necessaria.
                try {
                    LembreteScheduler.agendarPadrao(requireContext(), PartidaMapper.converter(r.body()));
                } catch (Exception e) {
                    android.util.Log.w("SportfyLembrete", "Falha ao agendar apos publicar", e);
                }
                aviso(editarUuid == null ? "Seu evento foi publicado!" : "Alterações salvas!");
                if (editarUuid != null) {
                    getParentFragmentManager().popBackStack(); // Volta aos detalhes, que recarregam.
                } else {
                    getParentFragmentManager().beginTransaction()
                            .replace(R.id.fragment_container,
                                    DetalhesEventoApiFragment.novaInstancia(r.body().id))
                            .addToBackStack("evento_publicado_v103")
                            .commit();
                }
            }
            @Override public void onFailure(@NonNull Call<PartidaResponse> c,
                                             @NonNull Throwable t) {
                if (telaAtiva() && !c.isCanceled())
                    falhou(editarUuid == null
                            ? "Conexão interrompida. Confira Meus Eventos ANTES de publicar novamente."
                            : "Conexão interrompida. Reabra o evento para confirmar antes de tentar salvar novamente.");
            }
        });
    }

    private void aviso(String mensagem) {
        if (isAdded()) Toast.makeText(requireContext(), mensagem, Toast.LENGTH_LONG).show();
    }

    @Override public void onSaveInstanceState(@NonNull Bundle out) {
        out.putString(K_CEP, cepValidado);
        out.putString(K_FOTO, fotoUri);
        out.putBoolean(K_FOTO_REMOVIDA, fotoRemovida);
        if (posicaoConfirmada != null && chavePosicaoConfirmada != null) {
            out.putString(K_PONTO_CHAVE, chavePosicaoConfirmada);
            out.putDouble(K_PONTO_LAT, posicaoConfirmada.latitude);
            out.putDouble(K_PONTO_LON, posicaoConfirmada.longitude);
        }
        out.putInt(K_ANO, ano); out.putInt(K_MES, mes); out.putInt(K_DIA, dia);
        out.putInt(K_HI, inicioHora); out.putInt(K_MI, inicioMin);
        out.putInt(K_HF, fimHora); out.putInt(K_MF, fimMin);
        super.onSaveInstanceState(out);
    }
    @Override public void onViewStateRestored(@Nullable Bundle saved) {
        super.onViewStateRestored(saved);
        if (saved == null) return;
        cepValidado = saved.getString(K_CEP, "");
        fotoUri = saved.getString(K_FOTO);
        fotoRemovida = saved.getBoolean(K_FOTO_REMOVIDA, false);
        if (saved.containsKey(K_PONTO_LAT) && saved.containsKey(K_PONTO_LON)) {
            chavePosicaoConfirmada = saved.getString(K_PONTO_CHAVE);
            posicaoConfirmada = new LocalizacaoEnderecoService.Coordenadas(
                    saved.getDouble(K_PONTO_LAT), saved.getDouble(K_PONTO_LON));
            atualizarResumoPosicao();
        }
        ano = saved.getInt(K_ANO, -1); mes = saved.getInt(K_MES, -1); dia = saved.getInt(K_DIA, -1);
        inicioHora = saved.getInt(K_HI, -1); inicioMin = saved.getInt(K_MI, -1);
        fimHora = saved.getInt(K_HF, -1); fimMin = saved.getInt(K_MF, -1);
        if (fotoUri != null) {
            imgFotoPreview.setImageURI(Uri.parse(fotoUri));
            imgFotoPreview.setVisibility(View.VISIBLE);
            btnRemoverFoto.setVisibility(View.VISIBLE);
        }
        if (ano > 0) txtData.setText(String.format(Locale.getDefault(),
                "📅  %02d/%02d/%04d", dia, mes+1, ano));
        if (inicioHora >= 0) txtHoraInicio.setText(String.format(Locale.ROOT,
                "🕒  %02d:%02d", inicioHora, inicioMin));
        if (fimHora >= 0) txtHoraFim.setText(String.format(Locale.ROOT,
                "🕒  %02d:%02d", fimHora, fimMin));
    }
    @Override public void onDestroyView() {
        cepSequencia++;
        cepEmConsulta = null;
        if (cepTimeout != null) cepHandler.removeCallbacks(cepTimeout);
        cepTimeout = null;
        geoSequencia++;
        if (geoTimeout != null) geoHandler.removeCallbacks(geoTimeout);
        geoTimeout = null;
        if (chamadaCarregarEdicao != null) chamadaCarregarEdicao.cancel();
        if (chamadaEsportes != null) chamadaEsportes.cancel();
        if (chamadaFoto != null) chamadaFoto.cancel();
        if (chamadaLocal != null) chamadaLocal.cancel();
        if (chamadaEvento != null) chamadaEvento.cancel();
        raiz = null;
        super.onDestroyView();
    }
}
