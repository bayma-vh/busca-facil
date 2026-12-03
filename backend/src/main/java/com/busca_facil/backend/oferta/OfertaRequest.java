package com.busca_facil.backend.oferta;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;

// O cliente manda só os IDs de produto e loja, não os objetos inteiros.
public record OfertaRequest(

        @NotNull(message = "é obrigatório")
        Long produtoId,

        @NotNull(message = "é obrigatório")
        Long lojaId,

        @NotNull(message = "é obrigatório")
        @Positive(message = "deve ser maior que zero")
        @Digits(integer = 8, fraction = 2, message = "deve ter até 8 dígitos e 2 casas decimais")
        BigDecimal preco,

        // Opcional. Útil para cadastrar preços antigos e montar um histórico.
        // Formato no JSON: "2026-11-20T14:30:00".
        @PastOrPresent(message = "não pode estar no futuro")
        LocalDateTime dataColeta
) {
}
