package com.busca_facil.backend.loja;

// DTO de saída: o que a API devolve sobre uma loja (nunca a entidade direto).
public record LojaResponse(Long id, String nome, String site) {

    public static LojaResponse de(Loja loja) {
        return new LojaResponse(loja.getId(), loja.getNome(), loja.getSite());
    }
}
