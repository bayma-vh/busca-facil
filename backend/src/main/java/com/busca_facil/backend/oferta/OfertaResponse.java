package com.busca_facil.backend.oferta;

import java.math.BigDecimal;
import java.time.LocalDateTime;

// Achata (flatten) o relacionamento: em vez de devolver os objetos Produto e Loja inteiros,
// devolve só o que a tela precisa. Assim o JSON fica simples e não expõe entidades.
public record OfertaResponse(
        Long id,
        Long produtoId,
        String produtoNome,
        Long lojaId,
        String lojaNome,
        String lojaSite,
        BigDecimal preco,
        LocalDateTime dataColeta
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
