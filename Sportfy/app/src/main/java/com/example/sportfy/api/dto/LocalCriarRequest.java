package com.example.sportfy.api.dto;

public class LocalCriarRequest {
    public String nome;
    public String endereco;
    public Double latitude;
    public Double longitude;
    public String tipo;
    public Boolean publico;

    public LocalCriarRequest(String nome, String endereco, String tipo, boolean publico) {
        this(nome, endereco, tipo, publico, null, null);
    }

    public LocalCriarRequest(String nome, String endereco, String tipo, boolean publico,
                             Double latitude, Double longitude) {
        this.nome = nome;
        this.endereco = endereco;
        this.latitude = latitude;
        this.longitude = longitude;
        this.tipo = tipo;
        this.publico = publico;
    }
}
