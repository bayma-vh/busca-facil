package com.busca_facil.backend.loja;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// DTO de entrada (POST/PUT /lojas). O @Valid do controller aplica estas validações.
@Schema(description = "Dados para criar ou atualizar uma loja")
public record LojaRequest(

        @Schema(description = "Nome da loja (único)", example = "KaBuM")
        @NotBlank(message = "é obrigatório")
        @Size(max = 100, message = "deve ter no máximo 100 caracteres")
        String nome,

        // @Pattern: o texto precisa casar com a expressão regular (regex).
        // ^https?://  = começa com "http://" ou "https://" (o "s?" torna o s opcional).
        // \\S+$       = depois disso, um ou mais caracteres que não são espaço, até o fim.
        // Campo vazio (null) passa: o site é opcional.
        @Schema(description = "Endereço do site (opcional), começando com http:// ou https://", example = "https://www.kabum.com.br")
        @Size(max = 255, message = "deve ter no máximo 255 caracteres")
        @Pattern(regexp = "^https?://\\S+$", message = "deve começar com http:// ou https://")
        String site
) {

    public Loja paraEntidade() {
        Loja loja = new Loja();
        loja.setNome(nome);
        loja.setSite(site);
        return loja;
    }
}
