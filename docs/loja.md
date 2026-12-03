# Loja (v0.2)

Uma **loja** é o lugar onde um preço foi observado ("Kabum", "Amazon"...). Ela entra na v0.2 junto com a [Oferta](oferta.md): cada oferta diz "o produto X custava R$ Y **na loja Z**".

O pacote `loja/` segue **exatamente** o formato do pacote `produto/` (entidade, repository, service, controller, DTOs, exceção). Este documento foca no que é **novo** em relação a Produto. Para os conceitos básicos (entidade JPA, Spring Data, `@Transactional`, DTOs, `@Valid`), veja `entidade-produto.md`, `produto-repository.md`, `produto-service.md` e `produto-controller.md`.

```
backend/src/main/java/com/busca_facil/backend/loja/
├── Loja.java                        entidade (tabela loja)
├── LojaRepository.java              consultas (Spring Data JPA)
├── LojaService.java                 regras de negócio
├── LojaNaoEncontradaException.java  "não existe" -> 404
├── LojaController.java              API REST em /lojas
├── LojaRequest.java                 DTO de entrada (com validação)
└── LojaResponse.java                DTO de saída
```

---

## 1. Como funciona

### 1.1 Entidade `Loja`

| Campo | Coluna | Regras |
|---|---|---|
| `id` | `id BIGINT AUTO_INCREMENT` | chave primária gerada pelo banco |
| `nome` | `nome VARCHAR(100) NOT NULL UNIQUE` | obrigatório, **único** |
| `site` | `site VARCHAR(255)` | opcional |

**`@Column(unique = true)`**: o Hibernate cria um **índice UNIQUE** na coluna `nome` (no log do Docker: `alter table loja add constraint UK... unique (nome)`). O banco passa a recusar dois registros com o mesmo nome.

Se o banco já garante, por que o service também checa? Porque o erro do banco é técnico e vira **500**. O service checa antes e lança uma mensagem amigável (**409**). O índice fica como **rede de segurança** (por exemplo, se duas requisições chegarem ao mesmo tempo).

> O MySQL compara texto sem diferenciar maiúsculas (a *collation* padrão é *case-insensitive*), então o índice também barra "Kabum" e "KABUM". O service faz o mesmo com `IgnoreCase`. Já o H2 dos testes **diferencia** maiúsculas no índice: um detalhe que apareceu ao escrever o teste de integração (seção 3).

### 1.2 Repository: consultas derivadas com `And` e `Not`

```java
List<Loja> findAllByOrderByNomeAsc();                       // lista em ordem alfabética
boolean existsByNomeIgnoreCase(String nome);                 // usado ao CRIAR
boolean existsByNomeIgnoreCaseAndIdNot(String nome, Long id); // usado ao ATUALIZAR
```

O Spring Data **lê o nome do método** e gera o SQL (*derived query*):

| Método | SQL gerado (simplificado) |
|---|---|
| `findAllByOrderByNomeAsc()` | `select * from loja order by nome asc` |
| `existsByNomeIgnoreCase(n)` | `select count(*) > 0 from loja where upper(nome) = upper(?)` |
| `existsByNomeIgnoreCaseAndIdNot(n, id)` | `... where upper(nome) = upper(?) and id <> ?` |

- **`exists...`** devolve `boolean`: o banco só responde "tem ou não tem", sem trazer as linhas.
- **`And`** junta condições; **`Not`** inverte (`id <> ?`).
- **Por que `IdNot` ao atualizar:** ao editar a loja 1 mantendo o nome "Kabum", ela mesma já tem esse nome. Sem excluir o próprio id, ela "conflitaria consigo mesma".

### 1.3 Service: regras de negócio

| Método | Regra |
|---|---|
| `listarTodas()` | ordem alfabética |
| `buscarPorId(id)` | `LojaNaoEncontradaException` se não existir (→ 404) |
| `criar(loja)` | ignora o id recebido; `trim` no nome e no site; site em branco vira `null`; nome obrigatório (→ 400); **nome repetido → `IllegalStateException` (→ 409)** |
| `atualizar(id, dados)` | mesmas regras; aceita manter o próprio nome; não chama `save()` (dirty checking) |
| `remover(id)` | 404 se não existir; **409 se a loja tem preços registrados** (`ofertaRepository.existsByLojaId`) |

**Por que bloquear a remoção de loja com preços?** A tabela `oferta` tem uma chave estrangeira para `loja`. Sem a checagem, o MySQL recusaria o `DELETE` e a API responderia 500. Com a checagem, a resposta é um 409 claro. E não apagamos as ofertas junto (*cascade*) para não perder o histórico de preços por engano.

### 1.4 A ordem importa no `atualizar` (auto-flush do Hibernate)

Versão **com bug** (a do guia original):

```java
Loja existente = buscarPorId(id);
existente.setNome(dados.getNome());              // 1) altera a entidade gerenciada
...
if (repository.existsByNomeIgnoreCaseAndIdNot(...))  // 2) consulta a tabela loja
```

Ao testar `PUT /lojas/1` com o nome de outra loja no MySQL real, a resposta foi **500** (`Duplicate entry 'Amazon' for key 'loja.UK...'`), e não 409. Motivo:

