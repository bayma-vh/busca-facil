package com.busca_facil.backend.erro;

// Exceção "mãe" de todos os "não encontrado" da API (produto, loja, oferta...).
// O TratadorDeErros trata só esta classe e, por herança, todas as filhas viram 404.
// "abstract" = ninguém lança esta classe direto; lança-se sempre uma filha específica.
public abstract class RecursoNaoEncontradoException extends RuntimeException {

    protected RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
