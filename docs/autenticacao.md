# Autenticação: usuários e login com JWT (v0.3)

A v0.3 adiciona contas de usuário e login. **Consultar** produtos, lojas e preços continua livre; **criar, alterar e remover** exige estar logado.

- A senha é guardada como **hash BCrypt**, nunca em texto.
- O login devolve um **token JWT**, que o cliente envia em cada requisição no cabeçalho `Authorization: Bearer <token>`.
- Toda falta de login responde **401** no formato Problem Details, como os outros erros da API.

## 1. Conceitos

- **Autenticação** = "quem é você?" (o login). **Autorização** = "o que você pode fazer?" (GET livre, escrita exige login).
- **Hash de senha**: função de mão única; no login, calcula-se o hash da senha digitada e compara-se com o guardado. Um vazamento do banco não revela as senhas.
- **BCrypt**: hash feito para senhas. É **lento de propósito** (custo 10 = 2^10 rodadas), o que inviabiliza força bruta, e usa um **sal** aleatório por senha (guardado dentro do próprio hash), o que torna inúteis as tabelas prontas de "senha → hash". Um hash tem 60 caracteres: `$2a$10$<22 de sal><31 de hash>`.
- **JWT** (*JSON Web Token*): `cabeçalho.conteúdo.assinatura`, em Base64. O conteúdo (`iss`, `sub` = e-mail, `nome`, `iat`, `exp`) **não é criptografado**, só **assinado** com HS256 (HMAC-SHA256) e uma chave secreta que só o servidor conhece. Alterar o conteúdo quebra a assinatura.
- **Stateless**: o servidor não guarda sessão; cada requisição traz o token. "Sair" é o cliente apagar o token.
- **Spring Security**: instala uma cadeia de filtros (`SecurityFilterChain`) **antes** dos controllers. O **OAuth2 Resource Server** é a parte que lê e valida tokens Bearer; ele traz a biblioteca Nimbus, usada também para **gerar** o token.
- **CSRF** está desligado: ele protege sites que usam cookie de sessão, e esta API não usa cookie.

## 2. Rotas

| Rota | Quem pode | Resposta |
|---|---|---|
| `GET /produtos/**`, `/lojas/**`, `/ofertas/**` | todos | como antes |
| `POST`, `PUT`, `DELETE` em `/produtos`, `/lojas`, `/ofertas` | logado | como antes; sem token: **401** |
| `POST /auth/cadastro` | todos | **201** `{id, nome, email}`; **409** e-mail repetido; **400** campo inválido |
| `POST /auth/login` | todos | **200** `{token, tipo, expiraEmSegundos, usuario}`; **401** credenciais erradas |
| `GET /auth/eu` | logado | **200** dados do dono do token |
| `/swagger-ui.html`, `/v3/api-docs` | todos | documentação |

Regras de negócio:

- **E-mail é o login** e é guardado em **minúsculas** (`Victor@Email.com` = `victor@email.com`). A normalização fica no `UsuarioService`, então vale igual no MySQL e no H2 (cujo UNIQUE diferencia maiúsculas).
- **Senha de 8 a 72 caracteres** (o BCrypt só usa os primeiros 72 bytes).
- **Mesma mensagem** para e-mail inexistente e senha errada (`E-mail ou senha inválidos.`), para não revelar quais e-mails existem.
- **Token de 2 horas** (`busca-facil.jwt.validade`).
- **Sem papéis** (admin/usuário): todo usuário logado pode alterar tudo.

## 3. Como as peças se conectam

```
Requisição ─► SecurityFilterChain (config/SegurancaConfig)
               ├─ Resource Server lê "Authorization: Bearer <token>" → JwtDecoder confere assinatura e exp
               ├─ authorizeHttpRequests: GET livre, /auth/cadastro e /auth/login livres, docs livres, resto autenticado
               └─ sem login numa rota protegida → AuthenticationEntryPoint → HandlerExceptionResolver
                                                    → TratadorDeErros (401 Problem Details)
            ─► Controller ─► Service ─► Repository
```

