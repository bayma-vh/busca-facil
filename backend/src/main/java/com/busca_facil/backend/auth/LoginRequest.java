package com.busca_facil.backend.auth;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;

@Schema(description = "Credenciais para entrar")
public record LoginRequest(

        @Schema(example = "victor@email.com")
        @NotBlank(message = "é obrigatório")
        String email,

        @Schema(example = "senhaSegura123")
        @NotBlank(message = "é obrigatória")
        String senha
) {
}
