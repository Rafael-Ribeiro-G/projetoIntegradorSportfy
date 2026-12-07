package com.example.sportfy.api.dto;

import java.util.List;

/**
 * PUT /api/usuarios/me.
 * Importante: campos opcionais enviados como null podem limpar os dados no backend.
 * Preencher com os valores carregados pelo GET antes de atualizar.
 */
public class AtualizarPerfilRequest {
    public String nome;
    public String telefone;
    public Integer nivelHabilidade;
    public String fotoUrl;
    public String bio;
    public List<Integer> esportesFavoritosIds;
}
