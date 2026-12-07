package com.example.sportfy.api;

import com.example.sportfy.api.dto.*;
import java.util.List;
import retrofit2.Call;
import retrofit2.http.Body;
import retrofit2.http.GET;
import retrofit2.http.POST;
import retrofit2.http.Path;
import retrofit2.http.Query;
import retrofit2.http.DELETE;
import retrofit2.http.PUT;
import retrofit2.http.Multipart;
import retrofit2.http.Part;
import okhttp3.MultipartBody;

/** /api/eventos e /api/partidas apontam para o mesmo Controller do backend. */
public interface SportfyApi {
    @GET("api/esportes")
    Call<List<EsporteResponse>> listarEsportes();

    @GET("api/locais")
    Call<List<LocalResponse>> listarLocais();

    @GET("api/eventos")
    Call<PaginaResponse<PartidaResponse>> listarEventos(
            @Query("pagina") int pagina, @Query("tamanho") int tamanho);

    /** Busca e paginacao no servidor. Esportes sempre por ID retornado por /api/esportes. */
    @GET("api/eventos")
    Call<PaginaResponse<PartidaResponse>> buscarEventosFiltrados(
            @Query("texto") String texto,
            @Query("esporteId") Integer esporteId,
            @Query("tipoLocal") String tipoLocal,
            @Query("dataInicio") String dataInicio,
            @Query("dataFim") String dataFim,
            @Query("latitude") Double latitude,
            @Query("longitude") Double longitude,
            @Query("raioKm") Double raioKm,
            @Query("pagina") int pagina,
            @Query("tamanho") int tamanho);

    @GET("api/eventos/{id}")
    Call<PartidaResponse> buscarEvento(@Path("id") String uuid);

    @POST("api/auth/login")
    Call<TokenResponse> entrar(@Body LoginRequest login);

    @POST("api/auth/registro")
    Call<TokenResponse> registrar(@Body RegistroRequest registro);

    @GET("api/usuarios/me")
    Call<UsuarioApiResponse> meuPerfil();

    @PUT("api/usuarios/me")
    Call<UsuarioApiResponse> atualizarMeuPerfil(@Body AtualizarPerfilRequest request);

    @GET("api/usuarios/{id}")
    Call<UsuarioApiResponse> perfilPublico(@Path("id") String usuarioId);

    /** Exclusão permanente da conta autenticada, mediante senha atual. */
    @POST("api/usuarios/me/exclusao")
    Call<Void> excluirMinhaConta(@Body ConfirmarSenhaRequest confirmacao);

    @GET("api/usuarios/me/partidas")
    Call<MinhasPartidasResponse> minhasPartidas();

    @POST("api/eventos/{id}/participacao")
    Call<PartidaResponse> participar(@Path("id") String uuid);

    @DELETE("api/eventos/{id}/participacao")
    Call<PartidaResponse> sairDoEvento(@Path("id") String uuid);

    @GET("api/eventos/{id}/participantes")
    Call<List<ParticipanteApiResponse>> listarParticipantes(@Path("id") String uuid);

    @POST("api/eventos")
    Call<PartidaResponse> criarEvento(@Body EventoCriarRequest request);

    @PUT("api/eventos/{id}")
    Call<PartidaResponse> editarEvento(@Path("id") String uuid, @Body EventoCriarRequest request);

    @DELETE("api/eventos/{id}")
    Call<Void> cancelarEvento(@Path("id") String uuid);

    @POST("api/locais")
    Call<LocalResponse> criarLocal(@Body LocalCriarRequest request);

    @PUT("api/locais/{id}")
    Call<LocalResponse> atualizarLocal(@Path("id") String id, @Body LocalCriarRequest request);

    @GET("api/quadras")
    Call<List<QuadraApiResponse>> listarQuadras(@Query("localId") String localId);

    /** Upload autenticado para capa de eventos e fotos de perfil. */
    @Multipart
    @POST("api/uploads/imagens")
    Call<ImagemUploadResponse> enviarImagem(@Part MultipartBody.Part arquivo);
}

