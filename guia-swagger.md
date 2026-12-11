# Guia: documentação da API com Swagger (springdoc-openapi)

Este guia cobre o item **"Swagger bem documentado"** da lista do trabalho. No fim, a API do Busca Fácil terá uma página interativa em `http://localhost:8080/swagger-ui.html` com todas as 15 rotas, os formatos de entrada e saída, exemplos prontos e os erros que cada rota pode devolver.

**Estado:** este guia já foi aplicado no repositório, na branch `feature/swagger`. Os **41 testes** do backend passam com Java 25 (os 37 que já existiam e mais 4 novos), e a API foi testada com requisições reais: a página responde, `POST /lojas` devolve 201 e depois 409, `GET /lojas/99` devolve 404, e o documento tem as 15 operações. As saídas observadas estão em `docs/swagger.md`, que é a documentação definitiva do componente; este guia é o passo a passo de como chegar nela.

Diferenças em relação à primeira versão deste guia, encontradas ao aplicá-lo:
- O esquema `Erro` **não tem o campo `type`**: na resposta real o Spring o omite (ele valeria `about:blank`). O passo 5 já está corrigido.
- O `docs/swagger.md` foi escrito no próprio repositório (passo 10) e o `CHANGELOG.md` e o `CLAUDE.md` também foram atualizados.
- O passo 9.2 ganhou uma alternativa para ver a página **sem Docker**, com o H2 em memória.

## Sumário

