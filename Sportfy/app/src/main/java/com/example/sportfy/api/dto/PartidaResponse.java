package com.example.sportfy.api.dto;

/** Campos retornados pela API: nao pressupor vagasRestantes ou quadra presentes. */
public class PartidaResponse {
    public String id;                    // UUID
    public String titulo;
    public String descricao;
    public String imagemUrl;
    public EsporteResponse esporte;
    public LocalResponse local;
    public QuadraResumo quadra;
    public UsuarioResumo criador;
    public String dataHoraInicio;
    public String dataHoraFim;
    public Long duracaoMinutos;
    public Integer maxJogadores;
    public Long participantesConfirmados;
    public Long vagasRestantes;
    public String situacao;
    public Boolean usuarioParticipa;
}
