package com.busca_facil.backend.usuario;

// O "tipo de conta" de um usuário. Decide o que ele pode fazer na API (ver SegurancaConfig):
//   - CLIENTE: consulta produtos, lojas e preços (o que qualquer visitante já faz) e usa a conta.
//   - EMPRESA: além disso, cadastra, altera e remove produtos, lojas e preços.
// enum = um tipo com uma lista FECHADA de valores. O compilador recusa qualquer outro
// (não dá para escrever Perfil.ADMINN por engano, como daria com uma String).
// A ORDEM importa: CLIENTE vem primeiro porque, ao criar a coluna no MySQL, as contas que já
// existiam recebem o primeiro valor da lista (o perfil com menos poder).
public enum Perfil {
    CLIENTE,
    EMPRESA
}
