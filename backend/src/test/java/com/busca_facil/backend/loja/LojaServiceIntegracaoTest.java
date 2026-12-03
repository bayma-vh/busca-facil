package com.busca_facil.backend.loja;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

// Teste de INTEGRAÇÃO: LojaService real + repositories reais + H2 (com o índice UNIQUE de verdade).
// Pega um bug que o teste com Mockito não enxerga: o "auto-flush" do Hibernate.
@DataJpaTest
@Import(LojaService.class)
class LojaServiceIntegracaoTest {

    @Autowired
    private LojaService service;

    @Autowired
    private TestEntityManager em;

    // Antes da correção: o service alterava a entidade e SÓ DEPOIS consultava se o nome existia.
    // Antes de rodar essa consulta, o Hibernate faz flush do UPDATE pendente, que bate no índice
    // UNIQUE e vira DataIntegrityViolationException (HTTP 500). O certo é IllegalStateException (409).
    @Test
    void renomearParaNomeDeOutraLojaLancaConflitoENaoAltera() {
        Long kabumId = service.criar(loja("Kabum")).getId();
        service.criar(loja("Amazon"));

        assertThatThrownBy(() -> service.atualizar(kabumId, loja("Amazon")))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Já existe");

        em.flush();
        em.clear();
        assertThat(em.find(Loja.class, kabumId).getNome()).isEqualTo("Kabum");
    }

    private Loja loja(String nome) {
        Loja l = new Loja();
        l.setNome(nome);
        return l;
    }
}
