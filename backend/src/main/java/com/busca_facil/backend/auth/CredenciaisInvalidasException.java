package com.busca_facil.backend.auth;

// Login com e-mail inexistente OU senha errada. Vira 401 no TratadorDeErros.
// A mensagem é a mesma nos dois casos de propósito: dizer "e-mail não cadastrado" contaria a um
// atacante quais e-mails existem na base.
public class CredenciaisInvalidasException extends RuntimeException {

    public CredenciaisInvalidasException() {
        super("E-mail ou senha inválidos.");
    }
}
