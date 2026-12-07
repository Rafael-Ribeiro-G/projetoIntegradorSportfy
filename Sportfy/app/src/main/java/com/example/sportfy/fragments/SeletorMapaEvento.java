package com.example.sportfy.fragments;

import android.content.Context;
import android.content.DialogInterface;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.text.InputType;
import android.view.ViewGroup;
import android.view.Window;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import android.webkit.WebChromeClient;
import android.webkit.WebView;
import android.webkit.WebViewClient;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.example.sportfy.api.LocalizacaoEnderecoService;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import org.json.JSONArray;

import java.util.Locale;

/**
 * Seletor de posicao do evento no estilo escuro do Sportfy.
 * Substitui diretamente o SeletorMapaEvento.java da V12.3.
 * Nao consulta o GPS do usuario; o organizador escolhe o ponto do evento.
 */
public final class SeletorMapaEvento {
    private SeletorMapaEvento() { }

    private static final int FUNDO = Color.rgb(13, 20, 30);
    private static final int CARTAO = Color.rgb(27, 38, 50);
    private static final int VERDE = Color.rgb(57, 215, 119);
    private static final int TEXTO = Color.WHITE;
    private static final int SUAVE = Color.rgb(174, 187, 194);
    private static final int BORDA = Color.rgb(57, 85, 75);

    public interface Selecionou {
        void usar(LocalizacaoEnderecoService.Coordenadas ponto);
    }

    private static int dp(Context contexto, int valor) {
        return (int) (valor * contexto.getResources().getDisplayMetrics().density + 0.5f);
    }

