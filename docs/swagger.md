# Documentação da API com Swagger (springdoc-openapi)

A API do Busca Fácil tem uma página interativa de documentação, gerada a partir do próprio código:

- **Swagger UI:** http://localhost:8080/swagger-ui.html
- **Documento OpenAPI (JSON):** http://localhost:8080/v3/api-docs

A página lista as 15 rotas em três seções (Lojas, Ofertas e preços, Produtos), com o formato de entrada e saída, exemplos prontos e os erros que cada rota pode devolver. O botão **Try it out** envia requisições de verdade para a API.

## 1. Conceitos

- **OpenAPI**: especificação (padrão aberto) para descrever uma API REST num JSON ou YAML: rotas, parâmetros, corpos, respostas e erros. É o **contrato** da API: quem consome lê o contrato em vez do código.
- **Swagger**: nome original do padrão (virou OpenAPI em 2016) e hoje o nome das ferramentas em volta dele. O **Swagger UI** é a página web que lê o documento OpenAPI e o mostra de forma navegável.
- **springdoc-openapi**: biblioteca que gera o documento OpenAPI **automaticamente** quando a aplicação sobe. Ela lê os `@RestController`, os `@GetMapping`/`@PostMapping`, os `@PathVariable`/`@RequestParam`/`@RequestBody` e os records de DTO, inclusive as validações (`@NotBlank`, `@Size`, `@Pattern`...), e também serve a página do Swagger UI.

**Por que usar:** o trabalho pede "Swagger bem documentado". O springdoc sozinho já gera uma página funcional; as **anotações** acrescentam o que ele não tem como adivinhar: resumo de cada rota, os status de erro (404, 409...) e exemplos.

## 2. As peças

| Arquivo | O que faz |
|---|---|
| `backend/pom.xml` | Dependência `org.springdoc:springdoc-openapi-starter-webmvc-ui:3.2.0` |
| `application.properties` | Endereço da página, tipo de mídia padrão e ordenação |
| `config/OpenApiConfig.java` | Título/versão/descrição da API e o corpo padrão das respostas de erro |
| Controllers | `@Tag`, `@Operation`, `@ApiResponse`, `@Parameter` |
| DTOs | `@Schema(description, example)` |
| `DocumentacaoApiTest` | Testa que o documento é gerado com o que as anotações dizem |

### 2.1 Dependência

```xml
<dependency>
    <groupId>org.springdoc</groupId>
    <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
    <version>3.2.0</version>
</dependency>
```

- `webmvc-ui` = para aplicações Spring Web MVC, com a página do Swagger UI incluída.
- A versão é obrigatória porque o springdoc não é do Spring: o `spring-boot-starter-parent` não sabe qual usar.
- **Compatibilidade:** springdoc **2.x** é para o Spring Boot 3; **3.x** é para o Boot 4 (o nosso, 4.1.1).
- Por ser um *starter*, a autoconfiguração liga tudo sozinha; não há `@Enable...`.

### 2.2 Propriedades

```properties
springdoc.swagger-ui.path=/swagger-ui.html
springdoc.default-produces-media-type=application/json
springdoc.swagger-ui.tags-sorter=alpha
springdoc.swagger-ui.operations-sorter=method
```

- `swagger-ui.path`: o endereço da página. `/swagger-ui.html` redireciona (302) para a página real, `/swagger-ui/index.html`.
- `default-produces-media-type`: sem isto, as respostas de sucesso aparecem como `*/*`.
- `tags-sorter` / `operations-sorter`: seções em ordem alfabética e rotas ordenadas por método HTTP.

Essas propriedades ficam só no `application.properties` principal. Nos testes, o `src/test/resources/application.properties` substitui o arquivo inteiro, então elas não valem lá (os testes conferem só o que vem das anotações e do `OpenApiConfig`).

### 2.3 OpenApiConfig

Fica em `config/`, ao lado do `RelogioConfig`, e define dois beans:

1. **`OpenAPI`**: o "cabeçalho" do documento (título `Busca Fácil API`, versão `v0.2`, descrição em Markdown, contato e licença).
2. **`OpenApiCustomizer`**: um gancho que roda **depois** que o springdoc montou o documento. Ele:
   - registra o esquema **`Erro`**, que descreve o JSON do `TratadorDeErros` (`title`, `status`, `detail`, `instance` e o mapa `erros` da validação). É montado à mão porque a classe `ProblemDetail` guarda os campos extras num mapa interno que o Jackson "achata" no JSON; gerado direto da classe, o esquema mostraria um campo `properties` que não existe na resposta. O campo `type` também não entra: o Spring o omite quando vale o padrão `about:blank`;
   - em toda resposta **4xx** de toda rota, define o corpo como `application/problem+json` com o esquema `Erro`. Sem isso, o springdoc mostraria o DTO de sucesso no corpo do 404, o que é falso. E os controllers não precisam repetir `@Content(...)` em cada `@ApiResponse`.

### 2.4 Anotações nos controllers

Pacote `io.swagger.v3.oas.annotations`:

| Anotação | Onde | Para quê |
|---|---|---|
| `@Tag(name, description)` | classe | Agrupa as rotas numa seção da página |
| `@Operation(summary, description)` | método | Título curto e explicação da rota |
| `@ApiResponse(responseCode, description)` | método (repetível) | Cada status que a rota devolve e por quê |
| `@Parameter(description, example)` | parâmetro | Explica um parâmetro de URL (ex.: `?nome=`) |

Exemplo (`LojaController`):

