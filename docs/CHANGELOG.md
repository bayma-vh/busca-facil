# Changelog

Todas as mudanças relevantes do projeto, organizadas por versão.

O formato segue a ideia do [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/): cada versão lista o que foi **Adicionado**, **Alterado**, **Corrigido** ou **Removido**. As mensagens de commit seguem o padrão [Conventional Commits](https://www.conventionalcommits.org/pt-br/v1.0.0/) (`feat:`, `docs:`, `chore:`).

---

## [Não lançado]

### Adicionado
- **Swagger/OpenAPI** com springdoc-openapi 3.2.0: página interativa em `/swagger-ui.html` e documento em `/v3/api-docs` (mesclado no PR #9).
- **Páginas com React Router 8** no frontend: `/`, `/entrar`, `/cadastro` e `/gerenciar-lojas` (PRs #12 e #13).
- **Contas de empresa** (branch `feature/contas-empresa`): enum `Perfil` (`CLIENTE`, `EMPRESA`) no `Usuario`, escolhido no cadastro (padrão `CLIENTE`). O token JWT leva o claim `perfil`, convertido em `ROLE_EMPRESA`/`ROLE_CLIENTE`. Ver `docs/contas-empresa.md`.
- **403 "Acesso negado"** (Problem Details) quando uma conta CLIENTE tenta escrever; documentado no Swagger.
- Testes: `UsuariosDeTeste.empresa()`/`cliente()` para os `@WebMvcTest`. 60 testes no backend, 61 no frontend.

### Alterado
- Criar, alterar e remover produtos, lojas e preços passa a exigir conta **EMPRESA** (antes bastava estar logado). Contas que já existiam viram `CLIENTE`.
- O frontend esconde de visitantes e clientes o formulário de produto, Editar/Remover, o registro e a remoção de preços e o link "Lojas"; `/gerenciar-lojas` mostra "Acesso só para empresas" para clientes.

### Planejado: v0.4
- Entidade **Favorito** (usuário marca produtos).

---

## [v0.3] - 2026-12-11

Usuários e login com JWT. Branches `feature/v0.3-backend` e `feature/v0.3-frontend`.

### Adicionado
- **Usuario** (pacote `usuario/`): entidade com e-mail único (guardado em minúsculas) e `senha_hash` (BCrypt).
- **Autenticação** (pacote `auth/`): `POST /auth/cadastro`, `POST /auth/login` (devolve um JWT HS256 válido por 2 h) e `GET /auth/eu`.
- `config/SegurancaConfig` (Spring Security + OAuth2 Resource Server): leitura livre; criar, alterar e remover exigem token. CSRF desligado, sessão stateless.
- **401** no formato Problem Details, com `WWW-Authenticate: Bearer`, pelo `TratadorDeErros`.
- Swagger: botão **Authorize** e cadeado nas rotas protegidas (versão `v0.3`).
- Variável `JWT_SEGREDO` no `.env`, `.env.example` e `docker-compose.yml`.
- 12 testes novos no backend (53 no total).
- `docs/autenticacao.md`.
- Frontend: formulário **Entrar / Criar conta** (`PainelLogin`), "Olá, nome" e **Sair**; token no `localStorage`, enviado em `Authorization: Bearer`; 401 com token apaga a sessão. Proxy `/auth` no Vite. 6 testes novos (48 no total). `docs/frontend.md` seção 19.

### Alterado
- Testes `@WebMvcTest` importam o `SegurancaConfig` e usam `.with(jwt())` nas escritas.

---

## [v0.2] - 2026-12-03

Lojas, comparação de preços entre lojas e histórico de preços. Branches `feature/v0.2-backend` e `feature/v0.2-frontend`.

### Adicionado
- **Loja** (pacote `loja/`): entidade com nome único, CRUD REST em `/lojas`, validação do site com `@Pattern`.
- **Oferta** (pacote `oferta/`): cada oferta é uma observação de preço (produto, loja, preço `DECIMAL(10,2)`, data da coleta). Primeiro relacionamento `@ManyToOne` do projeto, com `FetchType.LAZY` e `@EntityGraph`.
- Rotas `POST /ofertas`, `GET /ofertas/{id}`, `DELETE /ofertas/{id}`.
- **Comparação de preços** `GET /produtos/{id}/precos`: preço mais recente de cada loja, do menor para o maior.
- **Histórico de preços** `GET /produtos/{id}/ofertas`: todas as coletas, da mais recente para a mais antiga.
- `RecursoNaoEncontradoException` (classe mãe abstrata de todos os 404) e resposta **409 Conflict** para `IllegalStateException`.
- `config/RelogioConfig`: `Clock` como bean, para testes com relógio fixo.
- Frontend: botão **Preços** em cada produto, painel com comparação (menor preço destacado), registro de preço e histórico; seção **Lojas** (listar, cadastrar, remover). Componentes `PainelPrecos` e `GerenciarLojas`.
- 20 testes novos no backend (37 no total).
- `docs/v0.2.md`: visão completa da versão (implementações, como rodar e usar).

### Alterado
- `DELETE /produtos/{id}` e `DELETE /lojas/{id}` devolvem **409** quando há preços registrados (antes do bloqueio, a FK causaria 500).
- `ProdutoNaoEncontradoException` passa a herdar de `RecursoNaoEncontradoException`.
- Proxy do Vite também repassa `/lojas` e `/ofertas` ao backend; o servidor de desenvolvimento escuta em `127.0.0.1:5173` com `strictPort`.

### Corrigido
- `TratadorDeErros` com `@Order(Ordered.HIGHEST_PRECEDENCE)`: com `spring.mvc.problemdetails.enabled=true`, o tratador padrão do Spring respondia antes e os erros de validação perdiam o mapa `erros`. Os testes agora usam a mesma propriedade para reproduzir a produção.
- `PUT /lojas/{id}` com o nome de outra loja devolvia **500** (auto-flush do Hibernate enviava o `UPDATE` antes da checagem); agora devolve **409**.

---

## [v0.1] - 2026-11-05

Primeira versão funcional do back-end: CRUD de Produto exposto como API REST.

### Adicionado
- **Esqueleto Spring Boot** (Java 25, Spring Boot 4.1) em `backend/`.
- **Docker**: `backend/Dockerfile` multi-stage (Maven → JRE) e `docker-compose.yml` com MySQL 8 + back-end.
- **Configuração do banco** em `application.properties`: importa o `.env`, URL padrão para rodar fora do Docker (`localhost:3307`) e `ddl-auto=update`.
- **Testes com H2** em memória (`src/test/resources/application.properties`), sem depender do MySQL.
- **Entidade `Produto`** (id, nome, descrição, categoria) mapeada para a tabela `produto`.
- **`ProdutoRepository`** (Spring Data JPA) com a busca `findByNomeContainingIgnoreCase`.
- **`ProdutoService`** com as regras de negócio: nome obrigatório, `trim` nos textos, `criar` ignora o id recebido, `ProdutoNaoEncontradoException`.
- **`ProdutoController`**, API REST em `/produtos`: `GET` (lista e `?nome=`), `GET /{id}`, `POST` (201 + `Location`), `PUT /{id}`, `DELETE /{id}` (204).
- **DTOs** `ProdutoRequest` (com Bean Validation) e `ProdutoResponse`.
- **`TratadorDeErros`** (`@RestControllerAdvice`): erros no formato Problem Details (RFC 9457): 404, 400 e erros de validação por campo.
- **17 testes automatizados**: contexto, repository, service (unitário e integração) e controller.
- **Documentação** em `docs/` para cada componente, mais o `CLAUDE.md`.

### Alterado
- Healthcheck do MySQL usa `127.0.0.1` (TCP) em vez de `localhost` (socket), para só indicar "pronto" quando o servidor definitivo estiver no ar.
- Container do back-end roda como usuário comum (`USER 1000`), não como root.
- `spring.jpa.open-in-view=false` e `spring.mvc.problemdetails.enabled=true`.
- README atualizado: o banco real é **MySQL** (não PostgreSQL), instruções de execução e status das funcionalidades.

### Removido
- `dockerfile` antigo da raiz (compilava um `Main.java` com `javac`, de antes do projeto usar Spring Boot).
