package com.busca_facil.backend.auth;

import io.swagger.v3.oas.annotations.media.Schema;

import com.busca_facil.backend.usuario.UsuarioResponse;

// Resposta do login. O cliente guarda o "token" e o envia nas próximas requisições, no cabeçalho
//   Authorization: Bearer <token>
@Schema(description = "Token de acesso devolvido no login")
public record TokenResponse(
        @Schema(description = "O JWT. Envie no cabeçalho Authorization: Bearer <token>",
                example = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ2aWN0b3JAZW1haWwuY29tIn0.assinatura")
        String token,
        @Schema(description = "Tipo do token", example = "Bearer")
        String tipo,
        @Schema(description = "Em quantos segundos o token expira", example = "7200")
        long expiraEmSegundos,
        UsuarioResponse usuario) {
}
