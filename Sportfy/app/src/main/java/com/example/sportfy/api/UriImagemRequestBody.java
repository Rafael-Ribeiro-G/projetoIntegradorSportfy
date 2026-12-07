package com.example.sportfy.api;

import android.content.ContentResolver;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.database.Cursor;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import java.io.IOException;
import java.io.InputStream;

import okhttp3.MediaType;
import okhttp3.RequestBody;
import okio.BufferedSink;

/**
 * Envia a imagem escolhida pelo Android OpenDocument como stream: não carrega
 * todo o arquivo na memória e limita o tamanho a 5 MiB.
 */
public final class UriImagemRequestBody extends RequestBody {
    public static final long LIMITE_BYTES = 5L * 1024 * 1024;
    private final ContentResolver resolver;
    private final Uri uri;
    private final MediaType tipo;
    private final long tamanho;

    public UriImagemRequestBody(ContentResolver resolver, Uri uri) {
        this.resolver = resolver;
        this.uri = uri;
        String mime = resolver.getType(uri);
        if ("image/jpg".equals(mime)) mime = "image/jpeg";
        if (!("image/jpeg".equals(mime) || "image/png".equals(mime)
                || "image/webp".equals(mime))) {
            throw new IllegalArgumentException("Escolha uma foto JPG, PNG ou WEBP.");
        }
        this.tipo = MediaType.parse(mime);
        this.tamanho = descobrirTamanho(resolver, uri);
        if (tamanho > LIMITE_BYTES) {
            throw new IllegalArgumentException("A foto deve ter no máximo 5 MB.");
        }
    }

    private static long descobrirTamanho(ContentResolver r, Uri uri) {
        try (Cursor c = r.query(uri, new String[]{OpenableColumns.SIZE}, null, null, null)) {
            if (c != null && c.moveToFirst() && !c.isNull(0)) return c.getLong(0);
        } catch (Exception ignored) {
            // Alguns provedores não informam tamanho; verificamos durante o envio.
        }
        return -1L;
    }

    @Nullable @Override public MediaType contentType() { return tipo; }
    @Override public long contentLength() { return tamanho; }

    @Override public void writeTo(@NonNull BufferedSink destino) throws IOException {
        try (InputStream origem = resolver.openInputStream(uri)) {
            if (origem == null) throw new IOException("Não foi possível abrir a foto selecionada.");
            byte[] buffer = new byte[8192];
            long total = 0;
            int lidos;
            while ((lidos = origem.read(buffer)) != -1) {
                total += lidos;
                if (total > LIMITE_BYTES) throw new IOException("Foto maior que 5 MB.");
                destino.write(buffer, 0, lidos);
            }
        }
    }
}
