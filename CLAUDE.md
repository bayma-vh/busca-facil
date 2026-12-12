# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Regras do usuário (prioridade máxima)

- **Responda sempre em português (Brasil).**
- **Projeto de estudo: explique tudo.** Ao usar ou mencionar qualquer termo, ferramenta, tecnologia ou comando, explique **o que é**, **como funciona** e **por que usar** neste contexto. Isso vale também para cada comando executado no terminal.
- **Nunca faça `git push` sem pedido explícito.** Commits seguem o fluxo abaixo.

## Fluxo de trabalho por componente

Quando o usuário pedir o próximo componente, siga este modelo:
1. **Implementar** o componente com seus testes; rodar `./mvnw test` e, quando fizer sentido, testar no Docker (`docker compose up -d --build` + requisições reais).
2. **Documentar** em `docs/<componente>.md`, em linguagem clara e detalhada: como funciona (conceitos, anotações, fluxo) e como usar (exemplos reais, saídas observadas, problemas comuns). Atualizar este CLAUDE.md se o estado do projeto mudar.
3. **Commitar** (autorizado nesse fluxo): um commit por componente, código + testes + documento juntos, mensagem Conventional Commits em português (`feat:`, `docs:`, `chore:`), coerente com a branch atual. Mudanças pendentes de outro assunto vão em commit separado. **Não fazer push** sem pedido.

## Sobre o projeto

Busca Fácil: plataforma de busca e comparação de preços de produtos entre lojas. É um projeto de estudo (APIs REST, banco de dados, arquitetura). Fase atual: **v0.3 implementada** nas branches `feature/v0.3-backend` e `feature/v0.3-frontend` (v0.1, v0.2 e o Swagger já estão em `desenvolvimento`). Backend: pacotes `produto/` (CRUD em `/produtos`), `loja/` (CRUD em `/lojas`, nome único) e `oferta/` (`/ofertas`, comparação `GET /produtos/{id}/precos`, histórico `GET /produtos/{id}/ofertas`), mais `config/RelogioConfig` (bean `Clock`) e `config/OpenApiConfig` (Swagger/springdoc 3.2.0: página `/swagger-ui.html`, documento `/v3/api-docs`; toda resposta 4xx documentada com o esquema `Erro`). Ao criar ou mudar rotas e DTOs, mantenha as anotações `@Tag`/`@Operation`/`@ApiResponse`/`@Schema` (ver `docs/swagger.md`). Oferta tem `@ManyToOne` LAZY para Produto e Loja; o `OfertaRepository` usa `@EntityGraph` para evitar `LazyInitializationException` (com `open-in-view=false`). Histórico é append-only (sem atualizar oferta). v0.3: pacotes `usuario/` (entidade com e-mail único em minúsculas e `senha_hash` BCrypt) e `auth/` (`POST /auth/cadastro`, `POST /auth/login` → JWT HS256 de 2 h, `GET /auth/eu`), mais `config/SegurancaConfig` (Spring Security + OAuth2 Resource Server: GET livre, escrita exige token, CSRF off, stateless). O 401 sai pelo `TratadorDeErros` (o `AuthenticationEntryPoint` repassa ao `HandlerExceptionResolver`). A regra de cadeado do `OpenApiConfig` repete a do `SegurancaConfig`: mude as duas juntas. Contas de empresa (branch `feature/contas-empresa`, ver `docs/contas-empresa.md`): `Usuario` tem `perfil` (enum `usuario/Perfil`: `CLIENTE` primeiro, `EMPRESA`; `@Enumerated(STRING)`, padrão `CLIENTE`), escolhido no cadastro; o JWT leva o claim `perfil`, que o bean `JwtAuthenticationConverter` do `SegurancaConfig` vira `ROLE_<perfil>`. Escrita em `/produtos`, `/lojas`, `/ofertas` exige `hasRole("EMPRESA")` (conta CLIENTE → 403 "Acesso negado" pelo `TratadorDeErros`, via `AccessDeniedHandler`); `/auth/eu` exige só login. Próximo marco: v0.4 (Favorito).

