package com.busca_facil.backend.oferta;

import com.busca_facil.backend.erro.RecursoNaoEncontradoException;

// "Não existe oferta com esse id". Por herdar de RecursoNaoEncontradoException, vira 404.
public class OfertaNaoEncontradaException extends RecursoNaoEncontradoException {

    public OfertaNaoEncontradaException(Long id) {
        super("Oferta não encontrada: id " + id);
    }
}
