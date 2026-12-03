package com.busca_facil.backend.oferta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.groups.Tuple.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.busca_facil.backend.loja.Loja;
import com.busca_facil.backend.loja.LojaService;
import com.busca_facil.backend.produto.Produto;
import com.busca_facil.backend.produto.ProdutoService;

@ExtendWith(MockitoExtension.class)
class OfertaServiceTest {

    // Relógio parado em 01/12/2026 12:00: "agora" é sempre esse instante nos testes.
    private static final LocalDateTime AGORA = LocalDateTime.of(2026, 12, 1, 12, 0);
    private static final Clock RELOGIO_FIXO =
            Clock.fixed(AGORA.toInstant(ZoneOffset.UTC), ZoneId.of("UTC"));

    @Mock
    private OfertaRepository repository;

    @Mock
    private ProdutoService produtoService;

    @Mock
    private LojaService lojaService;

    private OfertaService service;

    // @InjectMocks não serve aqui porque o Clock não é um mock: montamos o service à mão.
    @BeforeEach
    void montarService() {
        service = new OfertaService(repository, produtoService, lojaService, RELOGIO_FIXO);
    }

    @Test
    void registrarSemDataUsaAgora() {
        when(produtoService.buscarPorId(1L)).thenReturn(produto(1L));
        when(lojaService.buscarPorId(2L)).thenReturn(loja(2L, "Kabum"));
        when(repository.save(any(Oferta.class))).thenAnswer(inv -> inv.getArgument(0));

        Oferta oferta = service.registrar(1L, 2L, new BigDecimal("4299.90"), null);

        assertThat(oferta.getDataColeta()).isEqualTo(AGORA);
        assertThat(oferta.getLoja().getNome()).isEqualTo("Kabum");
    }

    @Test
    void registrarRecusaDataNoFuturo() {
        when(produtoService.buscarPorId(1L)).thenReturn(produto(1L));
        when(lojaService.buscarPorId(2L)).thenReturn(loja(2L, "Kabum"));

        assertThatThrownBy(() -> service.registrar(1L, 2L, BigDecimal.TEN, AGORA.plusDays(1)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("futuro");
        verify(repository, never()).save(any());
    }

    @Test
    void registrarRecusaPrecoZero() {
        when(produtoService.buscarPorId(1L)).thenReturn(produto(1L));
        when(lojaService.buscarPorId(2L)).thenReturn(loja(2L, "Kabum"));

        assertThatThrownBy(() -> service.registrar(1L, 2L, BigDecimal.ZERO, null))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void compararPegaOPrecoMaisRecenteDeCadaLojaEOrdenaDoMenorParaOMaior() {
        Loja kabum = loja(1L, "Kabum");
        Loja amazon = loja(2L, "Amazon");
        Produto notebook = produto(10L);
        // O repository devolve da mais recente para a mais antiga (como o método real).
        when(repository.findByProdutoIdOrderByDataColetaDesc(10L)).thenReturn(List.of(
                oferta(notebook, kabum, "4500.00", AGORA),                 // atual da Kabum
                oferta(notebook, amazon, "4300.00", AGORA.minusDays(1)),   // atual da Amazon
                oferta(notebook, kabum, "3999.00", AGORA.minusDays(5))));  // antiga: ignorada

        List<Oferta> comparacao = service.compararPrecos(10L);

        assertThat(comparacao)
                .extracting(o -> o.getLoja().getNome(), Oferta::getPreco)
                .containsExactly(
                        tuple("Amazon", new BigDecimal("4300.00")),
                        tuple("Kabum", new BigDecimal("4500.00")));
    }

    private Produto produto(Long id) {
        Produto p = new Produto();
        p.setId(id);
        p.setNome("Notebook");
        return p;
    }

    private Loja loja(Long id, String nome) {
        Loja l = new Loja();
        l.setId(id);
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