Arquitetura em camadas: Controller (HTTP ↔ DTO, `@Valid`) → Service (regras de negócio, `@Transactional`, injeção por construtor; `atualizar` usa dirty checking, sem `save`) → Repository (Spring Data JPA). Exceções de negócio são `RuntimeException` e viram HTTP no `erro/TratadorDeErros` (`@RestControllerAdvice` com `@Order(HIGHEST_PRECEDENCE)`, formato `ProblemDetail`/RFC 9457): subclasses de `erro/RecursoNaoEncontradoException` → 404; `IllegalArgumentException` → 400; `IllegalStateException` → 409 (nome de loja repetido, remover produto/loja com preços); validação → 400 com mapa `erros` por campo. Ao atualizar, valide/cheque conflitos **antes** de alterar a entidade gerenciada (senão o auto-flush do Hibernate envia o UPDATE antes da checagem). Nunca expor a entidade na API; usar DTOs. Organização por funcionalidade: cada entidade tem seu pacote; os pacotes `erro/` e `config/` são compartilhados.

Padrão de testes: unitário do service com Mockito (`@ExtendWith(MockitoExtension.class)`, sem Spring); repository e integração com `@DataJpaTest` (+ `@Import` do service); controller com `@WebMvcTest` + `MockMvc` + `@MockitoBean`. No Boot 4 os pacotes mudaram: `org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest`, `org.springframework.boot.jpa.test.autoconfigure.TestEntityManager`, `org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest`, `org.springframework.test.context.bean.override.mockito.MockitoBean` (o antigo `@MockBean` não existe). Desde a v0.3, todo `@WebMvcTest` precisa de `@Import(SegurancaConfig.class)`; nas escritas use `.with(empresa())` (ou `.with(cliente())` para testar o 403) de `config/UsuariosDeTeste`, nunca `.with(jwt())` puro (só tem `SCOPE_read` e daria 403).

- `backend/`: API em Java 25 + Spring Boot 4.1 (Web MVC, Data JPA, Validation, Lombok), pacote base `com.busca_facil.backend`.
- `frontend/`: SPA em React 19 + TypeScript + Vite 8. Faz busca e CRUD de produtos, painel de preços (comparação, registro, histórico) e gestão de lojas, consumindo a API via proxy (`/produtos`, `/lojas`, `/ofertas`, `/auth` -> `localhost:8080`). Desde a v0.3 tem login; a sessão (token JWT) fica no `localStorage` e o `api.ts` envia `Authorization: Bearer` em toda requisição. Desde as páginas (branch `feature/paginas-frontend`), usa React Router 8 (`BrowserRouter` no `main.tsx`, rotas no `App`, `Layout` com menu, `RotaProtegida`): `/` (produtos), `/entrar`, `/cadastro` (cadastro de usuário) e `/gerenciar-lojas` (exige login); páginas ficam em `src/paginas/`. Endereços de página não podem começar com os prefixos do proxy (`/produtos`, `/lojas`, `/ofertas`, `/auth`), senão um F5 mostra o JSON da API. Com as contas de empresa, `ehEmpresa(sessao)` (`api.ts`) decide o `podeEditar` do `App`: formulário de produto, Editar/Remover, registro/remoção de preço e o link Lojas só aparecem para EMPRESA; `RotaProtegida exigirEmpresa` mostra "Acesso só para empresas" a clientes. 61 testes Vitest. O dev server escuta em `127.0.0.1:5173` (`strictPort`). Lista de lojas mora no `App` (estado elevado).
- `docs/frontend.md`: guia passo a passo da criação e funcionamento do frontend (seção 18 = v0.2, seção 19 = v0.3/login, seção 20 = páginas com React Router).
- `docs/v0.2.md`: visão completa da v0.2 (implementações, como rodar e usar); `docs/v0.1.md` é o equivalente da v0.1.
- `docs/loja.md`, `docs/oferta.md`: componentes da v0.2.
- `docs/autenticacao.md`: usuários e login (v0.3).
- `docs/contas-empresa.md`: perfis CLIENTE e EMPRESA (só empresa altera o catálogo; 401 vs 403).
- `docs/swagger.md`: documentação da API com Swagger/OpenAPI (springdoc).
- `docs/modelo-dados.md`: modelo de dados planejado e em qual versão cada entidade entra. Produto (v0.1), Loja e Oferta (v0.2), Usuario (v0.3), Favorito (v0.4). Siga esse roteiro ao criar entidades.
- O README cita PostgreSQL, mas **o banco usado de fato é MySQL 8** (docker-compose + `mysql-connector-j`).

## Fluxo de branches

