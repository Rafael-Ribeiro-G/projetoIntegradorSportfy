package com.example.sportfy.api.dto;

/** Identificadores em UUID texto; somente esporteId e numerico. */
public class EventoCriarRequest {
    public String localId;
    public String quadraId;
    public Integer esporteId;
    public String titulo;
    public String descricao;
    public String imagemUrl;
    public String dataHoraInicio;
    public String dataHoraFim;
    public Integer maxJogadores;
}
