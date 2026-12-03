# Oferta: comparação e histórico de preços (v0.2)

Uma **oferta** é **uma observação de preço**: "o produto X custava R$ Y na loja Z no momento W". Cada nova coleta gera uma **nova linha**; nada é sobrescrito. Por isso a própria tabela `oferta` **já é o histórico** de preços, sem precisar de uma tabela extra.

Com ofertas, a API passa a responder duas perguntas:

- **Comparação** (`GET /produtos/{id}/precos`): qual o preço **atual** de cada loja, do menor para o maior?
- **Histórico** (`GET /produtos/{id}/ofertas`): quais foram todos os preços registrados, do mais recente para o mais antigo?

```
backend/src/main/java/com/busca_facil/backend/
├── config/
│   └── RelogioConfig.java              fornece o Clock (relógio) como bean
└── oferta/
    ├── Oferta.java                      entidade (tabela oferta, 2 FKs)
    ├── OfertaRepository.java            consultas com @EntityGraph
    ├── OfertaService.java               registrar, histórico, comparação, remover
    ├── OfertaNaoEncontradaException.java
    ├── OfertaController.java            /ofertas e /produtos/{id}/...
    ├── OfertaRequest.java               DTO de entrada (só ids + preço + data)
    └── OfertaResponse.java              DTO de saída "achatado"
```

---

## 1. Modelo de dados

```
┌──────────────┐ 1        N ┌──────────────────────┐ N        1 ┌──────────────┐
│   produto    │────────────│        oferta        │────────────│     loja     │
├──────────────┤            ├──────────────────────┤            ├──────────────┤
│ id (PK)      │            │ id (PK)              │            │ id (PK)      │
│ nome         │            │ produto_id (FK)      │            │ nome (UNIQUE)│
│ descricao    │            │ loja_id (FK)         │            │ site         │
│ categoria    │            │ preco DECIMAL(10,2)  │            └──────────────┘
└──────────────┘            │ data_coleta DATETIME │
                            └──────────────────────┘
```

- **PK (chave primária):** identifica a linha (`id`).
- **FK (chave estrangeira):** coluna que guarda o `id` de uma linha de **outra** tabela. O banco garante que esse id existe: não dá para gravar uma oferta com `produto_id = 99` se o produto 99 não existe, nem apagar um produto que ainda é referenciado.

Tabela criada pelo Hibernate no MySQL (log do container):

```sql
create table oferta (id bigint not null auto_increment, data_coleta datetime(6) not null,
  preco decimal(10,2) not null, loja_id bigint not null, produto_id bigint not null, primary key (id))
alter table oferta add constraint FK... foreign key (loja_id) references loja (id)
alter table oferta add constraint FK... foreign key (produto_id) references produto (id)
```

---

## 2. Como funciona

### 2.1 `@ManyToOne`: o primeiro relacionamento do projeto

```java
@ManyToOne(fetch = FetchType.LAZY, optional = false)
@JoinColumn(name = "produto_id", nullable = false)
private Produto produto;
```

- **`@ManyToOne`:** **muitas** ofertas para **um** produto. No banco vira a coluna `produto_id` com FK. No Java, navega-se com `oferta.getProduto().getNome()`, sem escrever JOIN.
- **`@JoinColumn`:** nome da coluna FK.
- **Só um lado:** `Produto` **não** tem `List<Oferta>` (`@OneToMany`). As consultas partem sempre da oferta; o relacionamento unidirecional é mais simples e evita carregar listas enormes sem querer.
- **`FetchType.LAZY`** (preguiçoso): ao ler uma oferta, o Hibernate **não** lê o produto e a loja na hora; põe um **proxy** (objeto "casca") que só vai ao banco quando um getter é chamado. O padrão do `@ManyToOne` é `EAGER` (lê sempre), o que gera consultas desnecessárias.

### 2.2 `@EntityGraph` e a `LazyInitializationException`

