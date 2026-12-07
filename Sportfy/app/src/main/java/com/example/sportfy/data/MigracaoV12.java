package com.example.sportfy.data;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * V12: descarta apenas as preferencias das antigas contas de demonstracao.
 * Nunca toca na sessao real JWT, fotos de galeria ou dados do PostgreSQL.
 */
public final class MigracaoV12 {
    private static final String CONTROLE = "sportfy_migracao_v12";
    private static final String MARCADOR = "demo_removida";

    private MigracaoV12() { }

    public static void executar(Context contexto) {
        Context app = contexto.getApplicationContext();
        SharedPreferences controle = app.getSharedPreferences(CONTROLE, Context.MODE_PRIVATE);
        if (controle.getBoolean(MARCADOR, false)) return;
        boolean authOk = app.getSharedPreferences("sportfy_auth_local_v8", Context.MODE_PRIVATE)
                .edit().clear().commit();
        boolean perfilOk = app.getSharedPreferences("sportfy_perfil_local_v7", Context.MODE_PRIVATE)
                .edit().clear().commit();
        if (authOk && perfilOk) controle.edit().putBoolean(MARCADOR, true).apply();
    }
}
