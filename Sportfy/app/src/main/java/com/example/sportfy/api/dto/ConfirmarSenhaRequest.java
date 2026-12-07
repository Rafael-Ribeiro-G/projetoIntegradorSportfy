package com.example.sportfy.api.dto;

/** A API exige a senha atual para exclusao da conta real. */
public final class ConfirmarSenhaRequest {
    public final String senha;

    public ConfirmarSenhaRequest(String senha) {
        this.senha = senha;
    }
}
