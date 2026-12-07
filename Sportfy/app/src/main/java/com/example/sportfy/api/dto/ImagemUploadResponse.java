package com.example.sportfy.api.dto;

/** POST /api/uploads/imagens devolve uma URL reutilizável em imagemUrl/fotoUrl. */
public class ImagemUploadResponse {
    public String url;
    public String nome;
    public String tipo;
    public long tamanhoBytes;
}
