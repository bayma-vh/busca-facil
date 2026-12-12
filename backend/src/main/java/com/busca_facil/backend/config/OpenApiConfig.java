package com.busca_facil.backend.config;

import java.util.Map;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.PathItem;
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
import io.swagger.v3.oas.models.responses.ApiResponse;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;

import org.springdoc.core.customizers.OpenApiCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

// Configuração do Swagger (springdoc-openapi).
// O springdoc descobre sozinho as rotas, os parâmetros e os DTOs lendo os controllers.
// Aqui só completamos o que ele não tem como adivinhar.
@Configuration
public class OpenApiConfig {

    static final String ESQUEMA_DE_SEGURANCA = "bearerAuth";

    // 1) O "cabeçalho" do documento: título, versão e descrição que aparecem no topo da página.
    @Bean
    public OpenAPI documentacaoDaApi() {
        return new OpenAPI().info(new Info()
                .title("Busca Fácil API")
                .version("v0.3")
                .description("""
                        API de busca e comparação de preços de produtos entre lojas.

                        - **Produtos** e **Lojas**: CRUD completo.
                        - **Ofertas**: preços observados numa loja, numa data. O histórico só cresce \
                        (oferta não é atualizada); um preço digitado errado é removido.
                        - **Comparação**: `GET /produtos/{id}/precos` devolve o preço atual de cada loja, \
                        do menor para o maior.
                        - **Autenticação e perfis**: leitura é aberta; criar, alterar e remover exigem login \
                        com uma conta de perfil **EMPRESA** (uma conta CLIENTE recebe 403). \
                        Crie uma conta em `POST /auth/cadastro` (com `"perfil": "EMPRESA"`), entre em \
                        `POST /auth/login`, copie o `token` e clique em **Authorize** (cadeado) para enviá-lo \
                        nas próximas chamadas.

                        Os erros seguem o formato Problem Details (RFC 9457), com \
                        `Content-Type: application/problem+json`.
                        """)
                .contact(new Contact().name("Equipe Busca Fácil").url("https://github.com/bayma-vh/busca-facil"))
                .license(new License().name("Projeto de estudo")))
                // Declara o tipo de autenticação da API: token JWT no cabeçalho "Authorization: Bearer ...".
                // É isso que faz aparecer o botão "Authorize" na página.
                .components(new Components().addSecuritySchemes(ESQUEMA_DE_SEGURANCA, new SecurityScheme()
                        .type(SecurityScheme.Type.HTTP)
                        .scheme("bearer")
                        .bearerFormat("JWT")
                        .description("Cole aqui o token devolvido por POST /auth/login (sem a palavra Bearer).")));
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

            // 3) As rotas protegidas: as mesmas regras do SegurancaConfig (toda escrita fora de /auth
            //    exige uma conta EMPRESA). Cada uma ganha o cadeado na página e as respostas 401 e 403.
            openApi.getPaths().forEach((caminho, rota) -> rota.readOperationsMap().forEach((metodo, operacao) -> {
                boolean protegida = metodo != PathItem.HttpMethod.GET && !caminho.startsWith("/auth");
                if (protegida) {
                    operacao.addSecurityItem(new SecurityRequirement().addList(ESQUEMA_DE_SEGURANCA));
                    operacao.getResponses().addApiResponse("403",
                            new ApiResponse().description("A conta não é de empresa (perfil CLIENTE)"));
                }
                if (protegida || operacao.getSecurity() != null) {
                    operacao.getResponses().addApiResponse("401",
                            new ApiResponse().description("Token ausente, inválido ou expirado"));
                }
                operacao.getResponses().forEach((status, resposta) -> {
                    if (status.startsWith("4")) {
                        resposta.setContent(corpoDeErro);
                    }
                });
            }));
        };
    }
}
