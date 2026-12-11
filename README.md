# Busca Fácil

Plataforma de busca e comparação de preços de produtos.

## Objetivo

O Busca Fácil é um projeto de estudo desenvolvido com o objetivo de aplicar conceitos de desenvolvimento de software, desenvolvimento web, APIs REST, bancos de dados e arquitetura de sistemas.

A plataforma permitirá pesquisar produtos e comparar preços oferecidos por diferentes lojas.

## Tecnologias

### Back-end
- Java 25
- Spring Boot 4.1 (Spring Web MVC, Spring Data JPA, Bean Validation)
- Spring Security (OAuth2 Resource Server): login com token JWT e senhas com hash BCrypt
- Hibernate (JPA)
- Lombok
- springdoc-openapi (Swagger UI: documentação interativa da API)
- Maven (via Maven Wrapper)

### Banco de dados
- MySQL 8 (em container Docker)
- H2 em memória (somente nos testes)

### Testes
- JUnit 5, Mockito, AssertJ, MockMvc

### Infraestrutura
- Docker e Docker Compose

### Front-end
- React 19
- TypeScript
- Vite 8 (servidor de desenvolvimento com proxy para a API)

## Como rodar

Pré-requisitos: [Docker Desktop](https://www.docker.com/products/docker-desktop/). Para rodar fora do Docker ou executar os testes, também é preciso o JDK 25.

1. Crie o arquivo `.env` a partir do modelo e preencha as senhas e a chave `JWT_SEGREDO` (32+ caracteres; gere uma com `openssl rand -base64 48`):
   ```bash
   cp .env.example .env
   ```
2. Suba o banco e a API:
   ```bash
   docker compose up -d --build
   ```
3. A API fica disponível em `http://localhost:8080` (ex.: `/produtos`, `/lojas`). A documentação interativa (Swagger UI) fica em `http://localhost:8080/swagger-ui.html` e o documento OpenAPI em `http://localhost:8080/v3/api-docs`.

4. (Opcional) Abra a interface web, com o backend no ar:
   ```bash
   cd frontend
   npm install    # só na primeira vez
   npm run dev    # http://127.0.0.1:5173
   ```

Rodar os testes (não precisam do Docker):
```bash
cd backend
./mvnw test        # Windows (cmd/PowerShell): mvnw.cmd test
```

## API (v0.3)

Leitura (`GET`) é livre. Criar, alterar e remover exigem login: envie o token de `POST /auth/login` no cabeçalho `Authorization: Bearer <token>` (sem ele, **401**).

| Método | Rota | Descrição |
|---|---|---|
| `GET` | `/produtos` | Lista todos os produtos |
| `GET` | `/produtos?nome=texto` | Pesquisa por parte do nome |
| `GET` | `/produtos/{id}` | Busca um produto |
| `POST` | `/produtos` | Cria um produto |
| `PUT` | `/produtos/{id}` | Atualiza um produto |
| `DELETE` | `/produtos/{id}` | Remove um produto (409 se tiver preços registrados) |
| `GET` | `/lojas` | Lista as lojas em ordem alfabética |
| `GET` | `/lojas/{id}` | Busca uma loja |
| `POST` | `/lojas` | Cria uma loja (409 se o nome já existe) |
| `PUT` | `/lojas/{id}` | Atualiza uma loja |
| `DELETE` | `/lojas/{id}` | Remove uma loja (409 se tiver preços registrados) |
| `POST` | `/ofertas` | Registra um preço observado (produto, loja, preço, data opcional) |
| `GET` | `/ofertas/{id}` | Busca uma oferta |
| `DELETE` | `/ofertas/{id}` | Remove um preço digitado errado |
| `GET` | `/produtos/{id}/precos` | **Comparação**: preço atual de cada loja, do menor para o maior |
| `GET` | `/produtos/{id}/ofertas` | **Histórico**: todas as coletas, da mais recente para a mais antiga |
| `POST` | `/auth/cadastro` | Cria uma conta (409 se o e-mail já existe) |
| `POST` | `/auth/login` | Entra e recebe o token JWT (401 se e-mail ou senha estiverem errados) |
| `GET` | `/auth/eu` | Dados do usuário logado (exige token) |

Todas as rotas também estão documentadas, com exemplos e botão **Try it out**, no Swagger UI (`/swagger-ui.html`).

Detalhes e exemplos em [`docs/produto-controller.md`](docs/produto-controller.md), [`docs/loja.md`](docs/loja.md), [`docs/oferta.md`](docs/oferta.md) e [`docs/autenticacao.md`](docs/autenticacao.md).

## Funcionalidades

- [x] Cadastro de produtos (v0.1)
- [x] Pesquisa de produtos (v0.1)
- [x] Cadastro de lojas (v0.2)
- [x] Cadastro de ofertas (v0.2)
- [x] Comparação de preços (v0.2)
- [x] Exibição do menor preço (v0.2)
- [x] Histórico de preços (v0.2)
- [x] Cadastro de usuários e login (v0.3)
- [ ] Favoritos (v0.4)

## Documentação

| Documento | Conteúdo |
|---|---|
| [`docs/autenticacao.md`](docs/autenticacao.md) | Usuários e login: Spring Security, JWT e BCrypt (v0.3) |
| [`docs/v0.2.md`](docs/v0.2.md) | **Visão completa da v0.2**: lojas, comparação e histórico de preços; como rodar e usar |
| [`docs/v0.1.md`](docs/v0.1.md) | **Visão completa da v0.1**: funcionalidades, componentes, tecnologias e como usar |
| [`docs/swagger.md`](docs/swagger.md) | Documentação da API com Swagger/OpenAPI (springdoc) |
| [`docs/frontend.md`](docs/frontend.md) | Guia passo a passo do frontend (React + Vite) |
| [`docs/arquitetura.md`](docs/arquitetura.md) | Arquitetura em camadas e organização do código |
| [`docs/modelo-dados.md`](docs/modelo-dados.md) | Modelo de dados planejado por versão |
| [`docs/CHANGELOG.md`](docs/CHANGELOG.md) | Histórico de mudanças por versão |
| [`docs/docker-banco-e-testes.md`](docs/docker-banco-e-testes.md) | Docker, configuração do banco e testes com H2 |
| [`docs/entidade-produto.md`](docs/entidade-produto.md) | Entidade JPA `Produto` |
| [`docs/produto-repository.md`](docs/produto-repository.md) | `ProdutoRepository` e Spring Data JPA |
| [`docs/produto-service.md`](docs/produto-service.md) | `ProdutoService` e regras de negócio |
| [`docs/produto-controller.md`](docs/produto-controller.md) | `ProdutoController` e guia de uso da API |
| [`docs/loja.md`](docs/loja.md) | Loja: nome único, validação do site, 409 (v0.2) |
| [`docs/oferta.md`](docs/oferta.md) | Oferta: `@ManyToOne`, `@EntityGraph`, comparação e histórico de preços (v0.2) |

## Status

🚧 Em desenvolvimento. **v0.1 e v0.2 concluídas; v0.3 (usuários e login com JWT) implementada.**
