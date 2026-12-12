package com.busca_facil.backend.usuario;

import io.swagger.v3.oas.annotations.media.Schema;

// DTO de saída. Repare: NÃO tem a senha nem o hash. Eles nunca saem da API.
// O perfil sai para o front saber o que mostrar (botões de edição só para EMPRESA).
@Schema(description = "Usuário cadastrado")
public record UsuarioResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Victor Hugo") String nome,
        @Schema(example = "victor@email.com") String email,
        @Schema(description = "Tipo de conta: só EMPRESA cadastra, altera e remove dados", example = "EMPRESA")
        Perfil perfil) {

    public static UsuarioResponse de(Usuario usuario) {
        return new UsuarioResponse(usuario.getId(), usuario.getNome(), usuario.getEmail(), usuario.getPerfil());
    }
}
