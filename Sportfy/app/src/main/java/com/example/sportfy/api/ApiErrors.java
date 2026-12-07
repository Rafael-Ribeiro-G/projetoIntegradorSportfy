package com.example.sportfy.api;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import retrofit2.Response;

/** Exibe mensagem útil da API, sem exibir senha ou dados de autenticação. */
public final class ApiErrors {
    private ApiErrors() { }
    public static String mensagem(Response<?> response) {
        int status = response.code();
        try {
            if (response.errorBody() != null) {
                JsonObject obj = new JsonParser().parse(response.errorBody().string()).getAsJsonObject();
                if (obj.has("mensagem") && !obj.get("mensagem").isJsonNull()) {
                    String msg = obj.get("mensagem").getAsString();
                    if (msg != null && !msg.trim().isEmpty()) return msg;
                }
            }
        } catch (Exception ignored) { }
        if (status == 401) return "E-mail ou senha inválidos, ou sessão expirada.";
        if (status == 409) return "E-mail já cadastrado ou conflito na operação.";
        if (status == 429) return "Muitas tentativas. Aguarde 15 minutos e tente novamente.";
        if (status >= 500) return "Servidor indisponível (HTTP " + status + ").";
        return "Não foi possível concluir (HTTP " + status + ").";
    }
}
