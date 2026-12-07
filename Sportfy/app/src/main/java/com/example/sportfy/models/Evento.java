package com.example.sportfy.models;

public class Evento {
    private final long id;
    private final String titulo, esporte, local, descricao, organizador;
    private String dataHorario;
    private final int capacidade;
    private int participantes;
    private final Endereco endereco; // null nos eventos antigos de demonstração
    private final String fotoUri;    // imagem local de demonstração, não enviada a servidor
    private long inicioMillis = -1L, fimMillis = -1L;
    // API: UUID, nao confundir com id long dos eventos locais de demonstracao.
    private String apiId;
    private String imagemUrl;
    private boolean semLimite;

    public Evento(long id, String titulo, String esporte, String local,
                  String dataHorario, int participantes, int capacidade) {
        this(id, titulo, esporte, local, dataHorario, participantes, capacidade,
                "Um encontro para praticar esportes e conhecer novas pessoas.",
                "Equipe Sportfy", null, null);
    }

    // Mantém compatibilidade com as chamadas das versões V3 e V4.
    public Evento(long id, String titulo, String esporte, String local,
                  String dataHorario, int participantes, int capacidade,
                  String descricao, String organizador) {
        this(id, titulo, esporte, local, dataHorario, participantes, capacidade,
                descricao, organizador, null, null);
    }

    public Evento(long id, String titulo, String esporte, String local,
                  String dataHorario, int participantes, int capacidade,
                  String descricao, String organizador, Endereco endereco, String fotoUri) {
        this.id = id;
        this.titulo = titulo;
        this.esporte = esporte;
        this.local = local;
        this.dataHorario = dataHorario;
        this.participantes = participantes;
        this.capacidade = capacidade;
        this.descricao = descricao;
        this.organizador = organizador;
        this.endereco = endereco;
        this.fotoUri = fotoUri;
    }

    /** Evento vindo do servidor. Sem gerar um ID numerico artificial. */
    public static Evento daApi(String apiId, String titulo, String esporte, String local,
                               String dataHorario, int participantes, Integer capacidade,
                               String descricao, String organizador, String imagemUrl) {
        Evento novo = new Evento(-1L, titulo, esporte, local, dataHorario,
                participantes, capacidade == null ? 0 : capacidade,
                descricao, organizador, null, null);
        novo.apiId = apiId;
        novo.imagemUrl = imagemUrl;
        novo.semLimite = capacidade == null;
        return novo;
    }

    public boolean isDaApi() { return apiId != null && !apiId.isEmpty(); }
    public String getApiId() { return apiId; }
    public String getImagemUrl() { return imagemUrl; }
    public boolean isSemLimite() { return semLimite; }

    /** Início e término reais, usados para filtro e lembretes. */
    public void definirHorario(long inicioMillis, long fimMillis) {
        if (inicioMillis <= 0 || fimMillis <= inicioMillis) {
            throw new IllegalArgumentException("O fim do evento deve ser após o início");
        }
        this.inicioMillis = inicioMillis;
        this.fimMillis = fimMillis;
    }

    public void definirTextoData(String dataHorario) { this.dataHorario = dataHorario; }

    public long getInicioMillis() { return inicioMillis; }
    public long getFimMillis() { return fimMillis; }
    public boolean estaEncerrado() { return fimMillis > 0 && System.currentTimeMillis() >= fimMillis; }

    public long getId() { return id; }
    public String getTitulo() { return titulo; }
    public String getEsporte() { return esporte; }
    public String getLocal() { return local; }
    public String getDataHorario() { return dataHorario; }
    public int getParticipantes() { return participantes; }
    public int getCapacidade() { return capacidade; }
    public String getDescricao() { return descricao; }
    public String getOrganizador() { return organizador; }
    public Endereco getEndereco() { return endereco; }
    public String getFotoUri() { return fotoUri; }
    public int getVagasDisponiveis() { return Math.max(0, capacidade - participantes); }

    // Somente no repositório local; futuramente, isso será feito pela API.
    public void adicionarParticipante() {
        if (participantes < capacidade) participantes++;
    }

    public void removerParticipante() {
        if (participantes > 0) participantes--;
    }
}
