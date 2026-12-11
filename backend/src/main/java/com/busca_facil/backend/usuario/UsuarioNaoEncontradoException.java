package com.busca_facil.backend.usuario;

import com.busca_facil.backend.erro.RecursoNaoEncontradoException;

// Vira 404 no TratadorDeErros (é subclasse de RecursoNaoEncontradoException).
public class UsuarioNaoEncontradoException extends RecursoNaoEncontradoException {

    public UsuarioNaoEncontradoException(String email) {
        super("Usuário não encontrado: " + email);
    }
}
