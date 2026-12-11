package com.busca_facil.backend.produto;

import io.swagger.v3.oas.annotations.media.Schema;

// DTO de SAÍDA: o formato do JSON devolvido pela API.
// Separado da entidade para que mudanças no banco não alterem o "contrato" da API.
@Schema(description = "Produto cadastrado")
public record ProdutoResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Notebook Lenovo IdeaPad 3") String nome,
        @Schema(example = "15,6 polegadas, 8 GB de RAM, SSD de 256 GB") String descricao,
        @Schema(example = "Informática") String categoria) {

    public static ProdutoResponse de(Produto produto) {
        return new ProdutoResponse(
                produto.getId(),
                produto.getNome(),
                produto.getDescricao(),
                produto.getCategoria());
    }
}