| Pacote / arquivo | Papel |
|---|---|
| `usuario/Usuario` | Entidade (`id`, `nome`, `email` único, `senha_hash`) |
| `usuario/UsuarioRepository` | `findByEmail`, `existsByEmail` |
| `usuario/UsuarioService` | Cadastro (normaliza o e-mail, gera o hash, 409 se repetido) e busca por e-mail |
| `usuario/UsuarioResponse` | DTO de saída **sem** senha nem hash |
| `auth/AuthController` | `/auth/cadastro`, `/auth/login`, `/auth/eu` |
| `auth/AuthService` | Confere e-mail e senha (`passwordEncoder.matches`) e devolve o token |
| `auth/TokenService` | Monta e assina o JWT com o `JwtEncoder` e o `Clock` |
| `auth/CredenciaisInvalidasException` | Vira 401 "E-mail ou senha inválidos." |
| `config/SegurancaConfig` | Regras de acesso, CSRF desligado, stateless, BCrypt, `JwtEncoder`/`JwtDecoder` (HS256) |
| `erro/TratadorDeErros` | 401 com `WWW-Authenticate: Bearer`: "Faça login para continuar." (sem token) ou "Token inválido ou expirado. Entre novamente." |
| `config/OpenApiConfig` | Botão **Authorize** (`bearerAuth`) e cadeado + 401 documentado em toda escrita |

Detalhes que valem atenção:

- **Por que o `AuthenticationEntryPoint` repassa ao `HandlerExceptionResolver`:** os filtros de segurança rodam antes do Spring MVC, então o `@RestControllerAdvice` não vê essas exceções sozinho. Repassando, um único lugar (`TratadorDeErros`) formata todos os erros.
- **Ordem das regras:** a primeira que casa vence; as específicas vêm antes de `anyRequest().authenticated()`.
- **`/error` liberado:** sem isso, qualquer erro interno viraria 401.
- **Chave curta falha na subida** (`JWT_SEGREDO precisa ter pelo menos 32 caracteres`), em vez de falhar no primeiro login.
- **`OpenApiConfig` e `SegurancaConfig` andam juntos:** a regra do cadeado (toda operação que não é GET e não está em `/auth`) repete a do `SegurancaConfig`.

## 4. Configuração

A chave segue o mesmo caminho das senhas do banco: `.env` (fora do Git) → `docker-compose.yml` → Spring.

| Onde | O quê |
|---|---|
| `.env` | `JWT_SEGREDO=<64 caracteres aleatórios>` (gere com `openssl rand -base64 48`) |
| `.env.example` | A variável vazia, com instruções |
| `docker-compose.yml` | `JWT_SEGREDO: ${JWT_SEGREDO}` no `environment` do backend |
| `application.properties` | `busca-facil.jwt.segredo=${JWT_SEGREDO}` e `busca-facil.jwt.validade=2h` |
| `src/test/resources/application.properties` | Uma chave fixa só para os testes (o `.env` não é lido neles) |

Trocar a chave invalida todos os tokens já emitidos (todo mundo precisa entrar de novo).

## 5. Como usar

### 5.1 Com `curl` (Git Bash)

Envie os corpos a partir de arquivos UTF-8 (`--data-binary @arquivo.json`), por causa dos acentos. Saídas observadas:

```text
POST /auth/cadastro {"nome":"Victor Hugo","email":"Victor@Email.com","senha":"senhaSegura123"}
  → 201 {"id":1,"nome":"Victor Hugo","email":"victor@email.com"}        (e-mail em minúsculas)
POST /auth/cadastro (o mesmo de novo)
  → 409
POST /lojas sem token
  → 401, WWW-Authenticate: Bearer, Content-Type: application/problem+json
    {"detail":"Faça login para continuar.","instance":"/lojas","status":401,"title":"Não autenticado"}
GET /lojas sem token
  → 200 (leitura continua livre)
POST /auth/login com senha errada
  → 401 {"detail":"E-mail ou senha inválidos.","instance":"/auth/login","status":401,"title":"Credenciais inválidas"}
POST /auth/login {"email":"victor@email.com","senha":"senhaSegura123"}
  → 200 {"token":"eyJ...","tipo":"Bearer","expiraEmSegundos":7200,"usuario":{"id":1,"nome":"Victor Hugo","email":"victor@email.com"}}
POST /lojas com Authorization: Bearer <token>
  → 201 {"id":1,"nome":"Mercado Livre","site":"https://www.mercadolivre.com.br"}
GET /auth/eu com o token
  → 200 {"id":1,"nome":"Victor Hugo","email":"victor@email.com"}
GET /auth/eu com o token alterado
  → 401 {"detail":"Token inválido ou expirado. Entre novamente.","instance":"/auth/eu","status":401,"title":"Não autenticado"}
```

O conteúdo do token é só Base64; decodificando a parte do meio:

```bash
echo "$TOKEN" | cut -d. -f2 | base64 -d
# {"iss":"busca-facil","sub":"victor@email.com","nome":"Victor Hugo","exp":1797024754,"iat":1797017554}
```

(`base64 -d` pode avisar `invalid input` no fim, porque o JWT corta o `=` do Base64.) Isso mostra que o JWT **não esconde** o conteúdo, só impede alteração.