O projeto usa `spring.jpa.open-in-view=false`: a conexão com o banco só existe **dentro** dos métodos `@Transactional` do service. O controller monta o `OfertaResponse` **depois**, fora da transação, chamando `oferta.getLoja().getNome()`. Com LAZY, a loja seria um proxy vazio tentando ir ao banco sem conexão:

```
LazyInitializationException: could not initialize proxy - no Session
```

A solução está no repository:

```java
@EntityGraph(attributePaths = {"produto", "loja"})
List<Oferta> findByProdutoIdOrderByDataColetaDesc(Long produtoId);

@Override
@EntityGraph(attributePaths = {"produto", "loja"})
Optional<Oferta> findById(Long id);
```

`@EntityGraph` diz ao Hibernate: "nesta consulta, traga produto e loja junto", num **único** `SELECT ... JOIN produto ... JOIN loja`. Isso também evita o **problema N+1** (1 consulta para a lista + 1 para cada item). O `findById` herdado é sobrescrito só para receber o mesmo `@EntityGraph`.

No nome `findByProdutoIdOrderByDataColetaDesc`, `ProdutoId` significa "o `id` do campo `produto`": o Spring Data navega pelo relacionamento e gera `where produto_id = ? order by data_coleta desc`.

### 2.3 `BigDecimal` e `LocalDateTime`

- **`BigDecimal preco`:** número decimal **exato**. `double` erra centavos (`0.1 + 0.2 = 0.30000000000000004`). No banco, `precision = 10, scale = 2` vira `DECIMAL(10,2)`: até 99.999.999,99.
- **`LocalDateTime dataColeta`:** data e hora **sem fuso horário** (`2026-11-20T10:00:00`). No MySQL, `DATETIME`. No JSON, texto no formato ISO 8601.

### 2.4 `Clock` injetável (`config/RelogioConfig`)

O service precisa saber "que horas são agora" (para registrar a coleta sem data e para recusar datas futuras). Se chamasse `LocalDateTime.now()` direto, o teste não saberia o valor esperado. Então ele recebe um `java.time.Clock` pelo construtor:

```java
@Configuration
public class RelogioConfig {
    @Bean
    public Clock relogio() { return Clock.systemDefaultZone(); }
}
```

- **`@Configuration` + `@Bean`:** `Clock` é uma classe do Java, não dá para anotá-la com `@Service`. O Spring chama o método `@Bean` na inicialização e guarda o objeto devolvido como bean injetável.
- No teste, usa-se `Clock.fixed(...)`: um relógio **parado** num instante conhecido.

### 2.5 Service: regras

| Método | Regra |
|---|---|
| `registrar(produtoId, lojaId, preco, dataColeta)` | reusa `produtoService.buscarPorId` e `lojaService.buscarPorId` (404 se não existirem); preço > 0 (400); data não pode estar no futuro (400); sem data = **agora** (sem frações de segundo) |
| `buscarPorId(id)` | 404 se não existir |
| `historico(produtoId)` | 404 se o produto não existe (e não `[]`); lista da mais recente para a mais antiga |
| `compararPrecos(produtoId)` | a oferta **mais recente de cada loja**, ordenada do menor para o maior preço |
| `remover(id)` | 404 se não existir. **Não há "atualizar oferta"**: o histórico é *append-only* (só cresce); preço errado se remove e registra de novo |

O preço também é validado no service (além do DTO) porque o service pode ser chamado por outros caminhos no futuro (um coletor automático), que não passam pelo `@Valid`.

**Comparação com Streams**, passo a passo:

```
histórico (mais recente primeiro):
  Kabum   R$ 4.299,90  03/12
  Amazon  R$ 4.150,50  25/11
  Kabum   R$ 3.999,00  20/11   <- preço antigo da Kabum

Collectors.toMap por id da loja, mantendo o PRIMEIRO visto (= o mais recente):
  Kabum  -> R$ 4.299,90
  Amazon -> R$ 4.150,50

sorted(Comparator.comparing(Oferta::getPreco)):
  Amazon  R$ 4.150,50   <- menor preço
  Kabum   R$ 4.299,90
```

