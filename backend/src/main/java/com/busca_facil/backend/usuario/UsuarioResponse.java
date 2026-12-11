package com.busca_facil.backend.usuario;

import io.swagger.v3.oas.annotations.media.Schema;

// DTO de saída. Repare: NÃO tem a senha nem o hash. Eles nunca saem da API.
@Schema(description = "Usuário cadastrado")
public record UsuarioResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Victor Hugo") String nome,
        @Schema(example = "victor@email.com") String email) {

    public static UsuarioResponse de(Usuario usuario) {
        return new UsuarioResponse(usuario.getId(), usuario.getNome(), usuario.getEmail());
    }
}
