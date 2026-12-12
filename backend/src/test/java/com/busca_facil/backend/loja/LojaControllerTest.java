package com.busca_facil.backend.loja;

import static com.busca_facil.backend.config.UsuariosDeTeste.cliente;
import static com.busca_facil.backend.config.UsuariosDeTeste.empresa;
import static org.hamcrest.Matchers.endsWith;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.busca_facil.backend.config.SegurancaConfig;

// Teste da camada web: sobe só o LojaController (com MockMvc); o service é um mock.
// @Import(SegurancaConfig.class): o @WebMvcTest não carrega classes @Configuration nossas.
// Sem isto, valeria a segurança PADRÃO do Spring (tudo fechado, com CSRF), e não as nossas regras.
// .with(empresa()) nas escritas simula um usuário logado com conta EMPRESA, sem gerar um token
// de verdade; .with(cliente()) simula uma conta CLIENTE (ver config/UsuariosDeTeste).
@WebMvcTest(LojaController.class)
@Import(SegurancaConfig.class)
class LojaControllerTest {

    @Autowired
    private MockMvc mvc;

    @MockitoBean
    private LojaService service;

    @Test
    void criarDevolve201ComLocation() throws Exception {
        Loja criada = new Loja();
        criada.setId(3L);
        criada.setNome("Kabum");
        criada.setSite("https://www.kabum.com.br");
        when(service.criar(any(Loja.class))).thenReturn(criada);

        mvc.perform(post("/lojas").with(empresa())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Kabum", "site": "https://www.kabum.com.br" }
                                """))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", endsWith("/lojas/3")))
                .andExpect(jsonPath("$.nome").value("Kabum"));
    }

    @Test
    void criarComSiteInvalidoDevolve400() throws Exception {
        mvc.perform(post("/lojas").with(empresa())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Kabum", "site": "kabum.com.br" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.site").value("deve começar com http:// ou https://"));

        verify(service, never()).criar(any());
    }

    @Test
    void nomeRepetidoDevolve409() throws Exception {
        when(service.criar(any(Loja.class)))
                .thenThrow(new IllegalStateException("Já existe uma loja com o nome \"Kabum\"."));

        mvc.perform(post("/lojas").with(empresa())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Kabum" }
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.title").value("Conflito"));
    }

    @Test
    void buscarInexistenteDevolve404() throws Exception {
        when(service.buscarPorId(9L)).thenThrow(new LojaNaoEncontradaException(9L));

        mvc.perform(get("/lojas/9"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.detail").value("Loja não encontrada: id 9"));
    }

    // v0.3: as regras do SegurancaConfig valem aqui por causa do @Import.
    @Test
    void criarSemLoginDevolve401ENaoChamaService() throws Exception {
        mvc.perform(post("/lojas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Kabum" }
                                """))
                .andExpect(status().isUnauthorized());

        verify(service, never()).criar(any());
    }

    // Conta CLIENTE logada: o Spring Security barra ANTES do controller, então o service nem é chamado.
    @Test
    void clienteNaoPodeCriarAlterarNemRemover403() throws Exception {
        mvc.perform(post("/lojas").with(cliente())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Kabum" }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.title").value("Acesso negado"));
        mvc.perform(put("/lojas/3").with(cliente())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Kabum" }
                                """))
                .andExpect(status().isForbidden())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.title").value("Acesso negado"));
        mvc.perform(delete("/lojas/3").with(cliente()))
                .andExpect(status().isForbidden())
                .andExpect(header().string("Content-Type", "application/problem+json"))
                .andExpect(jsonPath("$.title").value("Acesso negado"));

        verifyNoInteractions(service);
    }
}
