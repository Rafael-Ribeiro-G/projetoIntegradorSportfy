package com.example.sportfy.api.dto;

/** Jogador confirmado no evento, conforme a API do Sportfy. */
public class ParticipanteApiResponse {
    public String id; // UUID do usuario
    public String nome;
    public String fotoUrl; // pode ser null
    public Integer nivelHabilidade;
    public boolean criador;
}
