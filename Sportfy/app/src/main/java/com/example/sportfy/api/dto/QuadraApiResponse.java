package com.example.sportfy.api.dto;

/** GET /api/quadras: esporte/local podem vir aninhados. */
public class QuadraApiResponse {
    public String id;
    public String nome;
    public EsporteResponse esporte;
    public LocalResponse local;
    public java.math.BigDecimal precoHora;
}
