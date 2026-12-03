package com.busca_facil.backend.produto;

import com.busca_facil.backend.erro.RecursoNaoEncontradoException;

// Exceção de negócio: "não existe produto com esse id".
// Herda de RecursoNaoEncontradoException, que o TratadorDeErros traduz para HTTP 404.
public class ProdutoNaoEncontradoException extends RecursoNaoEncontradoException {

    public ProdutoNaoEncontradoException(Long id) {
        super("Produto não encontrado: id " + id);
    }
}