```java
var maisRecentePorLoja = historico.stream()
        .collect(Collectors.toMap(
                oferta -> oferta.getLoja().getId(),   // chave
                oferta -> oferta,                     // valor
                (primeira, repetida) -> primeira,     // chave repetida: fica a primeira
                LinkedHashMap::new));                 // mapa que preserva a ordem
return maisRecentePorLoja.values().stream()
        .sorted(Comparator.comparing(Oferta::getPreco))
        .toList();
```

### 2.6 Regra "não remover com preços" em Produto e Loja

`ProdutoService` e `LojaService` passaram a receber o `OfertaRepository` e, no `remover`, lançam `IllegalStateException` (→ **409**) se houver ofertas (`existsByProdutoId` / `existsByLojaId`). Sem isso, a FK faria o MySQL recusar o `DELETE` e a API devolveria 500.

> **Dependência circular?** `OfertaService` depende de `ProdutoService`; `ProdutoService` depende de `OfertaRepository` (não de `OfertaService`). Não há ciclo entre beans.

### 2.7 DTOs

`OfertaRequest` (o cliente manda só **ids**, não objetos inteiros):

| Campo | Validações |
|---|---|
| `produtoId`, `lojaId` | `@NotNull` |
| `preco` | `@NotNull`, `@Positive` (> 0), `@Digits(integer = 8, fraction = 2)` (casa com `DECIMAL(10,2)`; `10.999` é recusado) |
| `dataColeta` | opcional; `@PastOrPresent` (nunca no futuro). Formato `"2026-11-20T14:30:00"` |

`OfertaResponse` é **achatado** (*flatten*): em vez de `{"produto": {...}, "loja": {...}}`, traz `produtoNome`, `lojaNome`, `lojaSite` no mesmo nível. A tela recebe pronto o que mostra e a API não expõe entidades.

### 2.8 Controller e recursos aninhados

O `OfertaController` não tem `@RequestMapping` na classe porque usa dois prefixos:

- `/ofertas/...`: a oferta em si;
- `/produtos/{id}/ofertas` e `/produtos/{id}/precos`: **recursos aninhados**, que se leem como "as ofertas **do produto** 5". Não conflitam com o `ProdutoController`: o Spring escolhe o método pela rota completa.

---

## 3. Como usar (rotas)

| Método | Rota | O que faz | Respostas |
|---|---|---|---|
| `POST` | `/ofertas` | Registra um preço observado | 201 + `Location`, 400, 404 |
| `GET` | `/ofertas/{id}` | Uma oferta | 200, 404 |
| `DELETE` | `/ofertas/{id}` | Remove um preço digitado errado | 204, 404 |
| `GET` | `/produtos/{id}/precos` | **Comparação**: preço atual de cada loja, do menor para o maior | 200, 404 |
| `GET` | `/produtos/{id}/ofertas` | **Histórico**: todas as coletas, mais recente primeiro | 200, 404 |

Exemplo completo (Git Bash, corpos em arquivos UTF-8):

```bash
H='Content-Type: application/json'
# oferta1.json: { "produtoId": 6, "lojaId": 1, "preco": 3999.00, "dataColeta": "2026-11-20T10:00:00" }
# oferta2.json: { "produtoId": 6, "lojaId": 2, "preco": 4150.50, "dataColeta": "2026-11-25T09:30:00" }
# oferta3.json: { "produtoId": 6, "lojaId": 1, "preco": 4299.90 }      (sem data = agora)
curl -i -H "$H" --data-binary @oferta1.json http://localhost:8080/ofertas
curl -i -H "$H" --data-binary @oferta2.json http://localhost:8080/ofertas
curl -i -H "$H" --data-binary @oferta3.json http://localhost:8080/ofertas
curl -s http://localhost:8080/produtos/6/precos
curl -s http://localhost:8080/produtos/6/ofertas
```