- Branch principal / alvo de PRs: `desenvolvimento`.
- Uma branch por versão e camada, criada a partir de `desenvolvimento` (ex.: `feature/v0.1-backend`, `feature/v0.1-frontend`, já mescladas). A v0.2 está em `feature/v0.2-backend` e `feature/v0.2-frontend` (esta criada a partir da do backend, porque a API nova ainda não foi mesclada).

## Comandos

Os comandos Maven rodam dentro de `backend/`, pelo Maven Wrapper. No Windows, use `mvnw.cmd`.

```bash
cd backend
./mvnw spring-boot:run                      # roda a API local (porta 8080)
./mvnw clean package                        # compila e gera o .jar em target/
./mvnw test                                 # roda todos os testes
./mvnw test -Dtest=BackendApplicationTests  # roda uma classe de teste
./mvnw test -Dtest=BackendApplicationTests#contextLoads  # roda um único método
```

Os comandos do frontend rodam dentro de `frontend/` com npm (ou `npm.cmd` no PowerShell do Windows):

```bash
cd frontend
npm install    # baixa dependências
npm run dev    # roda o servidor de desenvolvimento na porta 5173
npm run lint   # checa boas práticas com oxlint
npm run build  # checa tipos com TypeScript (tsc) e gera build em dist/
```

Docker (na raiz do repositório):

```bash
docker compose up -d mysql        # sobe só o MySQL (para rodar a API pela IDE ou pelo mvnw)
docker compose up -d --build      # sobe MySQL + backend em containers
docker compose down               # para tudo (o volume mysql_data guarda os dados)
```

O frontend não roda em container; para usá-lo, rode `npm run dev` com o backend ativo na porta 8080.

Linter: só no frontend (`npm run lint`, oxlint). O backend não tem linter configurado.

Particularidades deste ambiente (Windows):
- O Maven pode falhar ao baixar plugins/dependências (`PKIX path building failed`, certificado). Se o necessário já está em `~/.m2`, use `./mvnw -o test` (offline).
- Ao testar a API com `curl -d` no Git Bash, acentos chegam fora de UTF-8 (`Invalid UTF-8 middle byte` → 400). Envie o corpo de um arquivo UTF-8 com `--data-binary @arquivo.json`. O PowerShell 5.1 exibe respostas com acento errado (`Ã¡`), mas os dados estão corretos.

## Configuração e banco de dados (como as peças se conectam)

- As credenciais ficam no `.env` da raiz, que o Git ignora: `MYSQL_ROOT_PASSWORD`, `DB_USER`, `DB_PASSWORD` e `JWT_SEGREDO` (chave dos tokens, 32+ caracteres; o teste usa uma fixa no properties de teste). O `docker-compose.yml` lê esse arquivo.
- `application.properties` **também importa o `.env`** via `spring.config.import`, tentando `.env` e `../.env`, porque a aplicação pode rodar a partir da raiz ou de `backend/`. Assim a API rodando fora do Docker usa as mesmas credenciais.
- A URL do banco tem dois modos:
  - **Fora do Docker:** padrão `localhost:3307`, a porta do MySQL do compose exposta no host.
  - **Dentro do Docker:** o compose define `SPRING_DATASOURCE_URL` apontando para `mysql:3306`, e essa variável sobrescreve o padrão.
- `spring.jpa.hibernate.ddl-auto=update`: o Hibernate cria e altera as tabelas a partir das classes `@Entity`. Não há migrations (Flyway/Liquibase).
- `spring.jpa.open-in-view=false` (acesso ao banco só dentro das transações do service) e `spring.mvc.problemdetails.enabled=true` (erros padrão do Spring também em Problem Details).
- Testes **não usam o MySQL**: `backend/src/test/resources/application.properties` substitui o principal (vem antes no classpath) e aponta para o H2 em memória (`MODE=MySQL`, `ddl-auto=create-drop`). Ele repete `spring.mvc.problemdetails.enabled=true` para os testes reproduzirem o tratador de erros de produção. O `.env` não é importado nos testes. `./mvnw test` funciona sem Docker (60 testes desde as contas de empresa). Atenção: o índice UNIQUE do H2 diferencia maiúsculas; o do MySQL não.
- Dentro do Docker a JVM roda em UTC: `LocalDateTime.now()` (data da coleta sem data informada) fica 3 h à frente do horário de Brasília. Limitação conhecida da v0.2.
- O `backend/Dockerfile` usa build multi-stage (Maven + Temurin 25 → JRE 25). Ao mudar `java.version` no `pom.xml`, atualize também as imagens do Dockerfile.