Para ver o hash no MySQL do Docker (troque pelos valores do seu `.env`):

```bash
docker exec busca-facil-mysql mysql -u<DB_USER> -p<DB_PASSWORD> busca_facil -e "select id, email, senha_hash from usuario"
```

A coluna `senha_hash` mostra algo como `$2a$10$...`, nunca a senha.

### 5.2 Pelo Swagger

1. Abra `http://localhost:8080/swagger-ui.html`: há a seção **Autenticação**, o botão **Authorize** e cadeados nas escritas.
2. **POST /auth/cadastro** e depois **POST /auth/login** (Try it out → Execute). Copie o `token`.
3. **Authorize** → cole o token **sem** `Bearer` → Authorize → Close.
4. **POST /lojas** agora devolve 201. Em Authorize → Logout, volta a dar 401.

### 5.3 Pelo frontend

Na interface web (`npm run dev`), o topo mostra **Entrar / Criar conta** e, depois de entrar, "Olá, nome" e o botão **Sair**. O token fica no `localStorage` do navegador (chave `busca-facil:sessao`) e vai em toda requisição. Se o backend responder 401 com um token enviado (token vencido), o frontend apaga a sessão e volta a mostrar o login. Detalhes em [`frontend.md`](frontend.md).

## 6. Testes

| Teste | Tipo | O que confere |
|---|---|---|
| `UsuarioServiceTest` (2) | unitário, Mockito | Hash e e-mail em minúsculas no cadastro; e-mail repetido → `IllegalStateException`, sem `save` |
| `AuthServiceTest` (3) | unitário, Mockito | Senha certa → token; senha errada → `CredenciaisInvalidasException` sem gerar token; e-mail inexistente → mesma exceção e mensagem |
| `AutenticacaoIntegracaoTest` (6) | `@SpringBootTest` + MockMvc + H2 | Cadastro → login → escrita com token → `/auth/eu`; hash começando com `$2`; 401 sem token (com `WWW-Authenticate` e Problem Details) e GET livre; token adulterado e expirado (gerado com `Clock` 3 h no passado) → 401; senha errada → 401; e-mail repetido (com maiúsculas) → 409; validação → 400 |
| `LojaControllerTest` (+1) | `@WebMvcTest` | `POST /lojas` sem login → 401 e o service não é chamado |

**Testes de controller (`@WebMvcTest`)** precisam de `@Import(SegurancaConfig.class)`: o `@WebMvcTest` não carrega nossas classes `@Configuration`, e sem isso valeria a segurança padrão do Spring (tudo fechado, CSRF ligado). As escritas usam `.with(jwt())` (do `spring-security-test`), que simula um usuário logado sem gerar token.

Total do backend: **53 testes** (`./mvnw test`, sem Docker).

## 7. Problemas comuns

| Sintoma | Causa | Solução |
|---|---|---|
| `Could not resolve placeholder 'JWT_SEGREDO'` | Falta a variável no `.env` (ou no compose) | Seção 4 |
| `JWT_SEGREDO precisa ter pelo menos 32 caracteres` | Chave curta | `openssl rand -base64 48` |
| `Using generated security password` no log e tudo pede login | `SegurancaConfig` não carregou | Ele precisa estar em `com.busca_facil.backend.config`, com `@Configuration` |
| 403 em todo POST | CSRF ligado, ou `@WebMvcTest` sem `@Import(SegurancaConfig.class)` | Seções 3 e 6 |
| 401 com corpo vazio | `AuthenticationEntryPoint` não registrado nos dois lugares | `.oauth2ResourceServer(...authenticationEntryPoint)` e `.exceptionHandling(...)` |
| Todo token dá 401 depois de reiniciar | A chave mudou ou o token passou de 2 h | Entrar de novo |
| 401 no Swagger depois do Authorize | Token colado com `Bearer ` na frente | Cole só o token |
| Frontend: login responde 404 | Falta `/auth` no proxy do Vite | `vite.config.ts`; reinicie o `npm run dev` |

## 8. Limites conhecidos

- **Token no `localStorage`:** uma falha de XSS permitiria a um script ler o token. A alternativa é um cookie `HttpOnly`, mas aí o CSRF volta a importar.
- **Sem refresh token:** depois de 2 h é preciso entrar de novo.
- **Sair não invalida o token no servidor** (stateless): ele vale até vencer. Mitigações: validade curta ou lista de tokens revogados.
- **Sem limite de tentativas de login** (rate limiting).
- **Sem papéis:** o próximo passo seria um campo `papel` (`USUARIO`, `ADMIN`) e regras `.hasRole("ADMIN")`.
- **HTTPS** é obrigatório em produção; em HTTP o token trafega legível.