Saídas observadas no MySQL (Docker):

```text
POST /ofertas (oferta3) -> 201  Location: http://localhost:8080/ofertas/3
  {"id":3,"produtoId":6,"produtoNome":"Notebook Dell Inspiron 15 (teste v0.2)","lojaId":1,"lojaNome":"Kabum",
   "lojaSite":"https://www.kabum.com.br","preco":4299.90,"dataColeta":"2026-12-03T21:57:10"}

GET /produtos/6/precos -> 200
  [{"id":2,"lojaNome":"Amazon","preco":4150.50,"dataColeta":"2026-11-25T09:30:00",...},
   {"id":3,"lojaNome":"Kabum","preco":4299.90,"dataColeta":"2026-12-03T21:57:10",...}]
  (o preço antigo da Kabum, R$ 3.999,00, não entra: só o mais recente de cada loja)

GET /produtos/6/ofertas -> 200   ids 3, 2, 1 (mais recente primeiro)
```

Erros observados:

| Requisição | Resposta |
|---|---|
| `POST /ofertas` com `"lojaId": 9999` | **404** `"Loja não encontrada: id 9999"` |
| `POST /ofertas` com `"preco": 10.999` e `"dataColeta": "2030-01-01T00:00:00"` | **400** `"erros": {"preco": "deve ter até 8 dígitos e 2 casas decimais", "dataColeta": "não pode estar no futuro"}` |
| `GET /produtos/9999/precos` | **404** `"Produto não encontrado: id 9999"` |
| `DELETE /ofertas/1` e depois `GET /ofertas/1` | **204**, depois **404** `"Oferta não encontrada: id 1"` |
| `DELETE /produtos/6` (com preços) | **409** `"O produto tem preços registrados e não pode ser removido."` |

Ver o histórico direto no MySQL:

```sql
SELECT o.data_coleta, l.nome AS loja, o.preco
FROM oferta o JOIN loja l ON l.id = o.loja_id
WHERE o.produto_id = 6
ORDER BY o.data_coleta DESC;
```

---

## 4. Testes

| Classe | Tipo | O que verifica |
|---|---|---|
| `OfertaServiceTest` (4) | unitário, `Clock.fixed` | sem data usa "agora"; data futura → exceção sem `save`; preço zero → exceção; comparação pega o mais recente de cada loja e ordena |
| `OfertaRepositoryTest` (2) | `@DataJpaTest` (H2) | histórico ordenado e filtrado por produto, com a loja já carregada (`@EntityGraph`); `existsByProdutoId` |
| `OfertaControllerTest` (4) | `@WebMvcTest` | 201 + `Location` + JSON achatado + data ISO; preço negativo → 400 `erros.preco`; comparação; produto inexistente → 404 |

No `OfertaServiceTest` o service é montado à mão num `@BeforeEach` (o `@InjectMocks` não serve porque o `Clock` não é um mock).

---

## 5. Problemas comuns

| Sintoma | Causa | Solução |
|---|---|---|
| `LazyInitializationException: could not initialize proxy - no Session` | faltou `@EntityGraph` no método do repository | seção 2.2 |
| `No qualifying bean of type 'java.time.Clock'` | falta `config/RelogioConfig` (ou está fora de `com.busca_facil.backend`) | seção 2.4 |
| `DELETE /produtos/{id}` dá 500 em vez de 409 | falta a checagem `existsByProdutoId` no `ProdutoService.remover` | seção 2.6 |
| Horário da coleta 3 h adiantado | o container roda em UTC e `LocalDateTime` não guarda fuso | limitação conhecida (ver `v0.2.md`) |
| Tabelas `loja`/`oferta` não aparecem no MySQL | subiu sem `--build` (imagem antiga) | `docker compose up -d --build` |
