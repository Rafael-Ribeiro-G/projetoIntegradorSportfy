package com.example.sportfy.api;

import com.example.sportfy.api.dto.PartidaResponse;
import com.example.sportfy.models.Evento;
import java.text.ParseException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/** Preserva o Model antigo do Android, convertendo DTO da API apenas na interface. */
public final class PartidaMapper {
    private static final TimeZone BRASILIA = TimeZone.getTimeZone("America/Sao_Paulo");
    private PartidaMapper() { }

    public static Evento converter(PartidaResponse p) {
        String esporte = p.esporte != null ? texto(p.esporte.nome, "Esporte") : "Esporte";
        String local = p.local != null ? texto(p.local.nome, "Local não informado") : "Local não informado";
        String titulo = texto(p.titulo, "Encontro de " + esporte);
        String descricao = texto(p.descricao, "Venha praticar e conhecer novas pessoas!");
        String organizador = p.criador != null ? texto(p.criador.nome, "Organizador") : "Organizador";
        int total = p.participantesConfirmados == null ? 0 : (int) Math.min(Integer.MAX_VALUE, p.participantesConfirmados);
        Evento e = Evento.daApi(p.id, titulo, esporte, local, formatar(p.dataHoraInicio, p.dataHoraFim),
                total, p.maxJogadores, descricao, organizador, p.imagemUrl);
        long inicio = parseMillis(p.dataHoraInicio);
        long fim = parseMillis(p.dataHoraFim);
        if (inicio > 0 && fim > inicio) e.definirHorario(inicio, fim);
        return e;
    }

    private static String texto(String valor, String alternativa) {
        return valor == null || valor.trim().isEmpty() ? alternativa : valor.trim();
    }

    public static String formatar(String inicioTexto, String fimTexto) {
        long inicio = parseMillis(inicioTexto);
        long fim = parseMillis(fimTexto);
        if (inicio < 0) return "Horário não informado";
        SimpleDateFormat data = new SimpleDateFormat("EEE, dd/MM • HH:mm", new Locale("pt", "BR"));
        SimpleDateFormat hora = new SimpleDateFormat("HH:mm", new Locale("pt", "BR"));
        data.setTimeZone(BRASILIA);
        hora.setTimeZone(BRASILIA);
        return data.format(new Date(inicio)) + (fim > inicio ? "–" + hora.format(new Date(fim)) : "");
    }

    /** API documentada: ISO sem offset, interpretada no fuso de Brasília. */
    public static long parseMillis(String texto) {
        if (texto == null || texto.length() < 19) return -1L;
        SimpleDateFormat parse = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.ROOT);
        parse.setLenient(false);
        parse.setTimeZone(BRASILIA);
        try { return parse.parse(texto.substring(0, 19)).getTime(); }
        catch (ParseException e) { return -1L; }
    }
}