    private static GradientDrawable fundo(Context c, int cor, int raioDp, int bordaCor) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(cor);
        drawable.setCornerRadius(dp(c, raioDp));
        if (bordaCor != Color.TRANSPARENT) {
            drawable.setStroke(dp(c, 1), bordaCor);
        }
        return drawable;
    }

    private static TextView texto(Context c, String valor, int sp, int cor) {
        TextView t = new TextView(c);
        t.setText(valor);
        t.setTextSize(sp);
        t.setTextColor(cor);
        return t;
    }

    private static EditText campo(Context contexto, String dica) {
        EditText campo = new EditText(contexto);
        campo.setSingleLine(true);
        campo.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_FLAG_DECIMAL
                | InputType.TYPE_NUMBER_FLAG_SIGNED);
        campo.setTextSize(14);
        campo.setTextColor(TEXTO);
        campo.setHint(dica);
        campo.setHintTextColor(SUAVE);
        campo.setSelectAllOnFocus(true);
        campo.setBackground(fundo(contexto, CARTAO, 12, BORDA));
        campo.setPadding(dp(contexto, 12), dp(contexto, 10),
                dp(contexto, 12), dp(contexto, 10));
        return campo;
    }

    public static void abrir(Context contexto,
                             @Nullable LocalizacaoEnderecoService.Coordenadas inicial,
                             Selecionou callback,
                             Runnable aoCancelar) {
        double latitudeInicial = inicial == null ? -14.235 : inicial.latitude;
        double longitudeInicial = inicial == null ? -51.9253 : inicial.longitude;
        int zoom = inicial == null ? 4 : 16;

        LinearLayout conteudo = new LinearLayout(contexto);
        conteudo.setOrientation(LinearLayout.VERTICAL);
        conteudo.setPadding(dp(contexto, 18), dp(contexto, 20),
                dp(contexto, 18), dp(contexto, 12));
        conteudo.setBackgroundColor(FUNDO);

        TextView titulo = texto(contexto, "📍  Local do evento", 20, TEXTO);
        titulo.setTypeface(null, android.graphics.Typeface.BOLD);
        conteudo.addView(titulo);

        TextView descricao = texto(contexto,
                "Arraste o mapa para posicionar o marcador onde a atividade vai acontecer.",
                13, SUAVE);
        descricao.setPadding(0, dp(contexto, 8), 0, dp(contexto, 14));
        conteudo.addView(descricao);

        WebView mapa = new WebView(contexto);
        mapa.setBackgroundColor(CARTAO);
        mapa.setBackground(fundo(contexto, CARTAO, 14, Color.TRANSPARENT));
        mapa.setClipToOutline(true);
        mapa.getSettings().setJavaScriptEnabled(true);
        mapa.getSettings().setDomStorageEnabled(false);
        mapa.setWebChromeClient(new WebChromeClient());
        mapa.setWebViewClient(new WebViewClient());
        // HTML local; sem addJavascriptInterface e sem GPS do aparelho.
        mapa.loadDataWithBaseURL("https://appassets.androidplatform.net/",
                html(latitudeInicial, longitudeInicial, zoom),
                "text/html", "UTF-8", null);
        conteudo.addView(mapa, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(contexto, 260)));

        TextView alternativa = texto(contexto,
                "OU INFORME AS COORDENADAS", 11, VERDE);
        alternativa.setTypeface(null, android.graphics.Typeface.BOLD);
        alternativa.setPadding(0, dp(contexto, 18), 0, dp(contexto, 10));
        conteudo.addView(alternativa);

        LinearLayout linha = new LinearLayout(contexto);
        linha.setOrientation(LinearLayout.HORIZONTAL);

        LinearLayout colunaLatitude = new LinearLayout(contexto);
        colunaLatitude.setOrientation(LinearLayout.VERTICAL);
        TextView lblLatitude = texto(contexto, "Latitude", 12, TEXTO);
        lblLatitude.setPadding(0, 0, 0, dp(contexto, 5));
        colunaLatitude.addView(lblLatitude);
        EditText latitude = campo(contexto, "Ex.: -23.70");
        colunaLatitude.addView(latitude, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(contexto, 48)));

        LinearLayout colunaLongitude = new LinearLayout(contexto);
        colunaLongitude.setOrientation(LinearLayout.VERTICAL);
        TextView lblLongitude = texto(contexto, "Longitude", 12, TEXTO);
        lblLongitude.setPadding(0, 0, 0, dp(contexto, 5));
        colunaLongitude.addView(lblLongitude);
        EditText longitude = campo(contexto, "Ex.: -46.57");
        colunaLongitude.addView(longitude, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(contexto, 48)));

        LinearLayout.LayoutParams esquerda = new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1);
        esquerda.rightMargin = dp(contexto, 10);
        linha.addView(colunaLatitude, esquerda);
        linha.addView(colunaLongitude, new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1));
        conteudo.addView(linha);

        TextView dica = texto(contexto,
                "Se preencher os dois campos, eles terão prioridade sobre o mapa.",
                11, SUAVE);
        dica.setPadding(0, dp(contexto, 10), 0, dp(contexto, 4));
        conteudo.addView(dica);

        ScrollView rolagem = new ScrollView(contexto);
        rolagem.setFillViewport(false);
        rolagem.setVerticalScrollBarEnabled(false);
        rolagem.setBackgroundColor(FUNDO);
        rolagem.addView(conteudo);
        int alturaTela = contexto.getResources().getDisplayMetrics().heightPixels;
        int alturaConteudo = Math.min(dp(contexto, 575), (int) (alturaTela * 0.72f));
        rolagem.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, alturaConteudo));

        final boolean[] confirmou = {false};
        AlertDialog dialogo = new MaterialAlertDialogBuilder(contexto)
                .setView(rolagem)
                .setNegativeButton("Cancelar", (d, which) -> { })
                .setPositiveButton("Confirmar ponto", (d, which) -> { })
                .create();

        dialogo.setOnDismissListener(d -> {
            mapa.stopLoading();
            mapa.destroy();
            if (!confirmou[0] && aoCancelar != null) aoCancelar.run();
        });
        dialogo.show();

        Window janela = dialogo.getWindow();
        if (janela != null) {
            janela.setBackgroundDrawable(fundo(contexto, FUNDO, 20, BORDA));
            int largura = (int) (contexto.getResources().getDisplayMetrics().widthPixels * 0.94f);
            janela.setLayout(largura, ViewGroup.LayoutParams.WRAP_CONTENT);
        }
        dialogo.getButton(DialogInterface.BUTTON_POSITIVE).setTextColor(VERDE);
        dialogo.getButton(DialogInterface.BUTTON_NEGATIVE).setTextColor(SUAVE);
        dialogo.getButton(DialogInterface.BUTTON_POSITIVE).setAllCaps(false);
        dialogo.getButton(DialogInterface.BUTTON_NEGATIVE).setAllCaps(false);
        latitude.clearFocus();
        longitude.clearFocus();

        dialogo.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
            String latTxt = latitude.getText().toString().trim().replace(',', '.');
            String lonTxt = longitude.getText().toString().trim().replace(',', '.');
            if (!latTxt.isEmpty() || !lonTxt.isEmpty()) {
                if (latTxt.isEmpty() || lonTxt.isEmpty()) {
                    Toast.makeText(contexto, "Preencha latitude e longitude juntas.",
                            Toast.LENGTH_LONG).show();
                    return;
                }
                try {
                    LocalizacaoEnderecoService.Coordenadas ponto = verificar(
                            Double.parseDouble(latTxt), Double.parseDouble(lonTxt));
                    confirmou[0] = true;
                    dialogo.dismiss();
                    callback.usar(ponto);
                } catch (IllegalArgumentException ex) {
                    Toast.makeText(contexto, "Coordenadas inválidas ou fora do Brasil.",
                            Toast.LENGTH_LONG).show();
                }
                return;
            }

            mapa.evaluateJavascript("(window.sportfyPosicao ? window.sportfyPosicao() : '')",
                    resultado -> {
                        try {
                            String texto = new JSONArray("[" + resultado + "]").getString(0);
                            String[] partes = texto.split(",");
                            if (partes.length != 2) throw new IllegalArgumentException();
                            LocalizacaoEnderecoService.Coordenadas ponto = verificar(
                                    Double.parseDouble(partes[0]), Double.parseDouble(partes[1]));
                            confirmou[0] = true;
                            dialogo.dismiss();
                            callback.usar(ponto);
                        } catch (Exception ex) {
                            Toast.makeText(contexto,
                                    "Mapa indisponível. Digite latitude e longitude para confirmar.",
                                    Toast.LENGTH_LONG).show();
                        }
                    });
        });
    }

    private static LocalizacaoEnderecoService.Coordenadas verificar(double latitude, double longitude) {
        if (!Double.isFinite(latitude) || !Double.isFinite(longitude)
                || latitude < -34 || latitude > 6 || longitude < -75 || longitude > -32) {
            throw new IllegalArgumentException("Ponto fora do Brasil");
        }
        return new LocalizacaoEnderecoService.Coordenadas(latitude, longitude);
    }

    private static String html(double latitude, double longitude, int zoom) {
        String lat = String.format(Locale.US, "%.7f", latitude);
        String lon = String.format(Locale.US, "%.7f", longitude);
        return "<!doctype html><html><head><meta name='viewport' content='width=device-width,initial-scale=1'>"
                + "<link rel='stylesheet' href='https://unpkg.com/leaflet@1.9.4/dist/leaflet.css'>"
                + "<style>html,body,#map{width:100%;height:100%;margin:0;padding:0;background:#1b2632}"
                + ".alvo{"
                + "position:absolute;"
                + "z-index:9999;"
                + "top:50%;"
                + "left:50%;"
                + "width:34px;"
                + "height:38px;"
                + "transform:translate(-50%,-100%);"
                + "pointer-events:none;"
                + "filter:drop-shadow(0 3px 5px #0008);"
                + "}"

                + ".alvo::before{"
                + "content:'';"
                + "position:absolute;"
                + "top:3px;"
                + "left:4px;"
                + "width:26px;"
                + "height:26px;"
                + "background:#39d777;"
                + "border:2px solid #ffffff;"
                + "border-radius:50% 50% 50% 0;"
                + "transform:rotate(-45deg);"
                + "box-sizing:border-box;"
                + "}"

                + ".alvo::after{"
                + "content:'';"
                + "position:absolute;"
                + "top:11px;"
                + "left:12px;"
                + "width:10px;"
                + "height:10px;"
                + "background:#ffffff;"
                + "border-radius:50%;"
                + "}"
                + ".aviso{position:absolute;z-index:10000;top:12px;left:12px;right:12px;"
                + "background:#0d141eee;color:white;font:12px sans-serif;padding:10px;border-radius:9px}"
                + ".legenda{position:absolute;z-index:9999;bottom:17px;left:50%;transform:translateX(-50%);"
                + "background:#0d141ee0;color:white;font:12px sans-serif;padding:7px 10px;"
                + "border-radius:9px;white-space:nowrap;pointer-events:none}"
                + "</style></head><body><div id='map'></div><div class='alvo'></div>"
                + "<div class='legenda'>Arraste o mapa para ajustar o ponto</div>"
                + "<script src='https://unpkg.com/leaflet@1.9.4/dist/leaflet.js'></script>"
                + "<script>if(typeof L==='undefined'){document.body.innerHTML += "
                + "'<div class=aviso>Mapa não carregou. Digite as coordenadas abaixo.</div>';}"
                + "else {const m=L.map('map').setView([" + lat + "," + lon + "]," + zoom + ");"
                + "L.tileLayer('https://{s}.tile.openstreetmap.org/{z}/{x}/{y}.png',"
                + "{maxZoom:19,attribution:'&copy; OpenStreetMap'}).addTo(m);"
                + "window.sportfyPosicao=function(){const p=m.getCenter();"
                + "return p.lat.toFixed(7)+','+p.lng.toFixed(7)};"
                + "setTimeout(function(){m.invalidateSize()},400); }"
                + "</script></body></html>";
    }
}
