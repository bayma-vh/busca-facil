package com.busca_facil.backend.oferta;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;

// O cliente manda só os IDs de produto e loja, não os objetos inteiros.
@Schema(description = "Preço observado de um produto numa loja")
public record OfertaRequest(

        @Schema(description = "Id do produto", example = "1")
        @NotNull(message = "é obrigatório")
        Long produtoId,

        @Schema(description = "Id da loja", example = "1")
        @NotNull(message = "é obrigatório")
        Long lojaId,

        @Schema(description = "Preço em reais, com até 2 casas decimais", example = "3499.90")
        @NotNull(message = "é obrigatório")
        @Positive(message = "deve ser maior que zero")
        @Digits(integer = 8, fraction = 2, message = "deve ter até 8 dígitos e 2 casas decimais")
        BigDecimal preco,

        // Opcional. Útil para cadastrar preços antigos e montar um histórico.
        // Formato no JSON: "2026-11-20T14:30:00".
        @Schema(description = "Quando o preço foi visto (opcional; sem ela, vale o momento do registro)",
                example = "2026-11-20T14:30:00")
        @PastOrPresent(message = "não pode estar no futuro")
        LocalDateTime dataColeta
) {
}
