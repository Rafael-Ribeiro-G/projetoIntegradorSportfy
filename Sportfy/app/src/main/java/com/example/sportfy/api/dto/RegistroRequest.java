package com.example.sportfy.api.dto;

/** Apenas os três campos obrigatórios. Username não existe no contrato atual do backend. */
public class RegistroRequest {
    public final String nome;
    public final String email;
    public final String senha;
    public RegistroRequest(String nome, String email, String senha) {
        this.nome = nome; this.email = email; this.senha = senha;
    }
}
