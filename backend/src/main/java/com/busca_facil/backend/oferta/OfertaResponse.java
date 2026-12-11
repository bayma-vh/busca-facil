package com.busca_facil.backend.oferta;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import io.swagger.v3.oas.annotations.media.Schema;

// Achata (flatten) o relacionamento: em vez de devolver os objetos Produto e Loja inteiros,
// devolve só o que a tela precisa. Assim o JSON fica simples e não expõe entidades.
@Schema(description = "Preço registrado, já com os nomes do produto e da loja")
public record OfertaResponse(
        @Schema(example = "10") Long id,
        @Schema(example = "1") Long produtoId,
        @Schema(example = "Notebook Lenovo IdeaPad 3") String produtoNome,
        @Schema(example = "1") Long lojaId,
        @Schema(example = "KaBuM") String lojaNome,
        @Schema(example = "https://www.kabum.com.br") String lojaSite,
        @Schema(example = "3499.90") BigDecimal preco,
        @Schema(example = "2026-11-20T14:30:00") LocalDateTime dataColeta
) {

    public static OfertaResponse de(Oferta oferta) {
        return new OfertaResponse(
                oferta.getId(),
                oferta.getProduto().getId(),
                oferta.getProduto().getNome(),
                oferta.getLoja().getId(),
                oferta.getLoja().getNome(),
                oferta.getLoja().getSite(),
                oferta.getPreco(),
                oferta.getDataColeta());
    }
}
