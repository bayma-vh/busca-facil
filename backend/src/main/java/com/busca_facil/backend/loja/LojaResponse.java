package com.busca_facil.backend.loja;

import io.swagger.v3.oas.annotations.media.Schema;

// DTO de saída: o que a API devolve sobre uma loja (nunca a entidade direto).
@Schema(description = "Loja cadastrada")
public record LojaResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "KaBuM") String nome,
        @Schema(example = "https://www.kabum.com.br") String site) {

    public static LojaResponse de(Loja loja) {
        return new LojaResponse(loja.getId(), loja.getNome(), loja.getSite());
    }
}