```java
@Operation(summary = "Cria uma loja", description = "O nome precisa ser único.")
@ApiResponse(responseCode = "201", description = "Loja criada")
@ApiResponse(responseCode = "400", description = "Dados inválidos (o campo `erros` diz o problema de cada campo)")
@ApiResponse(responseCode = "409", description = "Já existe uma loja com esse nome")
@PostMapping
public ResponseEntity<LojaResponse> criar(@Valid @RequestBody LojaRequest request) { ... }
```

Os status precisam ser declarados porque o springdoc não enxerga o que acontece no service: ele não sabe que `DELETE` devolve **204** (vê `ResponseEntity<Void>`) nem que nome repetido vira **409** (`IllegalStateException` → `TratadorDeErros`).

### 2.5 Anotações nos DTOs

`@Schema(description, example)` no record e em cada componente, junto das validações:

```java
@Schema(description = "Nome da loja (único)", example = "KaBuM")
@NotBlank(message = "é obrigatório")
@Size(max = 100, message = "deve ter no máximo 100 caracteres")
String nome,
```

O `example` é o valor que já vem preenchido no **Try it out**. As validações viram regras no documento (`required`, `maxLength`, `pattern`), sem anotação extra. Exemplos como `"3499.90"` (`BigDecimal`) e `"2026-11-20T14:30:00"` (`LocalDateTime`) são convertidos para o tipo do campo.

## 3. Como usar

1. Suba a API: `docker compose up -d --build` (o `--build` é necessário depois de mudar o `pom.xml`, senão o Docker reutiliza a imagem antiga sem o springdoc).
2. Abra http://localhost:8080/swagger-ui.html.
3. Em **POST /lojas**, clique em **Try it out** e **Execute**: o corpo de exemplo `{"nome": "KaBuM", "site": "https://www.kabum.com.br"}` cria a loja.
4. Execute de novo: vem **409** com o JSON de erro.
5. Em **GET /lojas/{id}**, use `99`: vem **404**.

Saídas observadas (as mesmas requisições, com `curl`):

```text
GET /swagger-ui.html         -> 302, Location: http://localhost:8080/swagger-ui/index.html
GET /swagger-ui/index.html   -> 200
POST /lojas (1ª vez)         -> 201, Location: http://localhost:8080/lojas/1
                                {"id":1,"nome":"KaBuM","site":"https://www.kabum.com.br"}
POST /lojas (2ª vez)         -> 409
                                {"detail":"Já existe uma loja com o nome \"KaBuM\".","instance":"/lojas","status":409,"title":"Conflito"}
GET /lojas/99                -> 404
                                {"detail":"Loja não encontrada: id 99","instance":"/lojas/99","status":404,"title":"Recurso não encontrado"}
GET /v3/api-docs             -> OpenAPI 3.1.0, 8 caminhos, 15 operações, 3 tags,
                                esquemas: ProdutoRequest, ProdutoResponse, LojaRequest, LojaResponse,
                                OfertaRequest, OfertaResponse, Erro
```

O JSON de `/v3/api-docs` pode ser importado no Postman ou no Insomnia (*Import > OpenAPI*) para gerar uma coleção com todas as rotas.

### Rodar sem Docker (sem MySQL)

Para só ver a página, dá para subir a API com o H2 em memória (o banco dos testes):

```bash
cd backend
./mvnw spring-boot:run -Dspring-boot.run.useTestClasspath=true "-Dspring-boot.run.arguments=--spring.datasource.url=jdbc:h2:mem:demo;MODE=MySQL --spring.datasource.username=sa --spring.datasource.password= --spring.jpa.hibernate.ddl-auto=create-drop"
```

- `useTestClasspath=true` põe as dependências de teste (o H2) no classpath.
- Os `--spring...` sobrescrevem a URL do MySQL do `application.properties` principal. Os dados somem ao parar a aplicação.

## 4. Teste

`backend/src/test/java/com/busca_facil/backend/config/DocumentacaoApiTest.java` usa `@SpringBootTest` + `@AutoConfigureMockMvc` (a aplicação inteira, com H2) e pede `/v3/api-docs`. Precisa ser a aplicação inteira porque o springdoc monta o documento olhando todos os controllers juntos; um `@WebMvcTest` não bastaria. Os 4 testes conferem:

1. título e versão da API;
2. resumo e status documentados (`POST /lojas` com 409, `DELETE /produtos/{id}` com 204, `GET /produtos/{produtoId}/precos`);
3. o esquema `Erro` e o 404 de `GET /lojas/{id}` apontando para ele em `application/problem+json`;
4. a página `/swagger-ui/index.html` respondendo 200.

Total do backend: **41 testes**.

## 5. Problemas comuns

| Sintoma | Causa | Solução |
|---|---|---|
| `/swagger-ui.html` responde 302 | Redirecionamento para `/swagger-ui/index.html` | Normal; o navegador segue sozinho |
| Aplicação não sobe, erro citando `springdoc` ou `NoSuchMethodError` | springdoc incompatível com o Boot | Boot 4 → springdoc 3.x; Boot 3 → 2.x |
| Página sem as descrições novas | Imagem Docker antiga | `docker compose up -d --build` |
| Sucesso aparece como `*/*` | Falta `springdoc.default-produces-media-type` | Conferir as propriedades |
| Erros mostram o DTO de sucesso no corpo | `OpenApiCustomizer` não carregado | Conferir `@Configuration`/`@Bean` no `OpenApiConfig` |
| `cannot find symbol: Operation` | Import errado | Anotações vêm de `io.swagger.v3.oas.annotations...`; o `OpenApiConfig` usa `io.swagger.v3.oas.models...` |
| `PKIX path building failed` no primeiro `./mvnw test` | Certificado na rede ao baixar o springdoc | O `-o` (offline) só funciona depois que o springdoc está no `~/.m2`; rode online uma vez |
