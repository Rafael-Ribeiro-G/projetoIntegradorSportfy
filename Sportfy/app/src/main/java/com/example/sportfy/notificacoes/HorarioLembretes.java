package com.example.sportfy.notificacoes;

import java.util.Calendar;
import java.util.TimeZone;

/** Horario do aviso "no dia": 09:00 no dia do evento, antes do inicio. */
public final class HorarioLembretes {
    private HorarioLembretes() { }

    public static long horarioDoDia(long inicioMillis, boolean eventoDaApi) {
        Calendar calendario = Calendar.getInstance(eventoDaApi
                ? TimeZone.getTimeZone("America/Sao_Paulo") : TimeZone.getDefault());
        calendario.setTimeInMillis(inicioMillis);
        calendario.set(Calendar.HOUR_OF_DAY, 9);
        calendario.set(Calendar.MINUTE, 0);
        calendario.set(Calendar.SECOND, 0);
        calendario.set(Calendar.MILLISECOND, 0);
        long nove = calendario.getTimeInMillis();
        if (nove < inicioMillis) return nove;

        // Se o evento comeca antes das 9h, avisar no mesmo dia 1h antes.
        // Para eventos perto da meia-noite, nao programar no dia anterior.
        calendario.set(Calendar.HOUR_OF_DAY, 0);
        long meiaNoite = calendario.getTimeInMillis();
        return Math.max(meiaNoite, inicioMillis - 60L * 60L * 1000L);
    }
}