1. [Conceitos: OpenAPI, Swagger UI e springdoc](#1-conceitos)
2. [Criar a branch](#2-criar-a-branch)
3. [Adicionar a dependência no pom.xml](#3-dependência)
4. [Configurar no application.properties](#4-applicationproperties)
5. [Criar o OpenApiConfig](#5-openapiconfig)
6. [Anotar os controllers](#6-controllers)
7. [Anotar os DTOs](#7-dtos)
8. [Criar o teste da documentação](#8-teste)
9. [Rodar os testes e ver a página](#9-rodar)
10. [Documentar (docs/swagger.md e README)](#10-documentar)
11. [Commitar e abrir o PR](#11-commit)
12. [Problemas comuns](#12-problemas)

---

## 1. Conceitos

- **OpenAPI** é uma especificação, ou seja, um padrão aberto, para descrever uma API REST num arquivo JSON (ou YAML): quais rotas existem, que parâmetros recebem, qual corpo esperam, o que devolvem e quais erros podem acontecer. Esse arquivo funciona como o **contrato** da API: quem for consumir a API (o frontend, outra equipe, o professor) lê o contrato em vez de ler o código.
- **Swagger** é o nome original desse padrão (ele foi rebatizado de OpenAPI em 2016) e hoje é o nome das ferramentas em volta dele. A mais conhecida é o **Swagger UI**: uma página web que lê o documento OpenAPI e o mostra de forma navegável, com um botão **Try it out** que envia requisições de verdade para a API.
- **springdoc-openapi** é a biblioteca que gera o documento OpenAPI **automaticamente** a partir do código Spring. Quando a aplicação sobe, ela percorre os `@RestController`, lê os `@GetMapping`, `@PostMapping`, `@PathVariable`, `@RequestBody` e os records de DTO (até as validações, como `@NotBlank` e `@Size`) e monta o JSON. Ela também serve a página do Swagger UI. Você não escreve o JSON à mão.

**Por que usar aqui:** o trabalho pede "Swagger bem documentado". O springdoc sozinho já gera uma página funcional, mas "bem documentada" pede mais: título e descrição da API, resumo de cada rota, explicação dos erros (404, 409...) e exemplos. Essa parte vem das **anotações** que vamos colocar nos controllers e DTOs.

**Por que a versão 3.2.0:** cada linha do springdoc acompanha uma versão do Spring Boot. A linha **2.x** é para o Boot 3; a **3.x** é para o Boot 4, que é o nosso (4.1.1). A 3.2.0 foi compilada contra o Boot 4.1, a mesma linha do projeto.

---

## 2. Criar a branch

Seguindo o fluxo do projeto (uma branch por assunto, criada a partir de `desenvolvimento`). No terminal, na pasta do repositório:

```bash
git checkout desenvolvimento
git pull
git checkout -b feature/swagger
```

- `git checkout desenvolvimento`: muda para a branch `desenvolvimento`, a linha principal do projeto.
- `git pull`: baixa do GitHub o que mudou nela (por exemplo, os PRs mesclados) e atualiza a sua cópia local. Assim a branch nova parte do estado mais recente.
- `git checkout -b feature/swagger`: cria (`-b`, de *branch*) uma branch nova com esse nome a partir de onde você está e já muda para ela. Tudo o que você commitar daqui em diante fica nela, sem mexer na `desenvolvimento`.

Confira com `git branch`: a branch atual aparece com `*`.

---

## 3. Dependência

**Arquivo:** `backend/pom.xml`. Logo depois da dependência `spring-boot-starter-validation`, acrescente:

```xml
		<!-- Swagger / OpenAPI: gera a documentação da API a partir dos controllers -->
		<dependency>
			<groupId>org.springdoc</groupId>
			<artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
			<version>3.2.0</version>
		</dependency>
```

- `groupId` + `artifactId` identificam a biblioteca no repositório central do Maven. O sufixo `webmvc-ui` quer dizer: "para aplicações Spring Web MVC (a nossa), e com a página do Swagger UI incluída".
- Aqui a **versão é obrigatória**. As outras dependências do `pom.xml` não têm `<version>` porque o `spring-boot-starter-parent` já define as versões delas; o springdoc não é do Spring, então o parent não sabe qual versão usar.
- Por ser um **starter**, basta estar no classpath: a autoconfiguração do Spring Boot liga tudo sozinha, sem `@Enable...`.

---

## 4. application.properties

**Arquivo:** `backend/src/main/resources/application.properties`. No fim do arquivo:

```properties
# ---------- Swagger / OpenAPI (springdoc) ----------
# Página interativa: http://localhost:8080/swagger-ui.html
# Documento OpenAPI em JSON (o "contrato" da API): http://localhost:8080/v3/api-docs
springdoc.swagger-ui.path=/swagger-ui.html
# Respostas de sucesso documentadas como application/json (e não "*/*").
springdoc.default-produces-media-type=application/json
# Ordena as seções (tags) e, dentro delas, as rotas por método HTTP (GET, POST, PUT, DELETE).
springdoc.swagger-ui.tags-sorter=alpha
springdoc.swagger-ui.operations-sorter=method
```

- `springdoc.swagger-ui.path`: o endereço da página. `/swagger-ui.html` é o mais conhecido; ele redireciona para a página real, `/swagger-ui/index.html`.
- `springdoc.default-produces-media-type`: sem isto, as respostas de sucesso aparecem como `*/*` ("qualquer formato"). Como a API sempre devolve JSON, dizemos isso explicitamente.
- `tags-sorter=alpha` e `operations-sorter=method`: organizam a página em ordem alfabética de seção e, dentro de cada seção, por método HTTP.

**Atenção:** nos testes, o `src/test/resources/application.properties` substitui este arquivo inteiro (é assim que os testes usam o H2). Então essas quatro propriedades **não valem nos testes**. Não tem problema: os testes do passo 8 só conferem o que vem das anotações e do `OpenApiConfig`.

---

## 5. OpenApiConfig

**Arquivo novo:** `backend/src/main/java/com/busca_facil/backend/config/OpenApiConfig.java` (na mesma pasta do `RelogioConfig`):

```java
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
```

O que cada parte faz:

- `@Configuration` + `@Bean`: mesma ideia do `RelogioConfig`. O Spring chama esses métodos ao iniciar e guarda o objeto devolvido; o springdoc procura beans desses tipos e os usa.
- **Bean `OpenAPI`**: o objeto que representa o documento inteiro. Aqui preenchemos só o `Info` (título, versão, descrição, contato), que aparece no topo da página. A descrição aceita **Markdown** (negrito, listas, `código`), por isso o texto usa `**` e `-`.
- O `"""` é um **text block** do Java: uma String de várias linhas. A `\` no fim de uma linha junta a linha seguinte na mesma linha, sem quebra.
- **Bean `OpenApiCustomizer`**: um "gancho" que roda **depois** que o springdoc montou o documento, para ajustá-lo. Ele faz duas coisas:
  1. Registra o esquema `Erro`, que descreve campo a campo o JSON de erro do `TratadorDeErros` (`title`, `status`, `detail`, `instance` e o mapa `erros` dos erros de validação). Montamos à mão porque a classe `ProblemDetail` do Spring guarda os campos extras num mapa interno que, no JSON real, é "achatado"; se o esquema fosse gerado direto da classe, a página mostraria um campo `properties` que nunca aparece na resposta. O campo `type` fica de fora porque o Spring não o envia quando ele vale o padrão `about:blank` (confira: `{"detail":"Loja não encontrada: id 99","instance":"/lojas/99","status":404,"title":"Recurso não encontrado"}`).
  2. Percorre todas as rotas e, em toda resposta com status **4xx**, define o corpo como `application/problem+json` com o esquema `Erro`. Sem isso, o springdoc mostraria nos erros o mesmo corpo do sucesso (por exemplo, um `LojaResponse` no 404), o que é falso. E assim os controllers não precisam repetir um `@Content(...)` em cada `@ApiResponse` de erro.
- `rota.readOperations()` devolve as operações (GET, POST...) de um caminho; `getResponses()` é um mapa `status -> resposta`.

---

## 6. Controllers

As anotações de documentação vêm do pacote `io.swagger.v3.oas.annotations`:

| Anotação | Onde | Para quê |
|---|---|---|
| `@Tag(name, description)` | na classe | Agrupa as rotas do controller numa seção da página |
| `@Operation(summary, description)` | no método | Título curto (aparece ao lado da rota) e explicação (aparece ao abrir) |
| `@ApiResponse(responseCode, description)` | no método, quantas vezes precisar | Cada status HTTP que a rota pode devolver e por quê |
| `@Parameter(description, example)` | no parâmetro | Explica um parâmetro de URL, como o `?nome=` |

Por que documentar os status: o springdoc não tem como saber que `DELETE /lojas/{id}` devolve **204** (ele vê `ResponseEntity<Void>` e chutaria 200), nem que um nome repetido gera **409** (isso acontece no service, lá dentro). Quem sabe é você; o `@ApiResponse` é onde você conta.

Os status de erro descritos abaixo foram conferidos no código de cada service e no `TratadorDeErros`: 404 vem das exceções `...NaoEncontrada(o)Exception`, 400 do `@Valid`, 409 do `IllegalStateException` (nome de loja repetido, remover produto/loja com preços).

### 6.1 ProdutoController

**Arquivo:** `backend/src/main/java/com/busca_facil/backend/produto/ProdutoController.java`. Versão completa (as linhas novas são os imports do Swagger, o `@Tag` e as anotações acima de cada método; o corpo dos métodos não muda):

```java
package com.busca_facil.backend.produto;

import java.net.URI;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

// @RestController: cada método responde a uma requisição HTTP e o retorno vira JSON.
// @RequestMapping: prefixo comum a todas as rotas desta classe.
// O controller só traduz HTTP <-> Java; as regras ficam no ProdutoService.
// @Tag: agrupa as rotas desta classe numa seção do Swagger UI.
@Tag(name = "Produtos", description = "Cadastro e busca de produtos")
@RestController
@RequestMapping("/produtos")
public class ProdutoController {

    private final ProdutoService service;

    public ProdutoController(ProdutoService service) {
        this.service = service;
    }

    // GET /produtos            -> todos
    // GET /produtos?nome=note  -> filtra por parte do nome
    // @Operation: título (summary) e explicação (description) da rota no Swagger.
    // @ApiResponse: cada status HTTP que a rota pode devolver, com o motivo.
    // @Parameter: descreve um parâmetro da URL (aqui, ?nome=).
    @Operation(summary = "Lista ou pesquisa produtos",
            description = "Sem o parâmetro `nome`, devolve todos. Com ele, devolve os produtos cujo nome "
                    + "contém o texto, sem diferenciar maiúsculas de minúsculas.")
    @ApiResponse(responseCode = "200", description = "Lista de produtos (pode ser vazia)")
    @GetMapping
    public List<ProdutoResponse> listar(
            @Parameter(description = "Parte do nome a pesquisar", example = "note")
            @RequestParam(required = false) String nome) {
        return service.buscarPorNome(nome).stream()
                .map(ProdutoResponse::de)
                .toList();
    }

    // GET /produtos/5
    @Operation(summary = "Busca um produto pelo id")
    @ApiResponse(responseCode = "200", description = "Produto encontrado")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    @GetMapping("/{id}")
    public ProdutoResponse buscar(@PathVariable Long id) {
        return ProdutoResponse.de(service.buscarPorId(id));
    }

    // POST /produtos  (corpo JSON) -> 201 Created + cabeçalho Location: /produtos/{id}
    @Operation(summary = "Cria um produto",
            description = "Devolve o produto criado e o cabeçalho `Location` com a URL dele.")
    @ApiResponse(responseCode = "201", description = "Produto criado")
    @ApiResponse(responseCode = "400", description = "Dados inválidos (o campo `erros` diz o problema de cada campo)")
    @PostMapping
    public ResponseEntity<ProdutoResponse> criar(@Valid @RequestBody ProdutoRequest request) {
        Produto criado = service.criar(request.paraEntidade());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(criado.getId())
                .toUri();
        return ResponseEntity.created(location).body(ProdutoResponse.de(criado));
    }

    // PUT /produtos/5  (corpo JSON) -> substitui os dados do produto 5
    @Operation(summary = "Atualiza um produto", description = "Substitui todos os dados do produto.")
    @ApiResponse(responseCode = "200", description = "Produto atualizado")
    @ApiResponse(responseCode = "400", description = "Dados inválidos")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    @PutMapping("/{id}")
    public ProdutoResponse atualizar(@PathVariable Long id,
                                     @Valid @RequestBody ProdutoRequest request) {
        return ProdutoResponse.de(service.atualizar(id, request.paraEntidade()));
    }

    // DELETE /produtos/5 -> 204 No Content (sucesso, sem corpo)
    @Operation(summary = "Remove um produto")
    @ApiResponse(responseCode = "204", description = "Produto removido")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    @ApiResponse(responseCode = "409", description = "O produto tem preços registrados e não pode ser removido")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remover(@PathVariable Long id) {
        service.remover(id);
        return ResponseEntity.noContent().build();
    }
}
```

### 6.2 LojaController

**Arquivo:** `backend/src/main/java/com/busca_facil/backend/loja/LojaController.java`:

```java
package com.busca_facil.backend.loja;

import java.net.URI;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

// Mesmo formato do ProdutoController, agora para /lojas.
@Tag(name = "Lojas", description = "Cadastro das lojas onde os preços são observados")
@RestController
@RequestMapping("/lojas")
public class LojaController {

    private final LojaService service;

    public LojaController(LojaService service) {
        this.service = service;
    }

    @Operation(summary = "Lista as lojas", description = "Em ordem alfabética de nome.")
    @ApiResponse(responseCode = "200", description = "Lista de lojas (pode ser vazia)")
    @GetMapping
    public List<LojaResponse> listar() {
        return service.listarTodas().stream().map(LojaResponse::de).toList();
    }

    @Operation(summary = "Busca uma loja pelo id")
    @ApiResponse(responseCode = "200", description = "Loja encontrada")
    @ApiResponse(responseCode = "404", description = "Loja não encontrada")
    @GetMapping("/{id}")
    public LojaResponse buscar(@PathVariable Long id) {
        return LojaResponse.de(service.buscarPorId(id));
    }

    @Operation(summary = "Cria uma loja", description = "O nome precisa ser único.")
    @ApiResponse(responseCode = "201", description = "Loja criada")
    @ApiResponse(responseCode = "400", description = "Dados inválidos (o campo `erros` diz o problema de cada campo)")
    @ApiResponse(responseCode = "409", description = "Já existe uma loja com esse nome")
    @PostMapping
    public ResponseEntity<LojaResponse> criar(@Valid @RequestBody LojaRequest request) {
        Loja criada = service.criar(request.paraEntidade());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(criada.getId())
                .toUri();
        return ResponseEntity.created(location).body(LojaResponse.de(criada));
    }

    @Operation(summary = "Atualiza uma loja", description = "Substitui todos os dados da loja.")
    @ApiResponse(responseCode = "200", description = "Loja atualizada")
    @ApiResponse(responseCode = "400", description = "Dados inválidos")
    @ApiResponse(responseCode = "404", description = "Loja não encontrada")
    @ApiResponse(responseCode = "409", description = "Já existe outra loja com esse nome")
    @PutMapping("/{id}")
    public LojaResponse atualizar(@PathVariable Long id, @Valid @RequestBody LojaRequest request) {
        return LojaResponse.de(service.atualizar(id, request.paraEntidade()));
    }

    @Operation(summary = "Remove uma loja")
    @ApiResponse(responseCode = "204", description = "Loja removida")
    @ApiResponse(responseCode = "404", description = "Loja não encontrada")
    @ApiResponse(responseCode = "409", description = "A loja tem preços registrados e não pode ser removida")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remover(@PathVariable Long id) {
        service.remover(id);
        return ResponseEntity.noContent().build();
    }
}
```

### 6.3 OfertaController

**Arquivo:** `backend/src/main/java/com/busca_facil/backend/oferta/OfertaController.java`:

```java
package com.busca_facil.backend.oferta;

import java.net.URI;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

// Sem @RequestMapping na classe: as rotas usam dois prefixos diferentes.
//   /ofertas/...                -> a oferta em si (criar, consultar, remover)
//   /produtos/{id}/ofertas      -> ofertas DE UM produto (recurso aninhado)
//   /produtos/{id}/precos       -> comparação de preços de um produto
@Tag(name = "Ofertas e preços", description = "Registro de preços, comparação entre lojas e histórico")
@RestController
public class OfertaController {

    private final OfertaService service;

    public OfertaController(OfertaService service) {
        this.service = service;
    }

    // POST /ofertas  -> registra um preço observado
    @Operation(summary = "Registra um preço observado",
            description = "Sem `dataColeta`, usa a data e hora atuais. Cada registro entra no histórico; "
                    + "ofertas não são atualizadas.")
    @ApiResponse(responseCode = "201", description = "Oferta registrada")
    @ApiResponse(responseCode = "400", description = "Dados inválidos (preço, data no futuro...)")
    @ApiResponse(responseCode = "404", description = "Produto ou loja não encontrados")
    @PostMapping("/ofertas")
    public ResponseEntity<OfertaResponse> registrar(@Valid @RequestBody OfertaRequest request) {
        Oferta criada = service.registrar(
                request.produtoId(), request.lojaId(), request.preco(), request.dataColeta());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(criada.getId())
                .toUri();
        return ResponseEntity.created(location).body(OfertaResponse.de(criada));
    }

    @Operation(summary = "Busca uma oferta pelo id")
    @ApiResponse(responseCode = "200", description = "Oferta encontrada")
    @ApiResponse(responseCode = "404", description = "Oferta não encontrada")
    @GetMapping("/ofertas/{id}")
    public OfertaResponse buscar(@PathVariable Long id) {
        return OfertaResponse.de(service.buscarPorId(id));
    }

    @Operation(summary = "Remove uma oferta", description = "Para corrigir um preço digitado errado.")
    @ApiResponse(responseCode = "204", description = "Oferta removida")
    @ApiResponse(responseCode = "404", description = "Oferta não encontrada")
    @DeleteMapping("/ofertas/{id}")
    public ResponseEntity<Void> remover(@PathVariable Long id) {
        service.remover(id);
        return ResponseEntity.noContent().build();
    }

    // GET /produtos/5/ofertas -> histórico completo (mais recente primeiro)
    @Operation(summary = "Histórico de preços de um produto",
            description = "Todas as ofertas do produto, em todas as lojas, da mais recente para a mais antiga.")
    @ApiResponse(responseCode = "200", description = "Histórico (pode ser vazio)")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    @GetMapping("/produtos/{produtoId}/ofertas")
    public List<OfertaResponse> historico(@PathVariable Long produtoId) {
        return service.historico(produtoId).stream().map(OfertaResponse::de).toList();
    }

    // GET /produtos/5/precos -> preço atual em cada loja, do menor para o maior
    @Operation(summary = "Compara os preços de um produto",
            description = "O preço mais recente de cada loja, do menor para o maior. O primeiro item é a melhor oferta.")
    @ApiResponse(responseCode = "200", description = "Um preço por loja (pode ser vazio)")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    @GetMapping("/produtos/{produtoId}/precos")
    public List<OfertaResponse> compararPrecos(@PathVariable Long produtoId) {
        return service.compararPrecos(produtoId).stream().map(OfertaResponse::de).toList();
    }
}
```

Repare que o `OfertaController` não tem `PUT`: o histórico de preços só cresce. A descrição de `POST /ofertas` deixa isso claro para quem lê a documentação, o que também ajuda a responder a pergunta "e o Update do CRUD?" na apresentação.

---

## 7. DTOs

`@Schema(description, example)` descreve um record e seus campos. O `example` é o mais útil: é o valor que aparece no exemplo da página e que já vem preenchido quando você clica em **Try it out**. As validações (`@NotBlank`, `@Size(max = 150)`, `@Pattern`, `@Positive`...) o springdoc já lê sozinho e mostra como "obrigatório", "tamanho máximo", etc.

Em records, a anotação vai **antes do componente** (o "campo" entre parênteses), junto com as de validação.

### 7.1 ProdutoRequest e ProdutoResponse

```java
package com.busca_facil.backend.produto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

// DTO de ENTRADA: só os campos que o cliente pode enviar (sem id).
// record = classe imutável e enxuta; o Java gera construtor, getters, equals e toString.
// As anotações de Bean Validation são checadas quando o controller usa @Valid.
// @Schema: descrição e exemplo de cada campo no Swagger. O "Try it out" já vem preenchido com o example.
@Schema(description = "Dados para criar ou atualizar um produto")
public record ProdutoRequest(

        @Schema(description = "Nome do produto", example = "Notebook Lenovo IdeaPad 3")
        @NotBlank(message = "é obrigatório")
        @Size(max = 150, message = "deve ter no máximo 150 caracteres")
        String nome,

        @Schema(description = "Descrição livre (opcional)", example = "15,6 polegadas, 8 GB de RAM, SSD de 256 GB")
        @Size(max = 1000, message = "deve ter no máximo 1000 caracteres")
        String descricao,

        @Schema(description = "Categoria (opcional)", example = "Informática")
        @Size(max = 80, message = "deve ter no máximo 80 caracteres")
        String categoria
) {

    // Converte o DTO na entidade que o service entende.
    public Produto paraEntidade() {
        Produto produto = new Produto();
        produto.setNome(nome);
        produto.setDescricao(descricao);
        produto.setCategoria(categoria);
        return produto;
    }
}
```

```java
package com.busca_facil.backend.produto;

import io.swagger.v3.oas.annotations.media.Schema;

// DTO de SAÍDA: o formato do JSON devolvido pela API.
// Separado da entidade para que mudanças no banco não alterem o "contrato" da API.
@Schema(description = "Produto cadastrado")
public record ProdutoResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Notebook Lenovo IdeaPad 3") String nome,
        @Schema(example = "15,6 polegadas, 8 GB de RAM, SSD de 256 GB") String descricao,
        @Schema(example = "Informática") String categoria) {

    public static ProdutoResponse de(Produto produto) {
        return new ProdutoResponse(
                produto.getId(),
                produto.getNome(),
                produto.getDescricao(),
                produto.getCategoria());
    }
}
```

### 7.2 LojaRequest e LojaResponse

```java
package com.busca_facil.backend.loja;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

// DTO de entrada (POST/PUT /lojas). O @Valid do controller aplica estas validações.
@Schema(description = "Dados para criar ou atualizar uma loja")
public record LojaRequest(

        @Schema(description = "Nome da loja (único)", example = "KaBuM")
        @NotBlank(message = "é obrigatório")
        @Size(max = 100, message = "deve ter no máximo 100 caracteres")
        String nome,

        // @Pattern: o texto precisa casar com a expressão regular (regex).
        // ^https?://  = começa com "http://" ou "https://" (o "s?" torna o s opcional).
        // \\S+$       = depois disso, um ou mais caracteres que não são espaço, até o fim.
        // Campo vazio (null) passa: o site é opcional.
        @Schema(description = "Endereço do site (opcional), começando com http:// ou https://", example = "https://www.kabum.com.br")
        @Size(max = 255, message = "deve ter no máximo 255 caracteres")
        @Pattern(regexp = "^https?://\\S+$", message = "deve começar com http:// ou https://")
        String site
) {

    public Loja paraEntidade() {
        Loja loja = new Loja();
        loja.setNome(nome);
        loja.setSite(site);
        return loja;
    }
}
```

```java
package com.busca_facil.backend.loja;

import io.swagger.v3.oas.annotations.media.Schema;

// DTO de saída: o que a API devolve sobre uma loja (nunca a entidade direto).
@Schema(description = "Loja cadastrada")
public record LojaResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "KaBuM") String nome,
        @Schema(example = "https://www.kabum.com.br") String site) {

    public static LojaResponse de(Loja loja) {
        return new LojaResponse(loja.getId(), loja.getNome(), loja.getSite());
    }
}
```

### 7.3 OfertaRequest e OfertaResponse

```java
package com.busca_facil.backend.oferta;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;

// O cliente manda só os IDs de produto e loja, não os objetos inteiros.
@Schema(description = "Preço observado de um produto numa loja")
public record OfertaRequest(

        @Schema(description = "Id do produto", example = "1")
        @NotNull(message = "é obrigatório")
        Long produtoId,

        @Schema(description = "Id da loja", example = "1")
        @NotNull(message = "é obrigatório")
        Long lojaId,

        @Schema(description = "Preço em reais, com até 2 casas decimais", example = "3499.90")
        @NotNull(message = "é obrigatório")
        @Positive(message = "deve ser maior que zero")
        @Digits(integer = 8, fraction = 2, message = "deve ter até 8 dígitos e 2 casas decimais")
        BigDecimal preco,

        // Opcional. Útil para cadastrar preços antigos e montar um histórico.
        // Formato no JSON: "2026-11-20T14:30:00".
        @Schema(description = "Quando o preço foi visto (opcional; sem ela, vale o momento do registro)",
                example = "2026-11-20T14:30:00")
        @PastOrPresent(message = "não pode estar no futuro")
        LocalDateTime dataColeta
) {
}
```

```java
package com.busca_facil.backend.oferta;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import io.swagger.v3.oas.annotations.media.Schema;

// Achata (flatten) o relacionamento: em vez de devolver os objetos Produto e Loja inteiros,
// devolve só o que a tela precisa. Assim o JSON fica simples e não expõe entidades.
@Schema(description = "Preço registrado, já com os nomes do produto e da loja")
public record OfertaResponse(
        @Schema(example = "10") Long id,
        @Schema(example = "1") Long produtoId,
        @Schema(example = "Notebook Lenovo IdeaPad 3") String produtoNome,
        @Schema(example = "1") Long lojaId,
        @Schema(example = "KaBuM") String lojaNome,
        @Schema(example = "https://www.kabum.com.br") String lojaSite,
        @Schema(example = "3499.90") BigDecimal preco,
        @Schema(example = "2026-11-20T14:30:00") LocalDateTime dataColeta
) {

    public static OfertaResponse de(Oferta oferta) {
        return new OfertaResponse(
                oferta.getId(),
                oferta.getProduto().getId(),
                oferta.getProduto().getNome(),
                oferta.getLoja().getId(),
                oferta.getLoja().getNome(),
                oferta.getLoja().getSite(),
                oferta.getPreco(),
                oferta.getDataColeta());
    }
}
```

O `example = "3499.90"` do preço é texto, mas o springdoc converte para o tipo do campo (`BigDecimal` vira número no JSON). O mesmo vale para a data, que aparece no formato `2026-11-20T14:30:00` que a API aceita.

---

## 8. Teste

**Arquivo novo:** `backend/src/test/java/com/busca_facil/backend/config/DocumentacaoApiTest.java` (crie a pasta `config` dentro de `src/test/java/com/busca_facil/backend/`):

```java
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
                .andExpect(jsonPath("$.info.version").value("v0.2"));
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
    void paginaDoSwaggerUiEstaNoAr() throws Exception {
        // /swagger-ui.html só redireciona (302) para a página real, /swagger-ui/index.html.
        mockMvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk());
    }
}
```

- `@SpringBootTest` sobe a aplicação **inteira** (com o H2 dos testes, sem precisar do Docker). Precisa ser assim porque o springdoc só gera o documento olhando todos os controllers juntos; um `@WebMvcTest` de um controller só não bastaria.
- `@AutoConfigureMockMvc` cria o `MockMvc`, que simula requisições HTTP sem abrir porta de rede (o mesmo dos testes de controller). No Boot 4 ele mora em `org.springframework.boot.webmvc.test.autoconfigure`.
- `jsonPath("$.paths['/lojas'].post.summary")` navega no JSON do documento: `$` é a raiz, `paths` é o mapa de rotas, `'/lojas'` vai entre colchetes e aspas porque tem `/`, e assim por diante.
- O que cada teste protege: se alguém remover o springdoc, apagar uma anotação ou quebrar o `OpenApiCustomizer`, a CI fica vermelha.

---

## 9. Rodar

### 9.1 Testes

Na pasta `backend/`:

```bash
./mvnw test        # Windows (cmd/PowerShell): mvnw.cmd test
```

Na primeira vez o Maven baixa o springdoc e as bibliotecas que ele usa (swagger-core, swagger-ui, etc.). Saída esperada no fim:

```
[INFO] Tests run: 4, Failures: 0, Errors: 0, Skipped: 0 -- in com.busca_facil.backend.config.DocumentacaoApiTest
...
[INFO] Tests run: 41, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

Se aparecer `PKIX path building failed` (o problema de certificado conhecido do seu Windows), o springdoc ainda não está no `~/.m2`, então o modo offline (`-o`) não resolve; rode de novo numa rede sem o bloqueio ou use o Docker, que baixa dentro do container (passo seguinte).

### 9.2 A página

Na raiz do repositório:

```bash
docker compose up -d --build
```

- `--build` reconstrói a imagem do backend com o `pom.xml` novo (senão o Docker reutilizaria a imagem antiga, sem o springdoc).
- Espere uns 20 segundos e abra **http://localhost:8080/swagger-ui.html**.

**Sem Docker** (por exemplo, com o Docker Desktop fechado), dá para subir a API com o H2 em memória dos testes, só para ver a página:

```bash
cd backend
./mvnw spring-boot:run -Dspring-boot.run.useTestClasspath=true "-Dspring-boot.run.arguments=--spring.datasource.url=jdbc:h2:mem:demo;MODE=MySQL --spring.datasource.username=sa --spring.datasource.password= --spring.jpa.hibernate.ddl-auto=create-drop"
```

- `useTestClasspath=true` coloca as dependências de teste (o H2) no classpath. Só isso não basta: o `application.properties` principal ainda vence, e a aplicação tentaria o MySQL.
- Os argumentos `--spring...` sobrescrevem a URL, o usuário e a senha do banco, apontando para o H2. Os dados somem ao parar (`Ctrl+C`).

Você deve ver:

- No topo, **Busca Fácil API**, com as etiquetas `v0.2` e `OAS 3.1` (a versão da especificação OpenAPI usada), a descrição em lista e o link `/v3/api-docs`.
- Três seções: **Lojas**, **Ofertas e preços**, **Produtos**, cada rota com seu resumo.
- No fim, **Schemas**: os DTOs e o `Erro`.

### 9.3 Testar uma rota pela página

1. Abra **POST /lojas** e clique em **Try it out**. O corpo já vem com o exemplo `{"nome": "KaBuM", "site": "https://www.kabum.com.br"}`.
2. Clique em **Execute**. Em *Server response*, você vê o `curl` equivalente, o código **201**, o JSON com o `id` e o cabeçalho `location: http://localhost:8080/lojas/1`.
3. Clique em **Execute** de novo. Agora vem **409**, com `"title": "Conflito"`, exatamente como a seção *Responses* documenta.
4. Abra **GET /lojas/{id}**, Try it out, digite `99` e execute: **404** com o JSON de erro.

Isso é uma ótima demonstração para a apresentação: o mesmo documento descreve a API e permite testá-la, sem Postman.

O documento bruto está em **http://localhost:8080/v3/api-docs**. Ele pode ser importado no Postman ou no Insomnia (opção *Import > OpenAPI*), que criam uma coleção com todas as rotas.

---

## 10. Documentar

Seguindo o fluxo do projeto (componente + testes + documento no mesmo commit):

1. **Arquivo novo** `docs/swagger.md`: explica os conceitos, as anotações, o `OpenApiConfig`, como usar a página (com as saídas observadas), o teste e os problemas comuns.
2. **README.md**, quatro mudanças pequenas:
   - em *Tecnologias > Back-end*, a linha `- springdoc-openapi (Swagger UI: documentação interativa da API)`;
   - em *Como rodar*, item 3, a frase com os endereços `/swagger-ui.html` e `/v3/api-docs`;
   - antes de "Detalhes e exemplos em", a frase que aponta para o Swagger UI;
   - na tabela *Documentação*, a linha do `docs/swagger.md`.
3. **docs/CHANGELOG.md**: em *[Não lançado]*, uma seção *Adicionado* com o Swagger, o teste novo e o documento.
4. **CLAUDE.md**: cita o `OpenApiConfig`, o `docs/swagger.md`, a regra de manter as anotações ao mexer em rotas/DTOs e o novo total de testes (41).

---

## 11. Commit

Na raiz do repositório:

```bash
git status
git add backend/pom.xml backend/src README.md CLAUDE.md docs/CHANGELOG.md docs/swagger.md
git commit -m "feat: documenta a API com Swagger/OpenAPI (springdoc)"
git push -u origin feature/swagger
```

- `git status`: lista o que mudou. Devem aparecer os 14 arquivos alterados (9 classes, `pom.xml`, `application.properties`, `README.md`, `CLAUDE.md`, `CHANGELOG.md`) e os 3 novos (`OpenApiConfig.java`, `DocumentacaoApiTest.java`, `docs/swagger.md`). Confira que o `.env` **não** aparece (ele é ignorado pelo `.gitignore`).
- `git add ...`: coloca esses arquivos na **área de preparação** (*staging*), ou seja, escolhe o que entra no próximo commit.
- `git commit -m "..."`: grava um ponto na história com essas mudanças. O prefixo `feat:` segue o Conventional Commits (nova funcionalidade).
- `git push -u origin feature/swagger`: envia a branch para o GitHub. O `-u` liga a branch local à remota, para os próximos `git push` funcionarem sem argumentos.

Depois, no GitHub, abra o **Pull Request** de `feature/swagger` para `desenvolvimento`. A CI vai rodar os 41 testes; com ela verde, faça o merge.

---

## 12. Problemas

| Sintoma | Causa | Solução |
|---|---|---|
| `/swagger-ui.html` responde 302 | É só um redirecionamento para `/swagger-ui/index.html` | Normal; o navegador segue sozinho |
| A aplicação não sobe, com erro citando `springdoc` ou `NoSuchMethodError` | Versão do springdoc incompatível com o Boot | Boot 4 → springdoc 3.x; Boot 3 → springdoc 2.x |
| A página abre, mas sem as descrições novas | Imagem Docker antiga | `docker compose up -d --build` |
| Sucesso aparece como `*/*` | Falta `springdoc.default-produces-media-type` | Conferir o passo 4 |
| Erros mostram o DTO de sucesso no corpo | O `OpenApiCustomizer` não está sendo carregado | Conferir `@Configuration` e `@Bean` no `OpenApiConfig` e o pacote `config` |
| `cannot find symbol: Operation` | Import faltando | Os imports vêm de `io.swagger.v3.oas.annotations...` (não de `io.swagger.v3.oas.models`, que é o do `OpenApiConfig`) |
