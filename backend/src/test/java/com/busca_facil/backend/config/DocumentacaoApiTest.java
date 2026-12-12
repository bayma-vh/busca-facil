package com.busca_facil.backend.config;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

// Teste de integração da documentação: sobe a aplicação inteira (@SpringBootTest, com o H2 dos testes)
// e pede o documento OpenAPI que o springdoc gera em /v3/api-docs.
// Garante que a documentação continua sendo gerada e que o que escrevemos nas anotações está lá.
@SpringBootTest
@AutoConfigureMockMvc
class DocumentacaoApiTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void geraODocumentoOpenApiComTituloEVersao() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Busca Fácil API"))
                .andExpect(jsonPath("$.info.version").value("v0.3"));
    }

    @Test
    void documentaAsRotasComResumoEStatusDeErro() throws Exception {
        // Nos caminhos JSON, as chaves com "/" ou "{}" vão entre colchetes e aspas.
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/lojas'].post.summary").value("Cria uma loja"))
                .andExpect(jsonPath("$.paths['/lojas'].post.responses['409'].description")
                        .value("Já existe uma loja com esse nome"))
                .andExpect(jsonPath("$.paths['/produtos/{id}'].delete.responses['204']").exists())
                .andExpect(jsonPath("$.paths['/produtos/{produtoId}/precos'].get.summary")
                        .value("Compara os preços de um produto"));
    }

    @Test
    void respostasDeErroUsamOFormatoProblemDetail() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.components.schemas.Erro").exists())
                .andExpect(jsonPath("$.paths['/lojas/{id}'].get.responses['404'].content['application/problem+json'].schema['$ref']")
                        .value("#/components/schemas/Erro"));
    }

    @Test
    void escritaNoCatalogoDocumentaO403ELeituraNao() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(jsonPath("$.paths['/produtos'].post.responses['403'].description")
                        .value("A conta não é de empresa (perfil CLIENTE)"))
                .andExpect(jsonPath("$.paths['/produtos'].get.responses['403']").doesNotExist());
    }

    @Test
    void paginaDoSwaggerUiEstaNoAr() throws Exception {
        // /swagger-ui.html só redireciona (302) para a página real, /swagger-ui/index.html.
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
    }
}
