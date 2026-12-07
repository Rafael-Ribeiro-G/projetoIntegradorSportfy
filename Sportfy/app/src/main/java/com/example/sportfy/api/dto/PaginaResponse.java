package com.example.sportfy.api.dto;
import java.util.List;
public class PaginaResponse<T> {
    public List<T> conteudo;
    public Integer pagina;
    public Integer tamanho;
    public Long totalElementos;
    public Integer totalPaginas;
    public Boolean ultima;
}
