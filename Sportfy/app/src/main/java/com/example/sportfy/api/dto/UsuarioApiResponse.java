package com.example.sportfy.api.dto;

import java.util.List;

public class UsuarioApiResponse {
    public String id; // UUID
    public String nome;
    public String email;
    public String telefone;
    public Integer nivelHabilidade;
    public String fotoUrl;
    public String bio;
    public List<EsporteResponse> esportesFavoritos;
    public String criadoEm;
}
