package com.busca_facil.backend.oferta;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;

import com.busca_facil.backend.loja.Loja;
import com.busca_facil.backend.produto.Produto;

// Teste do repository com banco H2 em memória (só a camada JPA sobe).
@DataJpaTest
class OfertaRepositoryTest {

    @Autowired
    private OfertaRepository repository;

    @Autowired
    private TestEntityManager em;

    @Test
    void historicoVemDoMaisRecenteParaOMaisAntigoECarregaALoja() {
        Produto notebook = em.persist(produto("Notebook"));
        Produto mouse = em.persist(produto("Mouse"));
        Loja kabum = em.persist(loja("Kabum"));
        LocalDateTime base = LocalDateTime.of(2026, 11, 1, 10, 0);

        em.persist(oferta(notebook, kabum, "4500.00", base));
        em.persist(oferta(notebook, kabum, "4300.00", base.plusDays(10)));
        em.persist(oferta(mouse, kabum, "99.90", base));   // outro produto: não deve aparecer
        em.flush();
        em.clear();   // limpa o cache: a consulta abaixo vai mesmo ao banco

        List<Oferta> historico = repository.findByProdutoIdOrderByDataColetaDesc(notebook.getId());

        assertThat(historico).extracting(Oferta::getPreco)
                .containsExactly(new BigDecimal("4300.00"), new BigDecimal("4500.00"));
        // Graças ao @EntityGraph, a loja já veio carregada junto:
        assertThat(historico.get(0).getLoja().getNome()).isEqualTo("Kabum");
    }

    @Test
    void existsByProdutoIdIndicaSeOProdutoTemOfertas() {
        Produto comOferta = em.persist(produto("Notebook"));
        Produto semOferta = em.persist(produto("Mouse"));
        Loja kabum = em.persist(loja("Kabum"));
        em.persist(oferta(comOferta, kabum, "10.00", LocalDateTime.of(2026, 11, 1, 10, 0)));

        assertThat(repository.existsByProdutoId(comOferta.getId())).isTrue();
        assertThat(repository.existsByProdutoId(semOferta.getId())).isFalse();
    }

    private Produto produto(String nome) {
        Produto p = new Produto();
        p.setNome(nome);
        return p;
    }

    private Loja loja(String nome) {
        Loja l = new Loja();
        l.setNome(nome);
        return l;
    }

    private Oferta oferta(Produto produto, Loja loja, String preco, LocalDateTime data) {
        Oferta o = new Oferta();
        o.setProduto(produto);
        o.setLoja(loja);
        o.setPreco(new BigDecimal(preco));
        o.setDataColeta(data);
        return o;
    }
}
