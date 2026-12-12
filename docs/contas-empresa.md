# Contas de empresa (perfis CLIENTE e EMPRESA)

> Branch `feature/contas-empresa`, criada a partir da `desenvolvimento` em `a9265e4` (PR #13).
> 60 testes no backend e 61 no frontend, todos passando. A regra também foi conferida no Docker, com MySQL de verdade.

## 1. A regra

Consultar continua livre para todo mundo. Só contas de **empresa** cadastram, alteram e removem produtos, lojas e preços.

| Quem | Consultar (GET) | Criar, alterar, remover (POST, PUT, DELETE) em `/produtos`, `/lojas`, `/ofertas` |
|---|---|---|
| Visitante sem login | ✅ | ❌ **401** (não sei quem você é) |
| Conta **CLIENTE** | ✅ | ❌ **403** (sei quem você é, mas você não pode) |
| Conta **EMPRESA** | ✅ | ✅ |

`GET /auth/eu` exige login de qualquer perfil. `POST /auth/cadastro` e `POST /auth/login` são abertos.

## 2. Conceitos

- **Autenticação** responde "quem é você?" (o login). Quando falha, a resposta é **401**.
- **Autorização** responde "você pode fazer isto?". Ela só acontece depois da autenticação. Quando falha, a resposta é **403**. Entrar de novo não resolve um 403, porque a conta continua sem permissão.
- **Papel (role) / RBAC**: em vez de dar permissões a cada pessoa, damos um papel (`EMPRESA`, `CLIENTE`), e é o papel que tem as permissões. RBAC significa *Role-Based Access Control*, controle de acesso por papel.
- **`enum`**: um tipo Java com uma lista fechada de valores. Escrever `Perfil.ADMIN` nem compila, e o JSON `"perfil": "ADMIN"` é recusado com 400.
- **Claim**: cada informação dentro do JWT. O claim `perfil` vai no token. O conteúdo do token não é secreto (é Base64), mas é **assinado**: se alguém trocar `CLIENTE` por `EMPRESA`, a assinatura deixa de bater e o token é recusado.
- **Authority e prefixo `ROLE_`**: authority é o nome que o Spring Security dá a cada permissão do usuário logado. `hasRole("EMPRESA")` procura exatamente a authority `ROLE_EMPRESA`.
- **`JwtAuthenticationConverter`**: transforma um JWT válido no usuário logado. O padrão dele lê o claim `scope`. Aqui ele foi configurado para ler `perfil` e pôr o prefixo `ROLE_`.
- **`AccessDeniedHandler`**: define o que responder quando a autorização falha. É o par do `AuthenticationEntryPoint`, que responde o 401.

## 3. Como funciona (backend)

```
POST /produtos  (Authorization: Bearer eyJ...)
   │
   ▼  Resource Server: assinatura e validade conferem? ── não ──► 401
   ▼  JwtAuthenticationConverter: "perfil": "CLIENTE" ──► ROLE_CLIENTE
   ▼  SegurancaConfig: escrita no catálogo exige hasRole("EMPRESA") ── não tem ──► 403
   ▼  (só com ROLE_EMPRESA) Controller ► Service ► banco
```

O controller **nem é chamado** quando a conta é CLIENTE. Os testes de controller provam isso com `verifyNoInteractions(service)`.

| Arquivo | O que faz |
|---|---|
| `usuario/Perfil.java` | Enum `CLIENTE`, `EMPRESA`. `CLIENTE` vem primeiro de propósito (ver seção 5). |
| `usuario/Usuario.java` | Campo `perfil`, com `@Enumerated(EnumType.STRING)`, que grava o nome e não a posição. Padrão `CLIENTE`. |
| `usuario/UsuarioService.java` | `cadastrar(nome, email, senha, perfil)`. Se o perfil vier `null`, a conta é `CLIENTE` (menor privilégio). |
| `usuario/UsuarioResponse.java` | O perfil sai em `/auth/cadastro`, `/auth/login` (`usuario`) e `/auth/eu`. |
| `auth/CadastroRequest.java` | Campo opcional `perfil`. |
| `auth/TokenService.java` | Claim `perfil` no token. |
| `config/SegurancaConfig.java` | `ROTAS_DO_CATALOGO`: GET livre e o resto com `hasRole("EMPRESA")`. Beans `conversorDePerfil` e `respostaSemPermissao`. |
| `erro/TratadorDeErros.java` | `AccessDeniedException` → 403 "Acesso negado" (Problem Details). |
| `config/OpenApiConfig.java` | Rotas protegidas ganham a resposta 403 no Swagger. |

**A ordem das regras importa.** O Spring confere as regras de cima para baixo e vale a primeira que casar. O `GET ... permitAll()` vem antes do `hasRole`, senão até a leitura daria 403.

## 4. Como funciona (frontend)

O frontend só **esconde** o que daria 403. Quem protege os dados é o backend: qualquer pessoa consegue chamar a API pelo `curl`.

- `api.ts`: tipo `Perfil`, `Usuario.perfil`, função `ehEmpresa(sessao)`, e `cadastrar(..., perfil)`.
- `PaginaCadastro`: rádios "Cliente" e "Empresa" dentro de um `fieldset`. Começa em Cliente.
- `App`: `podeEditar = ehEmpresa(sessao)`. É um valor derivado da sessão, por isso não tem `useState` próprio.
- `Layout`: o link "Lojas" só aparece para empresas, e a saudação mostra a etiqueta `empresa` ou `cliente`.
- `RotaProtegida exigirEmpresa`: em `/gerenciar-lojas`, uma conta cliente vê "Acesso só para empresas".
- `PaginaProdutos`, `CartaoProduto` e `PainelPrecos`: o formulário de produto, Editar/Remover e o registro e a remoção de preços só aparecem com `podeEditar`.

## 5. Contas que já existiam

Com `ddl-auto=update`, o Hibernate rodou ao subir o backend (saída observada no log):

```
alter table usuario add column perfil enum ('CLIENTE','EMPRESA') not null
```

As linhas antigas receberam o **primeiro valor da lista**, `CLIENTE`. Para promover uma conta:

```bash
docker exec busca-facil-mysql mysql -uroot -pSUA_SENHA_ROOT busca_facil \
  -e "UPDATE usuario SET perfil = 'EMPRESA' WHERE email = 'seu@email.com';"
```

Depois, **saia e entre de novo**: o perfil fica "congelado" dentro do token até ele expirar (2 h).

## 6. Como usar (saídas reais)

Cadastro, com o corpo vindo de um arquivo UTF-8 (`--data-binary @arquivo.json`):

```json
{"id":2,"nome":"Loja Exemplo","email":"empresa9436@email.com","perfil":"EMPRESA"}
{"id":3,"nome":"Ana Cliente","email":"cliente9436@email.com","perfil":"CLIENTE"}
```

Um cliente tentando criar um produto:

```
HTTP 403
{"detail":"Só contas de empresa podem cadastrar, alterar e remover produtos, lojas e preços.","instance":"/produtos","status":403,"title":"Acesso negado"}
```

| Chamada | Status observado |
|---|---|
| `POST /produtos` com token de empresa | 201 |
| `POST /produtos` com token de cliente | 403 |
| `POST /produtos` sem token | 401 |
| `GET /produtos` | 200 |
| `POST /auth/cadastro` com `"perfil": "ADMIN"` | 400 |

No Swagger (`/swagger-ui.html`), `POST /produtos` lista **403 "A conta não é de empresa (perfil CLIENTE)"**.

## 7. Testes

- `config/UsuariosDeTeste`: `empresa()` e `cliente()` para usar no lugar de `.with(jwt())`. O `jwt()` puro só tem `SCOPE_read` e daria 403 em toda escrita.
- Os três `*ControllerTest` têm o teste `clienteNaoPodeCriarAlterarNemRemover403`.
- `UsuarioServiceTest`: cadastrar sem perfil cria uma conta `CLIENTE`.
- `AutenticacaoIntegracaoTest`: `contaEmpresaEscreveComToken` (decodifica o token e confere o claim), `contaClienteLeMasNaoEscreve403` e `perfilInexistenteNoCadastroDevolve400`.
- `DocumentacaoApiTest`: o 403 aparece no POST e não aparece no GET.
- Frontend: os cadastros como Cliente e como Empresa, o painel de preços sem edição, a página de lojas para cliente e o visitante ou cliente sem o formulário e sem os botões.

## 8. Problemas comuns

| Sintoma | Causa | Solução |
|---|---|---|
| Testes de controller dão 403 em todo POST | Sobrou um `.with(jwt())` | Trocar por `.with(empresa())` |
| 403 com uma conta recém-promovida no banco | O token antigo ainda diz `CLIENTE` | Sair e entrar de novo |
| Os botões de edição sumiram depois da atualização | A sessão antiga salva no navegador não tem `perfil` | Sair e entrar de novo |
| `"perfil": "empresa"` dá 400 | O enum só aceita os valores exatos, em maiúsculas | Enviar `"EMPRESA"` |
| `GET /produtos` dá 403 | A regra `hasRole` ficou antes do `GET permitAll` | Respeitar a ordem das regras |

## 9. Limitações e próximos passos

- Qualquer pessoa pode se declarar empresa no cadastro. Uma evolução seria um perfil `ADMIN` que aprova os pedidos.
- Uma empresa mexe em qualquer loja. Ligar `Loja` a um dono (`@ManyToOne Usuario`) exigiria checar o dono no service.
- Usar o prefixo `/api` nas rotas da API evitaria a colisão com o proxy do Vite.