- O `existente` é uma entidade **gerenciada**: o Hibernate acompanha suas mudanças.
- O modo de *flush* padrão (`AUTO`) diz: **antes de executar uma consulta numa tabela que tem mudanças pendentes, envie essas mudanças ao banco**, para que a consulta enxergue dados consistentes.
- Então o `UPDATE loja set nome='Amazon'` saiu **antes** da checagem, bateu no índice UNIQUE e virou `DataIntegrityViolationException` → 500.

Versão **corrigida**: valida e checa o nome nos **dados recebidos** e só então copia para a entidade:

```java
Loja existente = buscarPorId(id);
normalizarEValidar(dados);
if (repository.existsByNomeIgnoreCaseAndIdNot(dados.getNome(), id)) {
    throw new IllegalStateException("Já existe uma loja com o nome \"" + dados.getNome() + "\".");
}
existente.setNome(dados.getNome());
existente.setSite(dados.getSite());
return existente;
```

Lição: **valide antes de mexer em entidades gerenciadas**. O teste com Mockito não pega isso (não há Hibernate nele); só um teste de integração com banco de verdade pega (seção 3).

### 1.5 DTOs e validação do site com `@Pattern`

```java
@Size(max = 255, message = "deve ter no máximo 255 caracteres")
@Pattern(regexp = "^https?://\\S+$", message = "deve começar com http:// ou https://")
String site
```

**Expressão regular (regex)** é uma mini-linguagem para descrever padrões de texto:

| Peça | Significado |
|---|---|
| `^` | início do texto |
| `https?` | "http" com um "s" opcional (`?` = zero ou uma vez) |
| `://` | os caracteres "://" |
| `\S+` | um ou mais (`+`) caracteres que **não** são espaço |
| `$` | fim do texto |

No Java a barra invertida é escrita duas vezes numa `String` (`"\\S"`), porque `\` também é o caractere de escape do Java.

`@Pattern` **ignora `null`**: o site é opcional. Mas texto vazio `""` não é `null` e falharia no regex; por isso o frontend manda `null` quando o campo está vazio.

---

## 2. Como usar (rotas)

| Método | Rota | O que faz | Respostas |
|---|---|---|---|
| `GET` | `/lojas` | Lista em ordem alfabética | 200 |
| `GET` | `/lojas/{id}` | Uma loja | 200, 404 |
| `POST` | `/lojas` | Cria | 201 + `Location`, 400, 409 |
| `PUT` | `/lojas/{id}` | Altera | 200, 400, 404, 409 |
| `DELETE` | `/lojas/{id}` | Remove | 204, 404, 409 |

Exemplos reais (Git Bash, corpo em arquivo UTF-8; veja o aviso sobre acentos no `CLAUDE.md`):

```bash
H='Content-Type: application/json'
curl -i -H "$H" --data-binary @kabum.json http://localhost:8080/lojas
# kabum.json: { "nome": "Kabum", "site": "https://www.kabum.com.br" }
```

Saídas observadas no teste com MySQL:

```text
POST /lojas {"nome":"Kabum",...}           -> 201 {"id":1,"nome":"Kabum","site":"https://www.kabum.com.br"}
POST /lojas {"nome":"kabum"}               -> 409 {"title":"Conflito","detail":"Já existe uma loja com o nome \"kabum\"."}
POST /lojas {"nome":"Loja X","site":"www.x.com"}
                                           -> 400 {"title":"Dados inválidos","erros":{"site":"deve começar com http:// ou https://"}}
PUT  /lojas/1 {"nome":"Amazon"}            -> 409 {"detail":"Já existe uma loja com o nome \"Amazon\"."}   (500 antes da correção)
DELETE /lojas/2  (loja com preços)         -> 409 {"detail":"A loja tem preços registrados e não pode ser removida."}
GET /lojas                                 -> 200 [{"id":2,"nome":"Amazon",...},{"id":1,"nome":"Kabum",...}]
```

---

## 3. Testes

| Classe | Tipo | O que verifica |
|---|---|---|
| `LojaServiceTest` (4) | unitário (Mockito) | `trim` e site em branco → `null`; nome repetido → `IllegalStateException` sem `save`; atualizar mantendo o próprio nome; remover loja com ofertas → exceção sem `delete` |
| `LojaControllerTest` (4) | `@WebMvcTest` | 201 + `Location`; site inválido → 400 com `erros.site`; nome repetido → 409; inexistente → 404 |
| `LojaServiceIntegracaoTest` (1) | `@DataJpaTest` + `@Import(LojaService)` | renomear para o nome de outra loja → `IllegalStateException` (409) e a loja **não** muda; reproduz o bug do auto-flush |

```bash
cd backend
./mvnw test -Dtest='Loja*'
```

---

## 4. Problemas comuns

| Sintoma | Causa | Solução |
|---|---|---|
| `PUT /lojas/{id}` com nome repetido devolve 500 | checagem feita depois de alterar a entidade (auto-flush) | seção 1.4 |
| `POST /lojas` com site vazio dá 400 | o cliente mandou `""` em vez de `null` | mande `null` ou omita o campo |
| `DELETE /lojas/{id}` dá 409 | a loja tem ofertas | remova as ofertas antes (`DELETE /ofertas/{id}`) |
