package com.busca_facil.backend.config;

import java.util.Map;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.media.Content;
import io.swagger.v3.oas.models.media.IntegerSchema;
import io.swagger.v3.oas.models.media.MapSchema;
import io.swagger.v3.oas.models.media.MediaType;
import io.swagger.v3.oas.models.media.ObjectSchema;
import io.swagger.v3.oas.models.media.Schema;
import io.swagger.v3.oas.models.media.StringSchema;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Configuração do Swagger (springdoc-openapi).
// O springdoc descobre sozinho as rotas, os parâmetros e os DTOs lendo os controllers.
// Aqui só completamos o que ele não tem como adivinhar.
@Configuration
public class OpenApiConfig {

    // 1) O "cabeçalho" do documento: título, versão e descrição que aparecem no topo da página.
    @Bean
    public OpenAPI documentacaoDaApi() {
        return new OpenAPI().info(new Info()
                .title("Busca Fácil API")
                .version("v0.2")
                .description("""
                        API de busca e comparação de preços de produtos entre lojas.

                        - **Produtos** e **Lojas**: CRUD completo.
                        - **Ofertas**: preços observados numa loja, numa data. O histórico só cresce \
                        (oferta não é atualizada); um preço digitado errado é removido.
                        - **Comparação**: `GET /produtos/{id}/precos` devolve o preço atual de cada loja, \
                        do menor para o maior.

                        Os erros seguem o formato Problem Details (RFC 9457), com \
                        `Content-Type: application/problem+json`.
                        """)
                .contact(new Contact().name("Equipe Busca Fácil").url("https://github.com/bayma-vh/busca-facil"))
                .license(new License().name("Projeto de estudo")));
    }

    // 2) O corpo das respostas de erro.
    // Nos controllers, cada @ApiResponse de erro (4xx) tem só a descrição. Este "customizador"
    // roda depois que o springdoc monta o documento e coloca, em toda resposta 4xx,
    // o formato ProblemDetail que o TratadorDeErros devolve. Assim não repetimos o mesmo
    // @Content(...) em dezenas de anotações.
    @Bean
    public OpenApiCustomizer respostasDeErroComProblemDetail() {
        return openApi -> {
            // Descreve, campo a campo, o JSON de erro que o TratadorDeErros devolve.
            // (Montamos à mão porque a classe ProblemDetail guarda os campos extras, como "erros",
            // num mapa interno que o Jackson "achata" no JSON; gerar o esquema direto da classe
            // mostraria um campo "properties" que nunca aparece na resposta real.)
            // Sem o campo "type": o Spring o omite quando vale o padrão "about:blank", e a RFC diz
            // que a ausência de "type" significa exatamente isso.
            Schema<?> problema = new ObjectSchema()
                    .description("Erro no formato Problem Details (RFC 9457)")
                    .addProperty("title", new StringSchema().example("Recurso não encontrado"))
                    .addProperty("status", new IntegerSchema().example(404))
                    .addProperty("detail", new StringSchema().example("Loja não encontrada: id 99"))
                    .addProperty("instance", new StringSchema().example("/lojas/99"))
                    .addProperty("erros", new MapSchema()
                            .additionalProperties(new StringSchema())
                            .description("Só nos erros de validação (400): o problema de cada campo")
                            .example(Map.of("nome", "é obrigatório")));
            openApi.getComponents().addSchemas("Erro", problema);

            Content corpoDeErro = new Content().addMediaType("application/problem+json",
                    new MediaType().schema(new Schema<>().$ref("#/components/schemas/Erro")));

            openApi.getPaths().values().forEach(rota -> rota.readOperations().forEach(operacao ->
                    operacao.getResponses().forEach((status, resposta) -> {
                        if (status.startsWith("4")) {
                            resposta.setContent(corpoDeErro);
                        }
                    })));
        };
    }
}
