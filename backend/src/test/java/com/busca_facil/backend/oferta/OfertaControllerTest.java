package com.busca_facil.backend.oferta;

import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.busca_facil.backend.config.SegurancaConfig;

import com.busca_facil.backend.loja.Loja;
import com.busca_facil.backend.produto.Produto;
import com.busca_facil.backend.produto.ProdutoNaoEncontradoException;

// @Import(SegurancaConfig.class): o @WebMvcTest não carrega classes @Configuration nossas.
// Sem isto, valeria a segurança PADRÃO do Spring (tudo fechado, com CSRF), e não as nossas regras.
// .with(jwt()) nas escritas simula um usuário logado, sem precisar gerar um token de verdade.
@WebMvcTest(OfertaController.class)
@Import(SegurancaConfig.class)
class OfertaControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private OfertaService service;

    @Test
    void registrarDevolve201ComLocationEDadosAchatados() throws Exception {
        when(service.registrar(eq(1L), eq(2L), any(BigDecimal.class), any()))
                .thenReturn(oferta(7L, "4299.90"));

        mvc.perform(post("/ofertas").with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "produtoId": 1, "lojaId": 2, "preco": 4299.90 }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/ofertas/7")))
                .andExpect(jsonPath("$.produtoNome").value("Notebook"))
                .andExpect(jsonPath("$.lojaNome").value("Kabum"))
                .andExpect(jsonPath("$.preco").value(4299.90))
                .andExpect(jsonPath("$.dataColeta").value("2026-12-01T12:00:00"));
    }

    @Test
    void registrarComPrecoNegativoDevolve400() throws Exception {
        mvc.perform(post("/ofertas").with(jwt())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "produtoId": 1, "lojaId": 2, "preco": -5 }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.preco").value("deve ser maior que zero"));

        verify(service, never()).registrar(any(), any(), any(), any());
    }

    @Test
    void compararPrecosDevolveLista() throws Exception {
        when(service.compararPrecos(1L)).thenReturn(List.of(oferta(7L, "4299.90")));

        mvc.perform(get("/produtos/1/precos"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].lojaNome").value("Kabum"));
    }

    @Test
    void historicoDeProdutoInexistenteDevolve404() throws Exception {
        when(service.historico(99L)).thenThrow(new ProdutoNaoEncontradoException(99L));

        mvc.perform(get("/produtos/99/ofertas"))
                .andExpect(status().isNotFound());
    }

    private Oferta oferta(Long id, String preco) {
        Produto produto = new Produto();
        produto.setId(1L);
        produto.setNome("Notebook");
        Loja loja = new Loja();
        loja.setId(2L);
        loja.setNome("Kabum");
        Oferta o = new Oferta();
        o.setId(id);
        o.setProduto(produto);
        o.setLoja(loja);
        o.setPreco(new BigDecimal(preco));
        o.setDataColeta(LocalDateTime.of(2026, 12, 1, 12, 0));
        return o;
    }
}
