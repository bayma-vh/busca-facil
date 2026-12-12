package com.busca_facil.backend.auth;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import com.busca_facil.backend.usuario.Perfil;

@Schema(description = "Dados para criar uma conta")
public record CadastroRequest(

        @Schema(description = "Nome de exibição", example = "Victor Hugo")
        @NotBlank(message = "é obrigatório")
        @Size(max = 100, message = "deve ter no máximo 100 caracteres")
        String nome,

        // @Email: confere o formato (tem "@", domínio...). Não confere se o e-mail existe.
        @Schema(description = "E-mail, usado para entrar", example = "victor@email.com")
        @NotBlank(message = "é obrigatório")
        @Email(message = "deve ser um e-mail válido")
        @Size(max = 150, message = "deve ter no máximo 150 caracteres")
        String email,

        // Mínimo de 8 caracteres. Máximo de 72 porque o BCrypt só considera os primeiros 72 bytes.
        @Schema(description = "Senha (8 a 72 caracteres)", example = "senhaSegura123")
        @NotBlank(message = "é obrigatória")
        @Size(min = 8, max = 72, message = "deve ter entre 8 e 72 caracteres")
        String senha,

        // Opcional: sem ele, a conta nasce CLIENTE. Um valor fora do enum (ex.: "ADMIN") é
        // recusado pelo Jackson ao ler o JSON, e a API responde 400.
        @Schema(description = "Tipo de conta (opcional, padrão CLIENTE)", example = "EMPRESA")
        Perfil perfil
) {
}