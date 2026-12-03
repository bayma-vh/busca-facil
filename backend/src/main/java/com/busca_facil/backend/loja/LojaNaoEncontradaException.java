package com.busca_facil.backend.loja;

import com.busca_facil.backend.erro.RecursoNaoEncontradoException;

// "Não existe loja com esse id". Por herdar de RecursoNaoEncontradoException, vira 404.
public class LojaNaoEncontradaException extends RecursoNaoEncontradoException {

    public LojaNaoEncontradaException(Long id) {
        super("Loja não encontrada: id " + id);
    }
}
