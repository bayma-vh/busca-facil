package com.busca_facil.backend.produto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// DTO de ENTRADA: só os campos que o cliente pode enviar (sem id).
// record = classe imutável e enxuta; o Java gera construtor, getters, equals e toString.
// As anotações de Bean Validation são checadas quando o controller usa @Valid.
// @Schema: descrição e exemplo de cada campo no Swagger. O "Try it out" já vem preenchido com o example.
@Schema(description = "Dados para criar ou atualizar um produto")
public record ProdutoRequest(

        @Schema(description = "Nome do produto", example = "Notebook Lenovo IdeaPad 3")
        @NotBlank(message = "é obrigatório")
        @Size(max = 150, message = "deve ter no máximo 150 caracteres")
        String nome,

        @Schema(description = "Descrição livre (opcional)", example = "15,6 polegadas, 8 GB de RAM, SSD de 256 GB")
        @Size(max = 1000, message = "deve ter no máximo 1000 caracteres")
        String descricao,

        @Schema(description = "Categoria (opcional)", example = "Informática")
        @Size(max = 80, message = "deve ter no máximo 80 caracteres")
        String categoria
) {

    // Converte o DTO na entidade que o service entende.
    public Produto paraEntidade() {
        Produto produto = new Produto();
        produto.setNome(nome);
        produto.setDescricao(descricao);
        produto.setCategoria(categoria);
        return produto;
    }
}
