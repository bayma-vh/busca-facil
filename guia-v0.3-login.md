# Guia v0.3: usuários e login com JWT (Spring Security + BCrypt)

Este guia cobre o item **"API para servir front end de login, com autenticação segura e armazenamento de credenciais adequado"** e entrega a **v0.3** do roteiro (`docs/modelo-dados.md`: Usuario).

No fim:

- qualquer pessoa **consulta** produtos, lojas e preços sem login;
- para **criar, alterar ou remover**, é preciso estar logado;
- a senha fica guardada como **hash BCrypt** (nunca em texto);
- o login devolve um **token JWT**, que o frontend envia em cada requisição;
- o frontend ganha o formulário **Entrar / Criar conta** e o botão **Sair**;
- o Swagger ganha o botão **Authorize** e um cadeado nas rotas protegidas.

**Estado:** este guia já foi aplicado no repositório, em dois commits:

- `feature/v0.3-backend` (`87d19f2`): **53 testes** do backend passando com Java 25 (41 de antes + 12 novos; 3 arquivos de teste ajustados);
- `feature/v0.3-frontend` (`65cc4da`, criada a partir da do backend): **48 testes** do frontend (42 + 6), `npm run lint` sem avisos e `npm run build` ok.

A API foi exercitada com `curl` (saídas reais no passo 13), rodando com o **H2 em memória**, porque o Docker Desktop estava fechado (ver a alternativa no passo 13.2). As requisições também passaram pelo proxy do Vite (login 200, escrita sem token 401, com token 201). A tela em si não foi testada num navegador; ela está coberta pelos testes do Vitest.

Diferenças em relação à primeira versão deste guia, encontradas ao aplicá-lo:

- **Sem a pasta de referência:** os arquivos que o guia só citava (`codigo-de-referencia/`, `alteracoes.diff`, as capturas `.png`) não existiam. O que faltava foi escrito e está **neste guia** (passos 11 e 15.6) e no repositório.
- **Esquema `Erro` sem `type`:** como no guia do Swagger, o Spring não envia `type` quando ele vale `about:blank`. O passo 10 já vem sem esse campo.
- **Documentação escrita no repositório:** `docs/autenticacao.md` (novo), a seção 19 do `docs/frontend.md`, `README.md`, `CHANGELOG.md` (versão v0.3), `modelo-dados.md`, `testes-frontend.md` e `CLAUDE.md`.
- **`npm ci` antes dos testes do frontend**, se a pasta `node_modules` não existir (passo 15.7).

**Pré-requisito:** o guia do Swagger aplicado e mesclado em `desenvolvimento` (feito no PR #9). Este guia altera o `OpenApiConfig` criado lá.

## Sumário

1. [Conceitos](#1-conceitos)
2. [O desenho da v0.3](#2-o-desenho-da-v03)
3. [Criar a branch do backend](#3-branch-do-backend)
4. [Dependências](#4-dependências)
5. [A chave secreta: .env, compose e properties](#5-chave-secreta)
6. [Pacote usuario/](#6-pacote-usuario)
7. [Pacote auth/](#7-pacote-auth)
8. [SegurancaConfig](#8-segurancaconfig)
9. [TratadorDeErros: o 401](#9-tratadordeerros)
10. [Swagger: botão Authorize](#10-swagger)
11. [Ajustar os testes de controller](#11-ajustar-testes)
12. [Testes novos](#12-testes-novos)
13. [Rodar e testar de verdade](#13-rodar)
14. [Documentar e commitar o backend](#14-commit-backend)
15. [Frontend](#15-frontend)
16. [Problemas comuns](#16-problemas)
17. [Limites conhecidos (para a apresentação)](#17-limites)

---

## 1. Conceitos

### Autenticação e autorização

- **Autenticação** responde "**quem é você?**". É o login: a pessoa prova quem é (e-mail + senha) e recebe uma credencial (o token).
- **Autorização** responde "**o que você pode fazer?**". São as regras: "GET é livre, POST exige login".

### Como guardar senhas: hash com BCrypt

Guardar a senha como texto é o erro clássico: se o banco vazar (backup esquecido, SQL injection, acesso indevido), todas as senhas vazam, e como as pessoas repetem senhas, as contas delas em outros sites também.

A solução é guardar um **hash**: o resultado de uma função **de mão única**. É fácil calcular `hash("minhaSenha")`, mas impossível voltar do hash para a senha. No login, calculamos o hash da senha digitada e comparamos com o guardado.

Não serve qualquer hash. SHA-256, por exemplo, é rápido demais: uma placa de vídeo testa bilhões por segundo. O **BCrypt** foi feito para senhas:

- é **lento de propósito**: o "custo" 10 (padrão) faz 2^10 = 1024 rodadas internas. Para quem faz login, isso é imperceptível (alguns milissegundos); para quem tenta adivinhar bilhões de senhas, é inviável;
- usa um **sal** (*salt*): um valor aleatório diferente para cada senha, guardado dentro do próprio hash. Duas pessoas com a mesma senha têm hashes diferentes, e tabelas prontas de "senha → hash" (*rainbow tables*) não servem.

Um hash BCrypt tem sempre 60 caracteres e esta cara: `$2a$10$qMp0U9Gldd/6dUg7StCRtenvWkwe3gW7KoXUO0Sr8Jxc0rx.xy4pO`. O `$2a$` é a versão do algoritmo, `10` é o custo, os 22 caracteres seguintes são o sal e o resto é o hash.

### O token: JWT

Depois do login, como o servidor sabe, na próxima requisição, que é a mesma pessoa? Duas opções clássicas:

1. **Sessão no servidor:** o servidor guarda "sessão 123 = Victor" na memória e manda um cookie com o 123.
2. **Token autocontido:** o servidor entrega um documento assinado dizendo "este é o Victor, vale até 16h". O cliente apresenta esse documento a cada requisição.

Usamos a 2, com um **JWT** (*JSON Web Token*, pronuncia-se "jót"). Ele tem três partes em Base64, separadas por ponto:

```
eyJhbGciOiJIUzI1NiJ9 . eyJpc3MiOiJidXNjYS1mYWNpbCIsInN1YiI6InZpY3RvckBlbWFpbC5jb20i... . _4yAWCFR2s-FjKwh1mAj...
     cabeçalho                               conteúdo (claims)                                  assinatura
```

- **cabeçalho:** `{"alg":"HS256"}`, o algoritmo da assinatura;
- **conteúdo:** `{"iss":"busca-facil","sub":"victor@email.com","nome":"Victor Hugo","exp":1797014389,"iat":1797007189}`. `sub` (*subject*) é de quem é o token, `iat` (*issued at*) quando foi emitido, `exp` (*expiration*) quando vence, em segundos desde 1970;
- **assinatura:** um HMAC-SHA256 do cabeçalho + conteúdo, calculado com uma **chave secreta** que só o servidor conhece (`JWT_SEGREDO`).

O conteúdo **não é criptografado**: qualquer um decodifica o Base64 e lê. Por isso nada sigiloso vai nele (nem senha, nem hash). O que o protege é a assinatura: se alguém trocar `victor@` por `admin@`, a assinatura deixa de bater e o servidor recusa. Para fabricar um token válido, seria preciso a chave.

**HS256** é a variante com **uma chave só**, que assina e confere. Serve porque quem emite e quem confere o token é a mesma aplicação.

### Stateless

Com JWT, o servidor **não guarda sessão** (*stateless*, "sem estado"): cada requisição traz o token, e o servidor só confere assinatura e validade. Vantagens: nada para guardar, nada para sincronizar se houver várias instâncias da API. Consequência: "sair" é o cliente apagar o token; o token continua válido até vencer (2 h aqui). Ver o passo 17.

### Spring Security

É o módulo de segurança do Spring. Ele instala uma **cadeia de filtros** (*SecurityFilterChain*) **na frente** dos controllers. Toda requisição passa por ela antes:

```
Requisição ─► SecurityFilterChain
               ├─ filtro do Resource Server: lê "Authorization: Bearer <token>"
               │     └─ JwtDecoder confere a assinatura e o exp
               ├─ regras (authorizeHttpRequests): essa rota precisa de login?
               └─ precisa e não tem token válido? para aqui: 401
            ─► Controller ─► Service ─► Repository
```

O **OAuth2 Resource Server** é a parte do Spring Security que sabe ler e validar tokens Bearer. "Resource server" é o nome, no vocabulário do OAuth2, para "a API que guarda os recursos e aceita tokens". Ele traz a biblioteca **Nimbus JOSE + JWT**, que também usamos para **gerar** o token no login.

**Por que não uma biblioteca como a jjwt?** Porque o Spring já traz tudo: `JwtEncoder`, `JwtDecoder` e o filtro que valida. Menos dependências e o caminho oficial do Spring.

### CSRF

CSRF (*Cross-Site Request Forgery*) é um ataque em que um site malicioso faz o seu navegador enviar uma requisição para outro site onde você está logado, aproveitando que o navegador manda os **cookies** sozinho. O Spring Security liga a proteção por padrão. Nossa API não usa cookie: o token vai num cabeçalho que só o nosso JavaScript coloca. Por isso desligamos o CSRF (senão todo POST voltaria 403).

---

## 2. O desenho da v0.3

| Rota | Quem pode | Resposta |
|---|---|---|
| `GET /produtos/**`, `/lojas/**`, `/ofertas/**` | todos | como antes |
| `POST`, `PUT`, `DELETE` em `/produtos`, `/lojas`, `/ofertas` | logado | como antes; sem token: **401** |
| `POST /auth/cadastro` | todos | **201** `{id, nome, email}`; **409** e-mail repetido; **400** campo inválido |
| `POST /auth/login` | todos | **200** `{token, tipo, expiraEmSegundos, usuario}`; **401** credenciais erradas |
| `GET /auth/eu` | logado | **200** dados do dono do token |
| `/swagger-ui.html`, `/v3/api-docs` | todos | documentação |

Decisões e por quê:

- **Leitura livre:** é um comparador de preços; consultar não deveria exigir conta. Só quem altera dados precisa se identificar.
- **E-mail como login**, guardado sempre em **minúsculas** (`Victor@Email.com` = `victor@email.com`). Normalizar no service faz a regra valer igual no MySQL e no H2 (o UNIQUE do H2 diferencia maiúsculas, como já vimos com as lojas).
- **Senha de 8 a 72 caracteres:** 8 é um mínimo razoável; 72 porque o BCrypt só usa os primeiros 72 bytes.
- **Mesma mensagem para e-mail inexistente e senha errada** ("E-mail ou senha inválidos."): dizer "e-mail não cadastrado" ensinaria a um atacante quais e-mails existem.
- **Token de 2 horas**, configurável em `busca-facil.jwt.validade`.
- **401 no formato Problem Details**, igual a todos os outros erros da API, com o cabeçalho padrão `WWW-Authenticate: Bearer`.
- **Sem papéis (admin/usuário) por enquanto:** todo usuário logado pode tudo. Papéis são uma extensão natural (passo 17).

---

## 3. Branch do backend

Com o PR do Swagger já mesclado:

```bash
git checkout desenvolvimento
git pull
git checkout -b feature/v0.3-backend
```

Mesma ideia das versões anteriores: `pull` traz o Swagger mesclado, e a branch nova parte dele. (O que cada comando faz está explicado no passo 2 do guia do Swagger.)

---

## 4. Dependências

**Arquivo:** `backend/pom.xml`. Antes da dependência do springdoc:

```xml
		<!-- Spring Security: autenticação e autorização (quem é você e o que pode fazer) -->
		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-starter-security</artifactId>
		</dependency>
		<!-- OAuth2 Resource Server: valida o token JWT enviado no cabeçalho Authorization.
		     Traz a biblioteca Nimbus, que também usamos para GERAR o token no login. -->
		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-starter-security-oauth2-resource-server</artifactId>
		</dependency>
```

E, junto das dependências de teste (depois de `spring-boot-starter-webmvc-test`):

```xml
		<!-- Utilitários de teste do Spring Security, como o jwt() do MockMvc -->
		<dependency>
			<groupId>org.springframework.boot</groupId>
			<artifactId>spring-boot-starter-security-test</artifactId>
			<scope>test</scope>
		</dependency>
```

- Sem `<version>`: são do Spring Boot, então o parent define as versões.
- No Boot 4, o starter do resource server se chama `spring-boot-starter-security-oauth2-resource-server` (no Boot 3 era `spring-boot-starter-oauth2-resource-server`).
- `scope test`: só existe na hora dos testes, não vai para o `.jar` final.

**Atenção:** só de adicionar o `spring-boot-starter-security`, o Spring **fecha a API inteira** (todas as rotas pedem login, com uma senha gerada no log). É o comportamento "seguro por padrão". O `SegurancaConfig` do passo 8 substitui esse padrão pelas nossas regras.

---

## 5. Chave secreta

A chave que assina os tokens é como a senha mestra do sistema: quem a tiver fabrica tokens de qualquer usuário. Ela segue o mesmo caminho das senhas do banco: `.env` (fora do Git) → compose → Spring.

### 5.1 `.env.example` (no fim do arquivo)

```properties
# Chave secreta que assina os tokens de login (JWT). Precisa de pelo menos 32 caracteres.
# Gere uma aleatória, por exemplo:
#   Git Bash / Linux:  openssl rand -base64 48
#   PowerShell:        [Convert]::ToBase64String((1..48 | ForEach-Object { Get-Random -Maximum 256 }))
JWT_SEGREDO=
```

### 5.2 Seu `.env` (que não vai para o Git)

No Git Bash, na raiz do repositório:

```bash
openssl rand -base64 48
```

- `openssl` é uma ferramenta de criptografia que vem com o Git para Windows. `rand 48` gera 48 bytes aleatórios; `-base64` os mostra como texto (64 caracteres).

Copie a saída e acrescente ao `.env`: `JWT_SEGREDO=<a saída>`.

### 5.3 `docker-compose.yml`

No serviço `backend`, em `environment`, depois de `SPRING_DATASOURCE_PASSWORD`:

```yaml
      JWT_SEGREDO: ${JWT_SEGREDO}
```

O compose lê o valor do `.env` e o repassa como variável de ambiente para o container.

### 5.4 `backend/src/main/resources/application.properties` (no fim)

```properties
# ---------- Segurança (v0.3) ----------
# Chave secreta que assina os tokens JWT. Vem do .env (JWT_SEGREDO) e precisa ter 32+ caracteres.
# Quem tiver esta chave consegue fabricar tokens válidos: nunca a coloque no Git.
busca-facil.jwt.segredo=${JWT_SEGREDO}
# Por quanto tempo um token vale depois do login (formato do Spring: 30m, 2h, 1d...).
busca-facil.jwt.validade=2h
```

`${JWT_SEGREDO}` é lido da variável de ambiente (no Docker) ou do `.env` (fora do Docker, pelo `spring.config.import` que já existe). O prefixo `busca-facil.` é nosso: propriedades da própria aplicação, separadas das do Spring.

### 5.5 `backend/src/test/resources/application.properties` (no fim)

```properties
# Chave JWT só para os testes (32+ caracteres). O .env não é lido nos testes.
busca-facil.jwt.segredo=chave-de-teste-com-pelo-menos-32-caracteres
```

Lembre: nos testes este arquivo substitui o principal e o `.env` não é lido. Sem esta linha, nenhum teste que sobe o Spring inicia.

---

## 6. Pacote usuario/

Crie a pasta `backend/src/main/java/com/busca_facil/backend/usuario/`.

### 6.1 Usuario (entidade)

```java
package com.busca_facil.backend.usuario;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Uma pessoa cadastrada, que pode entrar (login) e alterar os dados da plataforma.
@Entity
@Table(name = "usuario")
@Getter @Setter
@NoArgsConstructor
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nome;

    // O e-mail é o "login": precisa ser único. Guardamos sempre em minúsculas (ver UsuarioService).
    @Column(nullable = false, length = 150, unique = true)
    private String email;

    // NUNCA a senha em texto puro: só o hash BCrypt dela (60 caracteres, ex.: "$2a$10$...").
    // name = "senha_hash": nome da coluna igual ao do docs/modelo-dados.md.
    @Column(name = "senha_hash", nullable = false, length = 60)
    private String senhaHash;
}
```

Mesmo formato de `Produto` e `Loja`. O `ddl-auto=update` cria a tabela `usuario` sozinho na primeira subida. `@Column(name = "senha_hash")` segue o nome do `docs/modelo-dados.md`.

### 6.2 UsuarioRepository

```java
package com.busca_facil.backend.usuario;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    // select ... from usuario where email = ?   (usado no login)
    Optional<Usuario> findByEmail(String email);

    // "Esse e-mail já está cadastrado?"   (usado no cadastro)
    boolean existsByEmail(String email);
}
```

`Optional<Usuario>`: o Spring Data devolve um `Optional` vazio quando não acha, em vez de `null`. Quem chama decide o que fazer (aqui, lançar a exceção do 404 ou do 401).

### 6.3 UsuarioNaoEncontradoException

```java
package com.busca_facil.backend.usuario;

import com.busca_facil.backend.erro.RecursoNaoEncontradoException;

// Vira 404 no TratadorDeErros (é subclasse de RecursoNaoEncontradoException).
public class UsuarioNaoEncontradoException extends RecursoNaoEncontradoException {

    public UsuarioNaoEncontradoException(String email) {
        super("Usuário não encontrado: " + email);
    }
}
```

### 6.4 UsuarioService

```java
package com.busca_facil.backend.usuario;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Regras de negócio de Usuario: cadastro (com a senha transformada em hash) e consulta por e-mail.
@Service
public class UsuarioService {

    private final UsuarioRepository repository;
    private final PasswordEncoder passwordEncoder;

    // PasswordEncoder é a interface do Spring Security para "embaralhar" e conferir senhas.
    // A implementação (BCrypt) é escolhida no SegurancaConfig; aqui só usamos.
    public UsuarioService(UsuarioRepository repository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public Usuario cadastrar(String nome, String email, String senha) {
        String emailNormalizado = normalizarEmail(email);
        if (repository.existsByEmail(emailNormalizado)) {
            throw new IllegalStateException("Já existe um usuário com o e-mail " + emailNormalizado + ".");
        }
        Usuario usuario = new Usuario();
        usuario.setNome(nome.trim());
        usuario.setEmail(emailNormalizado);
        // encode() gera o hash BCrypt. Cada chamada usa um "sal" aleatório, então a mesma senha
        // produz hashes diferentes; mesmo assim, matches() consegue conferir (o sal vai dentro do hash).
        usuario.setSenhaHash(passwordEncoder.encode(senha));
        return repository.save(usuario);
    }

    @Transactional(readOnly = true)
    public Usuario buscarPorEmail(String email) {
        return repository.findByEmail(normalizarEmail(email))
                .orElseThrow(() -> new UsuarioNaoEncontradoException(email));
    }

    // "Fulano@Email.com " e "fulano@email.com" são o mesmo e-mail.
    // Normalizar aqui faz a regra valer no MySQL e no H2 (que diferencia maiúsculas no UNIQUE).
    static String normalizarEmail(String email) {
        return email == null ? null : email.trim().toLowerCase();
    }
}
```

- O `PasswordEncoder` é **injetado**: o service não sabe que é BCrypt. Se um dia trocarmos o algoritmo, só o `SegurancaConfig` muda. Nos testes, ele vira um mock.
- O e-mail repetido vira `IllegalStateException` → **409**, como o nome de loja repetido.

### 6.5 UsuarioResponse

```java
package com.busca_facil.backend.usuario;

import io.swagger.v3.oas.annotations.media.Schema;

// DTO de saída. Repare: NÃO tem a senha nem o hash. Eles nunca saem da API.
@Schema(description = "Usuário cadastrado")
public record UsuarioResponse(
        @Schema(example = "1") Long id,
        @Schema(example = "Victor Hugo") String nome,
        @Schema(example = "victor@email.com") String email) {

    public static UsuarioResponse de(Usuario usuario) {
        return new UsuarioResponse(usuario.getId(), usuario.getNome(), usuario.getEmail());
    }
}
```

O DTO de saída é o que garante que a senha e o hash **nunca** saem da API, nem por acidente. Mais um motivo para nunca devolver a entidade.

---

## 7. Pacote auth/

Crie `backend/src/main/java/com/busca_facil/backend/auth/`. Ele separa "**quem é o usuário**" (`usuario/`) de "**como se entra**" (`auth/`).

### 7.1 DTOs de entrada

```java
package com.busca_facil.backend.auth;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

@Schema(description = "Dados para criar uma conta")
public record CadastroRequest(

        @Schema(description = "Nome de exibição", example = "Victor Hugo")
        @NotBlank(message = "é obrigatório")
        @Size(max = 100, message = "deve ter no máximo 100 caracteres")
        String nome,

        // @Email: confere o formato (tem "@", domínio...). Não confere se o e-mail existe.
        @Schema(description = "E-mail, usado para entrar", example = "victor@email.com")
        @NotBlank(message = "é obrigatório")
        @Email(message = "deve ser um e-mail válido")
        @Size(max = 150, message = "deve ter no máximo 150 caracteres")
        String email,

        // Mínimo de 8 caracteres. Máximo de 72 porque o BCrypt só considera os primeiros 72 bytes.
        @Schema(description = "Senha (8 a 72 caracteres)", example = "senhaSegura123")
        @NotBlank(message = "é obrigatória")
        @Size(min = 8, max = 72, message = "deve ter entre 8 e 72 caracteres")
        String senha
) {
}
```

```java
package com.busca_facil.backend.auth;

import io.swagger.v3.oas.annotations.media.Schema;

import jakarta.validation.constraints.NotBlank;

@Schema(description = "Credenciais para entrar")
public record LoginRequest(

        @Schema(example = "victor@email.com")
        @NotBlank(message = "é obrigatório")
        String email,

        @Schema(example = "senhaSegura123")
        @NotBlank(message = "é obrigatória")
        String senha
) {
}
```

O `LoginRequest` não tem `@Email` nem `@Size`: no login, qualquer coisa errada deve dar só "E-mail ou senha inválidos." (401), sem pistas.

### 7.2 TokenResponse

```java
package com.busca_facil.backend.auth;

import io.swagger.v3.oas.annotations.media.Schema;

import com.busca_facil.backend.usuario.UsuarioResponse;

// Resposta do login. O cliente guarda o "token" e o envia nas próximas requisições, no cabeçalho
//   Authorization: Bearer <token>
@Schema(description = "Token de acesso devolvido no login")
public record TokenResponse(
        @Schema(description = "O JWT. Envie no cabeçalho Authorization: Bearer <token>",
                example = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiJ2aWN0b3JAZW1haWwuY29tIn0.assinatura")
        String token,
        @Schema(description = "Tipo do token", example = "Bearer")
        String tipo,
        @Schema(description = "Em quantos segundos o token expira", example = "7200")
        long expiraEmSegundos,
        UsuarioResponse usuario) {
}
```

### 7.3 CredenciaisInvalidasException

```java
package com.busca_facil.backend.auth;

// Login com e-mail inexistente OU senha errada. Vira 401 no TratadorDeErros.
// A mensagem é a mesma nos dois casos de propósito: dizer "e-mail não cadastrado" contaria a um
// atacante quais e-mails existem na base.
public class CredenciaisInvalidasException extends RuntimeException {

    public CredenciaisInvalidasException() {
        super("E-mail ou senha inválidos.");
    }
}
```

### 7.4 TokenService

```java
package com.busca_facil.backend.auth;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Service;

import com.busca_facil.backend.usuario.Usuario;

// Gera o JWT (JSON Web Token) entregue no login.
// Um JWT tem 3 partes em Base64, separadas por ponto: cabeçalho.conteúdo.assinatura
//   - cabeçalho: o algoritmo da assinatura (HS256);
//   - conteúdo ("claims"): quem é o usuário (sub), quando expira (exp), quem emitiu (iss)...;
//   - assinatura: calculada com o segredo do servidor. Se alguém alterar o conteúdo,
//     a assinatura deixa de bater e o token é recusado.
// O conteúdo NÃO é criptografado (qualquer um decodifica o Base64), por isso nada sigiloso vai nele.
@Service
public class TokenService {

    static final String EMISSOR = "busca-facil";

    private final JwtEncoder encoder;
    private final Clock relogio;
    private final Duration validade;

    public TokenService(JwtEncoder encoder, Clock relogio,
                        @Value("${busca-facil.jwt.validade:2h}") Duration validade) {
        this.encoder = encoder;
        this.relogio = relogio;
        this.validade = validade;
    }

    public String gerar(Usuario usuario) {
        Instant agora = relogio.instant();
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(EMISSOR)                    // iss: quem emitiu
                .subject(usuario.getEmail())        // sub: de quem é o token
                .issuedAt(agora)                    // iat: quando foi emitido
                .expiresAt(agora.plus(validade))    // exp: depois disso, o token não vale mais
                .claim("nome", usuario.getNome())   // claim extra, só informativo
                .build();
        JwsHeader cabecalho = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(cabecalho, claims)).getTokenValue();
    }

    public long validadeEmSegundos() {
        return validade.toSeconds();
    }
}
```

- `JwtEncoder` vem do `SegurancaConfig` (passo 8); aqui só montamos o conteúdo.
- O `Clock` é o mesmo bean do `RelogioConfig` da v0.2. Graças a ele, o teste consegue gerar um token "emitido há 3 horas" para conferir que um token vencido é recusado.
- `@Value("${busca-facil.jwt.validade:2h}") Duration`: o Spring converte `2h` em `Duration` sozinho. O `:2h` é o valor padrão se a propriedade não existir.

### 7.5 AuthService

```java
package com.busca_facil.backend.auth;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.busca_facil.backend.usuario.Usuario;
import com.busca_facil.backend.usuario.UsuarioNaoEncontradoException;
import com.busca_facil.backend.usuario.UsuarioResponse;
import com.busca_facil.backend.usuario.UsuarioService;

// Login: confere e-mail e senha e, se estiverem certos, devolve um token.
@Service
public class AuthService {

    private final UsuarioService usuarioService;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public AuthService(UsuarioService usuarioService, PasswordEncoder passwordEncoder,
                       TokenService tokenService) {
        this.usuarioService = usuarioService;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    @Transactional(readOnly = true)
    public TokenResponse entrar(String email, String senha) {
        Usuario usuario;
        try {
            usuario = usuarioService.buscarPorEmail(email);
        } catch (UsuarioNaoEncontradoException e) {
            throw new CredenciaisInvalidasException(); // mesma resposta da senha errada
        }
        // matches(senhaDigitada, hashGuardado): aplica o BCrypt na senha digitada com o mesmo sal
        // que está dentro do hash e compara. A senha original nunca é "desembaralhada".
        if (!passwordEncoder.matches(senha, usuario.getSenhaHash())) {
            throw new CredenciaisInvalidasException();
        }
        return new TokenResponse(
                tokenService.gerar(usuario),
                "Bearer",
                tokenService.validadeEmSegundos(),
                UsuarioResponse.de(usuario));
    }
}
```

O `try/catch` transforma "usuário não encontrado" (que seria 404) na mesma exceção da senha errada (401). Veja o motivo no passo 2.

### 7.6 AuthController

```java
package com.busca_facil.backend.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.busca_facil.backend.usuario.UsuarioResponse;
import com.busca_facil.backend.usuario.UsuarioService;

@Tag(name = "Autenticação", description = "Cadastro, login e dados do usuário logado")
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UsuarioService usuarioService;
    private final AuthService authService;

    public AuthController(UsuarioService usuarioService, AuthService authService) {
        this.usuarioService = usuarioService;
        this.authService = authService;
    }

    @Operation(summary = "Cria uma conta", description = "A senha é guardada como hash BCrypt, nunca em texto puro.")
    @ApiResponse(responseCode = "201", description = "Conta criada")
    @ApiResponse(responseCode = "400", description = "Dados inválidos (o campo `erros` diz o problema de cada campo)")
    @ApiResponse(responseCode = "409", description = "Já existe uma conta com esse e-mail")
    @PostMapping("/cadastro")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse cadastrar(@Valid @RequestBody CadastroRequest request) {
        return UsuarioResponse.de(usuarioService.cadastrar(request.nome(), request.email(), request.senha()));
    }

    @Operation(summary = "Entra (login)",
            description = "Devolve um token JWT. Envie-o nas rotas protegidas no cabeçalho "
                    + "`Authorization: Bearer <token>` (no Swagger, use o botão **Authorize**).")
    @ApiResponse(responseCode = "200", description = "Login feito; o corpo traz o token")
    @ApiResponse(responseCode = "400", description = "E-mail ou senha em branco")
    @ApiResponse(responseCode = "401", description = "E-mail ou senha inválidos")
    @PostMapping("/login")
    public TokenResponse entrar(@Valid @RequestBody LoginRequest request) {
        return authService.entrar(request.email(), request.senha());
    }

    // @AuthenticationPrincipal Jwt: o Spring Security já validou o token e entrega o conteúdo dele.
    // O "subject" (sub) é o e-mail que colocamos no TokenService.
    @Operation(summary = "Dados do usuário logado")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Usuário dono do token")
    @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado")
    @GetMapping("/eu")
    public UsuarioResponse eu(@AuthenticationPrincipal Jwt jwt) {
        return UsuarioResponse.de(usuarioService.buscarPorEmail(jwt.getSubject()));
    }
}
```

- `@ResponseStatus(HttpStatus.CREATED)`: devolve 201 sem precisar de `ResponseEntity` (não há um `/usuarios/{id}` para pôr no `Location`).
- `@AuthenticationPrincipal Jwt jwt`: quando a requisição chega aqui, o Spring Security já validou o token; esse parâmetro entrega o conteúdo dele. `jwt.getSubject()` é o e-mail.
- `@SecurityRequirement(name = "bearerAuth")`: mostra o cadeado no Swagger (as outras rotas protegidas ganham o cadeado automaticamente, no passo 10).

---

## 8. SegurancaConfig

**Arquivo novo:** `backend/src/main/java/com/busca_facil/backend/config/SegurancaConfig.java`:

```java
package com.busca_facil.backend.config;

import java.nio.charset.StandardCharsets;

import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.nimbusds.jose.jwk.source.ImmutableSecret;

// Configuração do Spring Security.
//
// Como funciona: o Spring Security coloca uma "cadeia de filtros" (SecurityFilterChain) NA FRENTE
// dos controllers. Toda requisição passa por ela antes de chegar ao controller:
//   1. o filtro do Resource Server procura o cabeçalho "Authorization: Bearer <token>";
//   2. se houver token, confere a assinatura e a validade (exp) com o JwtDecoder;
//   3. as regras de authorizeHttpRequests decidem se a rota precisa de usuário logado;
//   4. se precisar e não houver token válido, a requisição para aqui com 401.
@Configuration
public class SegurancaConfig {

    // Rotas abertas: leitura do catálogo, cadastro, login e a documentação.
    private static final String[] ROTAS_DE_LEITURA = {"/produtos/**", "/lojas/**", "/ofertas/**"};
    private static final String[] ROTAS_DA_DOCUMENTACAO = {"/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**"};

    @Bean
    public SecurityFilterChain filtrosDeSeguranca(HttpSecurity http,
                                                  AuthenticationEntryPoint respostaNaoAutenticado) throws Exception {
        http
                // CSRF protege sites que usam COOKIE de sessão. Nossa API não usa cookie: o token vai
                // num cabeçalho que o navegador não envia sozinho, então o CSRF não se aplica.
                .csrf(csrf -> csrf.disable())
                // STATELESS: o servidor não guarda sessão. Cada requisição se identifica pelo token.
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(regras -> regras
                        .requestMatchers(HttpMethod.GET, ROTAS_DE_LEITURA).permitAll()
                        .requestMatchers(HttpMethod.POST, "/auth/cadastro", "/auth/login").permitAll()
                        .requestMatchers(ROTAS_DA_DOCUMENTACAO).permitAll()
                        .requestMatchers("/error").permitAll()
                        // Todo o resto (criar, alterar, remover, /auth/eu) exige login.
                        .anyRequest().authenticated())
                // Liga a validação de JWT (usa o bean JwtDecoder abaixo).
                .oauth2ResourceServer(rs -> rs
                        .jwt(Customizer.withDefaults())
                        .authenticationEntryPoint(respostaNaoAutenticado))
                // Sem token numa rota protegida (caso 4 acima): mesma resposta.
                .exceptionHandling(erros -> erros.authenticationEntryPoint(respostaNaoAutenticado));
        return http.build();
    }

    // O que responder quando falta login. Em vez de montar o JSON aqui, repassamos a exceção para o
    // mecanismo de @ExceptionHandler do Spring MVC. Assim o TratadorDeErros responde, no mesmo
    // formato ProblemDetail de todos os outros erros da API.
    @Bean
    public AuthenticationEntryPoint respostaNaoAutenticado(
            @Qualifier("handlerExceptionResolver") HandlerExceptionResolver resolvedorDeErros) {
        return (requisicao, resposta, excecao) ->
                resolvedorDeErros.resolveException(requisicao, resposta, null, excecao);
    }

    // BCrypt: algoritmo de hash feito para senhas. É lento de propósito (o "custo", 10 por padrão,
    // faz 2^10 rodadas), o que torna inviável testar bilhões de senhas por força bruta, e usa um
    // sal aleatório por senha, o que impede comparar hashes prontos (rainbow tables).
    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    // ---------- JWT ----------
    // HS256 = HMAC com SHA-256: a MESMA chave secreta assina (no login) e confere (em cada requisição).
    // Ela vem da variável JWT_SEGREDO do .env e nunca vai para o Git.

    @Bean
    public SecretKey chaveDoJwt(@Value("${busca-facil.jwt.segredo}") String segredo) {
        byte[] bytes = segredo.getBytes(StandardCharsets.UTF_8);
        if (bytes.length < 32) {
            // HS256 exige chave de pelo menos 256 bits (32 bytes). Falhar cedo, com mensagem clara,
            // é melhor do que descobrir no primeiro login.
            throw new IllegalStateException(
                    "JWT_SEGREDO precisa ter pelo menos 32 caracteres (tem " + bytes.length + ").");
        }
        return new SecretKeySpec(bytes, "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecretKey chaveDoJwt) {
        return new NimbusJwtEncoder(new ImmutableSecret<>(chaveDoJwt));
    }

    @Bean
    public JwtDecoder jwtDecoder(SecretKey chaveDoJwt) {
        return NimbusJwtDecoder.withSecretKey(chaveDoJwt).macAlgorithm(MacAlgorithm.HS256).build();
    }
}
```

Pontos importantes:

- **Ordem das regras:** o Spring testa as regras de cima para baixo e usa a **primeira** que casar. Por isso as específicas (`GET /produtos/**` livre) vêm antes da geral (`anyRequest().authenticated()`).
- `/**` casa com qualquer coisa abaixo: `GET /produtos/**` libera `/produtos`, `/produtos/5`, `/produtos/5/precos`...
- `/error`: quando algo dá errado, o Spring encaminha internamente para `/error`. Sem liberá-lo, um erro qualquer viraria 401.
- **Resposta 401 pelo TratadorDeErros:** o filtro de segurança roda **antes** do Spring MVC, então o `@RestControllerAdvice` não "vê" essas exceções sozinho. O `HandlerExceptionResolver` é o mecanismo que o Spring MVC usa para achar o `@ExceptionHandler` certo; chamando-o no `AuthenticationEntryPoint`, levamos a exceção até o `TratadorDeErros`. Resultado: um único lugar formata todos os erros. O `@Qualifier("handlerExceptionResolver")` escolhe o resolvedor principal (há mais de um bean desse tipo).
- **Checagem do tamanho da chave:** falhar na inicialização, com uma frase clara, é melhor que descobrir o problema no primeiro login.

---

## 9. TratadorDeErros

**Arquivo:** `backend/src/main/java/com/busca_facil/backend/erro/TratadorDeErros.java`. Acrescente os imports:

```java
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;

import com.busca_facil.backend.auth.CredenciaisInvalidasException;
```

E, antes do último `}` da classe:

```java
    // ---------- v0.3: autenticação -> 401 Unauthorized ----------
    // O cabeçalho WWW-Authenticate: Bearer é o padrão HTTP para dizer "esta rota pede um token Bearer".

    // Login com e-mail ou senha errados.
    @ExceptionHandler(CredenciaisInvalidasException.class)
    public ResponseEntity<ProblemDetail> credenciaisInvalidas(CredenciaisInvalidasException ex) {
        return naoAutenticado("Credenciais inválidas", ex.getMessage());
    }

    // Lançada pelo Spring Security (e repassada pelo SegurancaConfig): rota protegida sem token,
    // ou com token adulterado/expirado.
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> semLogin(AuthenticationException ex) {
        String detalhe = ex instanceof InvalidBearerTokenException
                ? "Token inválido ou expirado. Entre novamente."
                : "Faça login para continuar.";
        return naoAutenticado("Não autenticado", detalhe);
    }

    private ResponseEntity<ProblemDetail> naoAutenticado(String titulo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, detalhe);
        problema.setTitle(titulo);
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .body(problema);
    }
```

- `AuthenticationException` é a mãe de todas as falhas de autenticação do Spring Security. `InvalidBearerTokenException` é a filha específica de "veio um token, mas ele é inválido ou venceu". Assim damos mensagens diferentes para "esqueceu de entrar" e "sua sessão venceu".
- Aqui devolvemos `ResponseEntity<ProblemDetail>` (e não só `ProblemDetail`) para poder incluir o cabeçalho `WWW-Authenticate`.

---

## 10. Swagger

**Arquivo:** `backend/src/main/java/com/busca_facil/backend/config/OpenApiConfig.java`. Versão completa:

```java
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

                        - **Autenticação**: leitura é aberta; criar, alterar e remover exigem login. \
                        Crie uma conta em `POST /auth/cadastro`, entre em `POST /auth/login`, copie o `token` \
                        e clique em **Authorize** (cadeado) para enviá-lo nas próximas chamadas.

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

            // 3) As rotas protegidas: as mesmas regras do SegurancaConfig (toda escrita fora de /auth).
            //    Cada uma ganha o cadeado na página e a resposta 401 documentada.
            openApi.getPaths().forEach((caminho, rota) -> rota.readOperationsMap().forEach((metodo, operacao) -> {
                boolean protegida = metodo != PathItem.HttpMethod.GET && !caminho.startsWith("/auth");
                if (protegida) {
                    operacao.addSecurityItem(new SecurityRequirement().addList(ESQUEMA_DE_SEGURANCA));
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
```

O que mudou em relação ao guia do Swagger:

- versão `v0.3` e um item "Autenticação" na descrição;
- `components.addSecuritySchemes("bearerAuth", ...)`: declara que a API usa token Bearer. É isso que faz aparecer o botão **Authorize**;
- no customizador, o item 3: toda operação que não é `GET` e não está em `/auth` ganha o cadeado (`addSecurityItem`) e a resposta 401 documentada. A regra é a mesma do `SegurancaConfig`, então os dois precisam andar juntos se as regras mudarem.

E no teste `DocumentacaoApiTest`, troque `value("v0.2")` por `value("v0.3")`.

---

## 11. Ajustar testes

Rode `./mvnw test` agora e **15 testes de controller falham**, com 401 ou 403. Isso é esperado e ensina algo importante:

- o `@WebMvcTest` carrega só a camada web (controllers, `@RestControllerAdvice`...), **não** as nossas classes `@Configuration`;
- então vale a segurança **padrão** do Spring: tudo fechado (401) e CSRF ligado (403 em POST).

A correção, nos três arquivos `ProdutoControllerTest`, `LojaControllerTest` e `OfertaControllerTest`:

1. `@Import(SegurancaConfig.class)` na classe: passam a valer as nossas regras;
2. `.with(jwt())` em toda requisição de escrita (`post`, `put`, `delete`): simula um usuário logado sem gerar token de verdade. O `jwt()` vem do `spring-security-test`.

Diferença no `ProdutoControllerTest` (os outros dois seguem o mesmo padrão):

```diff
@@ -7,6 +7,7 @@ import static org.mockito.Mockito.doThrow;
 import static org.mockito.Mockito.never;
 import static org.mockito.Mockito.verify;
 import static org.mockito.Mockito.when;
+import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
 import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
 import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
 import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
@@ -20,15 +21,22 @@ import java.util.List;
 import org.junit.jupiter.api.Test;
 import org.springframework.beans.factory.annotation.Autowired;
 import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
+import org.springframework.context.annotation.Import;
 import org.springframework.http.MediaType;
 import org.springframework.test.context.bean.override.mockito.MockitoBean;
 import org.springframework.test.web.servlet.MockMvc;
 
+import com.busca_facil.backend.config.SegurancaConfig;
+
 // @WebMvcTest: sobe só a camada web (controller, JSON, validação, @RestControllerAdvice).
 // Sem banco e sem servidor: o MockMvc simula as requisições HTTP em memória.
 // O ProdutoService é substituído por um mock (@MockitoBean).
 // Os @RestControllerAdvice (TratadorDeErros) são carregados automaticamente.
+// @Import(SegurancaConfig.class): o @WebMvcTest não carrega classes @Configuration nossas.
+// Sem isto, valeria a segurança PADRÃO do Spring (tudo fechado, com CSRF), e não as nossas regras.
+// .with(jwt()) nas escritas simula um usuário logado, sem precisar gerar um token de verdade.
 @WebMvcTest(ProdutoController.class)
+@Import(SegurancaConfig.class)
 class ProdutoControllerTest {
 
     @Autowired
@@ -63,7 +71,7 @@ class ProdutoControllerTest {
     void criarDevolve201ComLocation() throws Exception {
         when(service.criar(any(Produto.class))).thenReturn(produto(10L, "Mouse sem fio"));
 
-        mvc.perform(post("/produtos")
+        mvc.perform(post("/produtos").with(jwt())
                         .contentType(MediaType.APPLICATION_JSON)
                         .content("""
                                 { "nome": "Mouse sem fio", "categoria": "Periféricos" }
@@ -76,7 +84,7 @@ class ProdutoControllerTest {
 
     @Test
     void criarSemNomeDevolve400ENaoChamaService() throws Exception {
-        mvc.perform(post("/produtos")
+        mvc.perform(post("/produtos").with(jwt())
                         .contentType(MediaType.APPLICATION_JSON)
                         .content("""
                                 { "nome": "", "categoria": "Periféricos" }
@@ -92,7 +100,7 @@ class ProdutoControllerTest {
     void atualizarDevolve200() throws Exception {
         when(service.atualizar(eq(1L), any(Produto.class))).thenReturn(produto(1L, "Mouse gamer"));
 
-        mvc.perform(put("/produtos/1")
+        mvc.perform(put("/produtos/1").with(jwt())
                         .contentType(MediaType.APPLICATION_JSON)
                         .content("""
                                 { "nome": "Mouse gamer" }
@@ -103,7 +111,7 @@ class ProdutoControllerTest {
 
     @Test
     void removerDevolve204() throws Exception {
-        mvc.perform(delete("/produtos/1"))
+        mvc.perform(delete("/produtos/1").with(jwt()))
                 .andExpect(status().isNoContent());
 
         verify(service).remover(1L);
@@ -113,7 +121,7 @@ class ProdutoControllerTest {
     void removerInexistenteDevolve404() throws Exception {
         doThrow(new ProdutoNaoEncontradoException(7L)).when(service).remover(7L);
 
-        mvc.perform(delete("/produtos/7"))
+        mvc.perform(delete("/produtos/7").with(jwt()))
                 .andExpect(status().isNotFound());
     }
```

No `LojaControllerTest`, acrescente também um teste que confere a regra nova:

```java
    // v0.3: as regras do SegurancaConfig valem aqui por causa do @Import.
    @Test
    void criarSemLoginDevolve401ENaoChamaService() throws Exception {
        mvc.perform(post("/lojas")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Kabum" }
                                """))
                .andExpect(status().isUnauthorized());

        verify(service, never()).criar(any());
    }
```

No `LojaControllerTest` e no `OfertaControllerTest`, a mudança é a mesma: os imports (`jwt`, `Import`, `SegurancaConfig`), o comentário, o `@Import(SegurancaConfig.class)` abaixo do `@WebMvcTest` e `.with(jwt())` logo depois de cada `post(...)`, `put(...)` e `delete(...)`. Os `get(...)` ficam como estão: a leitura é livre.

---

## 12. Testes novos

### 12.1 UsuarioServiceTest (unitário, Mockito)

`backend/src/test/java/com/busca_facil/backend/usuario/UsuarioServiceTest.java`:

```java
package com.busca_facil.backend.usuario;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

// Teste unitário: sem Spring, sem banco. Repository e PasswordEncoder são mocks.
@ExtendWith(MockitoExtension.class)
class UsuarioServiceTest {

    @Mock
    private UsuarioRepository repository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @InjectMocks
    private UsuarioService service;

    @Test
    void cadastrarGuardaOHashDaSenhaEOEmailEmMinusculas() {
        when(repository.existsByEmail("victor@email.com")).thenReturn(false);
        when(passwordEncoder.encode("senhaSegura123")).thenReturn("$2a$10$hashFalso");
        when(repository.save(any(Usuario.class))).thenAnswer(chamada -> chamada.getArgument(0));

        Usuario salvo = service.cadastrar("  Victor  ", " Victor@Email.COM ", "senhaSegura123");

        assertThat(salvo.getNome()).isEqualTo("Victor");
        assertThat(salvo.getEmail()).isEqualTo("victor@email.com");
        assertThat(salvo.getSenhaHash()).isEqualTo("$2a$10$hashFalso"); // o hash, nunca a senha
    }

    @Test
    void cadastrarComEmailRepetidoLancaIllegalStateENaoSalva() {
        when(repository.existsByEmail("victor@email.com")).thenReturn(true);

        assertThatThrownBy(() -> service.cadastrar("Victor", "VICTOR@email.com", "senhaSegura123"))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("victor@email.com");

        verify(repository, never()).save(any());
    }
}
```

`thenAnswer(chamada -> chamada.getArgument(0))`: faz o mock do `save` devolver o próprio objeto recebido, como o repository real faria.

### 12.2 AuthServiceTest (unitário, Mockito)

`backend/src/test/java/com/busca_facil/backend/auth/AuthServiceTest.java`:

```java
package com.busca_facil.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.busca_facil.backend.usuario.Usuario;
import com.busca_facil.backend.usuario.UsuarioNaoEncontradoException;
import com.busca_facil.backend.usuario.UsuarioService;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UsuarioService usuarioService;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private TokenService tokenService;

    @InjectMocks
    private AuthService service;

    private Usuario usuario() {
        Usuario u = new Usuario();
        u.setId(1L);
        u.setNome("Victor");
        u.setEmail("victor@email.com");
        u.setSenhaHash("$2a$10$hashFalso");
        return u;
    }

    @Test
    void senhaCorretaDevolveToken() {
        Usuario victor = usuario();
        when(usuarioService.buscarPorEmail("victor@email.com")).thenReturn(victor);
        when(passwordEncoder.matches("senhaSegura123", "$2a$10$hashFalso")).thenReturn(true);
        when(tokenService.gerar(victor)).thenReturn("token.jwt.aqui");
        when(tokenService.validadeEmSegundos()).thenReturn(7200L);

        TokenResponse resposta = service.entrar("victor@email.com", "senhaSegura123");

        assertThat(resposta.token()).isEqualTo("token.jwt.aqui");
        assertThat(resposta.tipo()).isEqualTo("Bearer");
        assertThat(resposta.usuario().email()).isEqualTo("victor@email.com");
    }

    @Test
    void senhaErradaLancaCredenciaisInvalidasENaoGeraToken() {
        when(usuarioService.buscarPorEmail("victor@email.com")).thenReturn(usuario());
        when(passwordEncoder.matches("errada", "$2a$10$hashFalso")).thenReturn(false);

        assertThatThrownBy(() -> service.entrar("victor@email.com", "errada"))
                .isInstanceOf(CredenciaisInvalidasException.class);

        verify(tokenService, never()).gerar(any());
    }

    @Test
    void emailInexistenteDaAMesmaRespostaDaSenhaErrada() {
        when(usuarioService.buscarPorEmail("ninguem@email.com"))
                .thenThrow(new UsuarioNaoEncontradoException("ninguem@email.com"));

        // Mesma exceção e mesma mensagem: quem tenta adivinhar não descobre quais e-mails existem.
        assertThatThrownBy(() -> service.entrar("ninguem@email.com", "qualquer"))
                .isInstanceOf(CredenciaisInvalidasException.class)
                .hasMessage("E-mail ou senha inválidos.");
    }
}
```

### 12.3 AutenticacaoIntegracaoTest (integração, tudo de verdade)

`backend/src/test/java/com/busca_facil/backend/auth/AutenticacaoIntegracaoTest.java`:

```java
package com.busca_facil.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.busca_facil.backend.usuario.Usuario;
import com.busca_facil.backend.usuario.UsuarioRepository;

import com.jayway.jsonpath.JsonPath;

// Teste de integração do fluxo completo, com tudo de verdade: filtros do Spring Security,
// BCrypt, geração e validação do JWT, TratadorDeErros e banco H2.
// @Transactional: cada teste roda numa transação desfeita no fim, então um não "suja" o outro.
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AutenticacaoIntegracaoTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private JwtEncoder jwtEncoder;

    private static final String LOJA = """
            { "nome": "Loja do Teste", "site": "https://loja.teste" }
            """;

    private void cadastrar(String email, String senha) throws Exception {
        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Victor", "email": "%s", "senha": "%s" }
                                """.formatted(email, senha)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.senha").doesNotExist())
                .andExpect(jsonPath("$.senhaHash").doesNotExist());
    }

    private String entrar(String email, String senha) throws Exception {
        String json = mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "%s", "senha": "%s" }
                                """.formatted(email, senha)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(json, "$.token");
    }

    @Test
    void cadastroLoginEEscritaComToken() throws Exception {
        cadastrar("victor@email.com", "senhaSegura123");
        String token = entrar("victor@email.com", "senhaSegura123");

        mvc.perform(post("/lojas").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(LOJA))
                .andExpect(status().isCreated());

        mvc.perform(get("/auth/eu").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("victor@email.com"));
    }

    @Test
    void senhaFicaGuardadaComoHashBCrypt() throws Exception {
        cadastrar("hash@email.com", "senhaSegura123");

        Usuario salvo = usuarioRepository.findByEmail("hash@email.com").orElseThrow();
        assertThat(salvo.getSenhaHash())
                .isNotEqualTo("senhaSegura123")
                .startsWith("$2"); // prefixo dos hashes BCrypt
    }

    @Test
    void escritaSemTokenDevolve401ELeituraContinuaAberta() throws Exception {
        mvc.perform(post("/lojas").contentType(MediaType.APPLICATION_JSON).content(LOJA))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.detail").value("Faça login para continuar."));

        mvc.perform(get("/lojas")).andExpect(status().isOk());
    }

    @Test
    void tokenAdulteradoOuExpiradoDevolve401() throws Exception {
        cadastrar("token@email.com", "senhaSegura123");
        String token = entrar("token@email.com", "senhaSegura123");

        // Troca o 1º caractere da assinatura (a 3ª parte do token): ela deixa de bater com o conteúdo.
        int inicioDaAssinatura = token.lastIndexOf('.') + 1;
        char trocado = token.charAt(inicioDaAssinatura) == 'A' ? 'B' : 'A';
        String adulterado = token.substring(0, inicioDaAssinatura) + trocado
                + token.substring(inicioDaAssinatura + 1);
        mvc.perform(get("/auth/eu").header("Authorization", "Bearer " + adulterado))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("Token inválido ou expirado. Entre novamente."));

        // Token emitido há 3 horas, com validade de 2 horas: já expirou.
        Clock tresHorasAtras = Clock.fixed(Instant.now().minus(Duration.ofHours(3)), ZoneOffset.UTC);
        Usuario usuario = usuarioRepository.findByEmail("token@email.com").orElseThrow();
        String expirado = new TokenService(jwtEncoder, tresHorasAtras, Duration.ofHours(2)).gerar(usuario);
        mvc.perform(get("/auth/eu").header("Authorization", "Bearer " + expirado))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void loginComSenhaErradaDevolve401EEmailRepetidoDevolve409() throws Exception {
        cadastrar("erro@email.com", "senhaSegura123");

        mvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "email": "erro@email.com", "senha": "senhaErrada99" }
                                """))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.detail").value("E-mail ou senha inválidos."));

        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Outro", "email": "ERRO@email.com", "senha": "outraSenha123" }
                                """))
                .andExpect(status().isConflict());
    }

    @Test
    void cadastroComSenhaCurtaEEmailInvalidoDevolve400() throws Exception {
        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Victor", "email": "nao-e-email", "senha": "123" }
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.erros.email").value("deve ser um e-mail válido"))
                .andExpect(jsonPath("$.erros.senha").value("deve ter entre 8 e 72 caracteres"));
    }
}
```

- Aqui não há mock nem `jwt()`: o teste faz cadastro e login de verdade e usa o token devolvido. É o teste que prova que as peças se encaixam.
- `JsonPath.read(json, "$.token")` lê um campo do JSON (a biblioteca JsonPath vem com o starter de testes).
- O token "adulterado" troca um caractere da assinatura; o "expirado" é gerado com um `Clock` fixo 3 horas no passado. Os dois devem dar 401.

---

## 13. Rodar

### 13.1 Testes

Em `backend/`:

```bash
./mvnw test
```

Saída esperada no fim:

```
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0 -- in com.busca_facil.backend.auth.AutenticacaoIntegracaoTest
[INFO] Tests run: 3, Failures: 0, Errors: 0, Skipped: 0 -- in com.busca_facil.backend.auth.AuthServiceTest
...
[INFO] Tests run: 53, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

### 13.2 A API de verdade

Na raiz (com o `JWT_SEGREDO` no `.env`):

```bash
docker compose up -d --build
```

**Sem Docker** (Docker Desktop fechado), dá para rodar a API com o H2 em memória dos testes. A chave vem do seu `.env` (o `application.properties` principal o importa):

```bash
cd backend
./mvnw spring-boot:run -Dspring-boot.run.useTestClasspath=true "-Dspring-boot.run.arguments=--spring.datasource.url=jdbc:h2:mem:demo;MODE=MySQL --spring.datasource.username=sa --spring.datasource.password= --spring.jpa.hibernate.ddl-auto=create-drop"
```

Os passos 1 a 5 abaixo funcionam igual; o 6 (ver o hash com `docker exec`) precisa do MySQL. Os dados somem ao parar.

A tabela `usuario` é criada sozinha pelo Hibernate. Teste com `curl` no Git Bash. Lembre a dica do CLAUDE.md: para acentos, mande o corpo de um **arquivo UTF-8** com `--data-binary @arquivo`. Crie três arquivos na raiz (eles não precisam ir para o Git):

`cadastro.json`:
```json
{"nome":"Victor Hugo","email":"victor@email.com","senha":"senhaSegura123"}
```

`login.json`:
```json
{"email":"victor@email.com","senha":"senhaSegura123"}
```

`loja.json`:
```json
{"nome":"Mercado Livre","site":"https://www.mercadolivre.com.br"}
```

**1. Criar a conta:**

```bash
curl -i -X POST localhost:8080/auth/cadastro -H "Content-Type: application/json" --data-binary @cadastro.json
```

- `-i` mostra também a linha de status e os cabeçalhos; `-X POST` escolhe o método; `-H` acrescenta um cabeçalho.

Saída observada (status e corpo):

```
HTTP/1.1 201
{"id":1,"nome":"Victor Hugo","email":"victor@email.com"}
```

**2. Escrever sem token:**

```bash
curl -i -X POST localhost:8080/lojas -H "Content-Type: application/json" --data-binary @loja.json
```

```
HTTP/1.1 401
WWW-Authenticate: Bearer
{"detail":"Faça login para continuar.","instance":"/lojas","status":401,"title":"Não autenticado"}
```

**3. Entrar:**

```bash
curl -X POST localhost:8080/auth/login -H "Content-Type: application/json" --data-binary @login.json
```

```
{"token":"eyJhbGciOiJIUzI1NiJ9.eyJpc3MiOiJidXNjYS1mYWNpbCIsInN1YiI6InZpY3RvckBlbWFpbC5jb20iLCJub21lIjoiVmljdG9yIEh1Z28iLCJleHAiOjE3OTcwMTQzODksImlhdCI6MTc5NzAwNzE4OX0._4yAWCFR2s-...","tipo":"Bearer","expiraEmSegundos":7200,"usuario":{"id":1,"nome":"Victor Hugo","email":"victor@email.com"}}
```

Guarde o token numa variável do terminal (copie só o texto entre as aspas do `token`):

```bash
TOKEN="eyJhbGciOi..."
```

Curiosidade: o conteúdo do token é só Base64. Pegue a parte do meio e decodifique:

```bash
echo "$TOKEN" | cut -d. -f2 | base64 -d
```

- `cut -d. -f2` corta o texto nos pontos (`-d.`) e pega o 2º pedaço (`-f2`); `base64 -d` decodifica.

```
{"iss":"busca-facil","sub":"victor@email.com","nome":"Victor Hugo","exp":1797014389,"iat":1797007189}
```

(Pode aparecer um aviso `invalid input` no fim: o JWT corta o `=` do final do Base64. O conteúdo aparece mesmo assim.) Isso mostra, na prática, que o JWT **não esconde** o conteúdo: ele só impede alteração.

**4. Escrever com token:**

```bash
curl -i -X POST localhost:8080/lojas -H "Authorization: Bearer $TOKEN" -H "Content-Type: application/json" --data-binary @loja.json
```

```
HTTP/1.1 201
{"id":2,"nome":"Mercado Livre","site":"https://www.mercadolivre.com.br"}
```

**5. Quem sou eu:**

```bash
curl localhost:8080/auth/eu -H "Authorization: Bearer $TOKEN"
```

```
{"id":1,"nome":"Victor Hugo","email":"victor@email.com"}
```

**6. Conferir o hash no banco:**

```bash
docker exec busca-facil-mysql mysql -u<DB_USER> -p<DB_PASSWORD> busca_facil -e "select id, email, senha_hash from usuario"
```

- `docker exec` roda um comando dentro de um container que já está rodando; aqui, o cliente `mysql` dentro do container do banco. Troque `<DB_USER>` e `<DB_PASSWORD>` pelos valores do seu `.env` (colados, sem espaço depois de `-u` e `-p`).

```
id	email	senha_hash
1	victor@email.com	$2a$10$qMp0U9Gldd/6dUg7StCRtenvWkwe3gW7KoXUO0Sr8Jxc0rx.xy4pO
```

Nenhum sinal de `senhaSegura123`. É essa a evidência de "armazenamento de credenciais adequado" pedida no trabalho.

No PowerShell, o equivalente ao `curl` é `Invoke-RestMethod`, mas é mais simples usar o Git Bash ou o Swagger (abaixo).

### 13.3 Pelo Swagger

1. Abra `http://localhost:8080/swagger-ui.html`. Repare na seção **Autenticação**, no botão **Authorize** e nos cadeados (9 rotas: as 8 escritas e o `GET /auth/eu`).
2. **POST /auth/login** → Try it out → ajuste e-mail e senha → Execute. Copie o valor de `token`.
3. Clique em **Authorize**, cole o token (**sem** a palavra `Bearer`), Authorize, Close.
4. Agora **POST /lojas** funciona (201). Clique em Authorize → Logout e tente de novo: 401.

---

## 14. Commit do backend

1. **Documentação** (o fluxo do projeto pede componente + testes + documento juntos):
   - `docs/autenticacao.md` (novo): conceitos, rotas, como as peças se conectam, configuração, saídas observadas, testes, problemas comuns e limites;
   - `README.md`: tecnologias, a instrução do `JWT_SEGREDO`, a seção "API (v0.3)" com as rotas `/auth`, o item de funcionalidade marcado, a linha do `docs/autenticacao.md` e o status;
   - `docs/CHANGELOG.md`: seção v0.3;
   - `docs/modelo-dados.md`: Usuario marcado como implementado;
   - `CLAUDE.md`: estado do projeto (v0.3), padrão de testes de controller e o `JWT_SEGREDO`.


2. **Commit:**

```bash
git status
git add .env.example docker-compose.yml backend README.md CLAUDE.md docs
git commit -m "feat: adiciona usuarios e login com JWT (v0.3 backend)"
git push -u origin feature/v0.3-backend
```

Confira no `git status` que o `.env` e os arquivos `cadastro.json`, `login.json`, `loja.json` **não** entram (o `git add` acima só pega os caminhos listados; apague os `.json` de teste depois).

3. Abra o PR `feature/v0.3-backend` → `desenvolvimento`. A CI não precisa de `JWT_SEGREDO`: os testes usam a chave do `application.properties` de teste.

---

## 15. Frontend

Depois do backend, o frontend precisa de login: sem ele, toda escrita agora volta 401. Como na v0.2, a branch do frontend parte da do backend (a API nova ainda não está mesclada):

```bash
git checkout feature/v0.3-backend
git checkout -b feature/v0.3-frontend
```

### 15.1 Proxy do Vite

**Arquivo:** `frontend/vite.config.ts`, dentro de `proxy`, depois de `/ofertas`:

```ts
      // v0.3: cadastro, login e /auth/eu.
      '/auth': 'http://localhost:8080',
```

Sem isso, `POST /auth/login` iria para o próprio Vite (porta 5173), que responderia 404.

### 15.2 api.ts: sessão e token

**Arquivo:** `frontend/src/api.ts`. Substitua a função `requisitar` inteira por este bloco (que inclui a função nova, mais as de sessão, login e cadastro):

```ts
// ---------- v0.3: sessão (token de login) ----------

// Igual ao UsuarioResponse do Java.
export type Usuario = {
  id: number
  nome: string
  email: string
}

// O que guardamos depois do login: o token JWT e quem está logado.
export type Sessao = {
  token: string
  usuario: Usuario
}

// localStorage = um "armazenamento chave-valor" do navegador que sobrevive a recarregar a página.
// Guardamos a sessão como texto JSON nesta chave.
const CHAVE_SESSAO = 'busca-facil:sessao'

// Nome do evento que avisa o App que o token expirou (ver requisitar).
export const EVENTO_SESSAO_EXPIRADA = 'busca-facil:sessao-expirada'

export function lerSessao(): Sessao | null {
  const texto = localStorage.getItem(CHAVE_SESSAO)
  if (!texto) return null
  try {
    return JSON.parse(texto) as Sessao
  } catch {
    return null // conteúdo estragado: trata como "não logado"
  }
}

function salvarSessao(sessao: Sessao) {
  localStorage.setItem(CHAVE_SESSAO, JSON.stringify(sessao))
}

export function sair() {
  localStorage.removeItem(CHAVE_SESSAO)
}

// Função central: faz a requisição e transforma respostas de erro em ErroApi.
async function requisitar<T>(url: string, opcoes: RequestInit = {}): Promise<T> {
  // Se houver alguém logado, manda o token em TODA requisição, no cabeçalho
  //   Authorization: Bearer <token>
  // O backend só exige o token nas escritas, mas enviar sempre é mais simples e não atrapalha.
  const sessao = lerSessao()
  const autorizacao: Record<string, string> = sessao ? { Authorization: `Bearer ${sessao.token}` } : {}

  const resposta = await fetch(url, {
    ...opcoes,
    headers: { 'Content-Type': 'application/json', ...autorizacao, ...opcoes.headers },
  })

  // 401 com token enviado = o token venceu (2 h) ou é inválido. Apagamos a sessão e avisamos o App,
  // que volta a mostrar o formulário de login.
  if (resposta.status === 401 && sessao) {
    sair()
    window.dispatchEvent(new Event(EVENTO_SESSAO_EXPIRADA))
  }

  if (!resposta.ok) {
    // Tenta ler o corpo do erro; se não for JSON (ex.: backend fora do ar), usa uma mensagem genérica.
    const problema = await resposta.json().catch(() => null)
    throw new ErroApi(
      resposta.status,
      problema?.detail ?? `Erro ${resposta.status} ao falar com o servidor.`,
      problema?.erros ?? {},
    )
  }

  // 204 No Content (remoção) não tem corpo para ler.
  if (resposta.status === 204) return undefined as T
  return resposta.json()
}

// POST /auth/login: confere e-mail e senha; se der certo, guarda a sessão.
export async function entrar(email: string, senha: string): Promise<Sessao> {
  const resposta = await requisitar<{ token: string; usuario: Usuario }>('/auth/login', {
    method: 'POST',
    body: JSON.stringify({ email, senha }),
  })
  const sessao = { token: resposta.token, usuario: resposta.usuario }
  salvarSessao(sessao)
  return sessao
}

// POST /auth/cadastro e, em seguida, login automático com a mesma senha.
export async function cadastrar(nome: string, email: string, senha: string): Promise<Sessao> {
  await requisitar<Usuario>('/auth/cadastro', {
    method: 'POST',
    body: JSON.stringify({ nome, email, senha }),
  })
  return entrar(email, senha)
}
```

- **`localStorage`**: armazenamento do navegador, por site, que sobrevive a recarregar a página e a fechar o navegador. Guardamos a sessão como JSON numa chave nossa. Abra o DevTools (F12) → Application → Local Storage → `http://127.0.0.1:5173` para vê-la.
- **`Authorization: Bearer`** vai em toda requisição quando há sessão. O backend ignora o token nas rotas livres, então não atrapalha.
- **401 com token** significa que ele venceu: o `api.ts` apaga a sessão e dispara um **evento** do navegador (`window.dispatchEvent`). O `App` escuta esse evento e volta a mostrar o login. Usar um evento evita que o `api.ts` (que não é componente) precise conhecer o estado do React.
- `cadastrar` faz o cadastro e, em seguida, o login com a mesma senha: a pessoa cria a conta e já entra.

### 15.3 PainelLogin (componente novo)

`frontend/src/components/PainelLogin.tsx`:

```tsx
import { useState, type FormEvent } from 'react'
import { cadastrar, entrar, ErroApi, type Sessao } from '../api'

type Props = {
  aoEntrar: (sessao: Sessao) => void // o App guarda quem está logado
}

// Formulário de login com a opção de criar conta.
// "modo" decide qual das duas versões do formulário aparece.
export default function PainelLogin({ aoEntrar }: Props) {
  const [modo, setModo] = useState<'entrar' | 'cadastrar'>('entrar')
  const [nome, setNome] = useState('')
  const [email, setEmail] = useState('')
  const [senha, setSenha] = useState('')
  const [erro, setErro] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setErro(null)
    setEnviando(true)
    try {
      const sessao = modo === 'entrar' ? await entrar(email, senha) : await cadastrar(nome, email, senha)
      setSenha('') // não deixa a senha parada na memória do formulário
      aoEntrar(sessao)
    } catch (e) {
      // 401 (senha errada), 409 (e-mail já cadastrado) e 400 (campo inválido) chegam como ErroApi.
      setErro(e instanceof ErroApi ? (Object.values(e.erros)[0] ?? e.message) : 'Erro ao falar com o servidor.')
    } finally {
      setEnviando(false)
    }
  }

  function alternarModo() {
    setModo(modo === 'entrar' ? 'cadastrar' : 'entrar')
    setErro(null)
  }

  return (
    <form className="login" onSubmit={enviar} aria-label={modo === 'entrar' ? 'Entrar' : 'Criar conta'}>
      {modo === 'cadastrar' && (
        <input placeholder="Seu nome" value={nome} onChange={(e) => setNome(e.target.value)} />
      )}
      {/* type="email" e type="password": o navegador valida o formato e esconde a senha. */}
      <input type="email" placeholder="E-mail" autoComplete="username"
        value={email} onChange={(e) => setEmail(e.target.value)} />
      <input type="password" placeholder="Senha" autoComplete={modo === 'entrar' ? 'current-password' : 'new-password'}
        value={senha} onChange={(e) => setSenha(e.target.value)} />
      <button type="submit" disabled={enviando}>{modo === 'entrar' ? 'Entrar' : 'Criar conta'}</button>
      <button type="button" className="secundario" onClick={alternarModo}>
        {modo === 'entrar' ? 'Criar conta' : 'Já tenho conta'}
      </button>
      {erro && <p className="erro">{erro}</p>}
    </form>
  )
}
```

- Um só componente com dois **modos** (`entrar` e `cadastrar`): o campo "Seu nome" só aparece no modo cadastrar.
- `type="password"` esconde a senha; `autoComplete` ajuda o gerenciador de senhas do navegador a oferecer salvar ou preencher.
- `aria-label` no `<form>` dá um nome acessível ao formulário (leitores de tela e os testes o encontram por ele).

### 15.4 App.tsx

**Arquivo:** `frontend/src/App.tsx`. Versão completa (as partes novas estão marcadas com `v0.3`):

```tsx
import { useEffect, useState } from 'react'
import {
  atualizarProduto,
  criarProduto,
  ErroApi,
  EVENTO_SESSAO_EXPIRADA,
  lerSessao,
  listarLojas,
  listarProdutos,
  removerProduto,
  sair,
  type DadosProduto,
  type Loja,
  type Produto,
  type Sessao,
} from './api'
import BarraDeBusca from './components/BarraDeBusca'
import CartaoProduto from './components/CartaoProduto'
import FormularioProduto from './components/FormularioProduto'
import GerenciarLojas from './components/GerenciarLojas'
import PainelLogin from './components/PainelLogin'
import PainelPrecos from './components/PainelPrecos'

const MENSAGEM_SEM_BACKEND =
  'Não foi possível carregar os produtos. O backend está rodando na porta 8080?'

// Componente principal: guarda o estado da tela e coordena os componentes filhos.
export default function App() {
  const [produtos, setProdutos] = useState<Produto[]>([])
  const [termo, setTermo] = useState('')
  const [carregando, setCarregando] = useState(true)
  const [erro, setErro] = useState<string | null>(null)
  const [emEdicao, setEmEdicao] = useState<Produto | null>(null)
  const [lojas, setLojas] = useState<Loja[]>([])
  const [comPrecosAbertos, setComPrecosAbertos] = useState<Produto | null>(null)
  // v0.3: quem está logado. Começa com o que estiver salvo no navegador (login de antes).
  const [sessao, setSessao] = useState<Sessao | null>(lerSessao)

  async function carregar(nome: string) {
    setCarregando(true)
    setErro(null)
    try {
      setProdutos(await listarProdutos(nome))
    } catch {
      setErro(MENSAGEM_SEM_BACKEND)
    } finally {
      setCarregando(false)
    }
  }

  // Executa uma vez, quando a tela abre ([] = sem dependências): carrega produtos e lojas.
  // O "carregando" já começa como true, então aqui só esperamos a resposta.
  useEffect(() => {
    listarProdutos()
      .then(setProdutos)
      .catch(() => setErro(MENSAGEM_SEM_BACKEND))
      .finally(() => setCarregando(false))
    listarLojas()
      .then(setLojas)
      .catch(() => setErro(MENSAGEM_SEM_BACKEND))
  }, [])

  // v0.3: quando o api.ts avisa que o token expirou, volta a mostrar o formulário de login.
  // O "return" remove o ouvinte quando o App sai da tela (boa prática de efeitos com eventos).
  useEffect(() => {
    const expirou = () => {
      setSessao(null)
      setErro('Sua sessão expirou. Entre novamente para continuar.')
    }
    window.addEventListener(EVENTO_SESSAO_EXPIRADA, expirou)
    return () => window.removeEventListener(EVENTO_SESSAO_EXPIRADA, expirou)
  }, [])

  function encerrarSessao() {
    sair()
    setSessao(null)
  }

  async function carregarLojas() {
    setLojas(await listarLojas())
  }

  function buscar(novoTermo: string) {
    setTermo(novoTermo)
    carregar(novoTermo)
  }

  async function salvar(dados: DadosProduto) {
    if (emEdicao) {
      await atualizarProduto(emEdicao.id, dados)
      setEmEdicao(null)
    } else {
      await criarProduto(dados)
    }
    await carregar(termo) // recarrega a lista para mostrar a mudança
  }

  async function remover(produto: Produto) {
    if (!confirm(`Remover "${produto.nome}"?`)) return
    try {
      await removerProduto(produto.id)
      if (emEdicao?.id === produto.id) setEmEdicao(null)
      if (comPrecosAbertos?.id === produto.id) setComPrecosAbertos(null)
      await carregar(termo)
    } catch (e) {
      // 409 = o produto tem preços registrados; a mensagem vem do backend.
      setErro(e instanceof ErroApi ? e.message : `Não foi possível remover "${produto.nome}".`)
    }
  }

  return (
    <main>
      <header>
        <h1>Busca Fácil</h1>
        <p>Pesquise produtos, compare preços entre lojas e acompanhe o histórico.</p>
        {/* v0.3: logado, mostra o nome e o botão Sair; senão, o formulário de login. */}
        {sessao ? (
          <div className="sessao">
            <span>Olá, <strong>{sessao.usuario.nome}</strong></span>
            <button type="button" className="secundario pequeno" onClick={encerrarSessao}>Sair</button>
          </div>
        ) : (
          <>
            <p className="dica">Entre para cadastrar, alterar e remover dados. A consulta é livre.</p>
            <PainelLogin aoEntrar={(nova) => { setSessao(nova); setErro(null) }} />
          </>
        )}
      </header>

      <BarraDeBusca aoBuscar={buscar} />

      {erro && <p className="erro">{erro}</p>}

      <section>
        <h2>{termo ? `Resultados para "${termo}"` : 'Todos os produtos'}</h2>
        {carregando ? (
          <p>Carregando...</p>
        ) : produtos.length === 0 ? (
          <p className="vazio">Nenhum produto encontrado.</p>
        ) : (
          <ul className="lista">
            {produtos.map((p) => (
              <CartaoProduto
                key={p.id}
                produto={p}
                selecionado={comPrecosAbertos?.id === p.id}
                aoVerPrecos={setComPrecosAbertos}
                aoEditar={setEmEdicao}
                aoRemover={remover}
              />
            ))}
          </ul>
        )}
      </section>

      {comPrecosAbertos && (
        <PainelPrecos
          key={comPrecosAbertos.id}
          produto={comPrecosAbertos}
          lojas={lojas}
          aoFechar={() => setComPrecosAbertos(null)}
        />
      )}

      <FormularioProduto
        key={emEdicao?.id ?? 'novo'}
        produtoEmEdicao={emEdicao}
        aoSalvar={salvar}
        aoCancelar={() => setEmEdicao(null)}
      />

      <GerenciarLojas lojas={lojas} aoMudar={carregarLojas} />
    </main>
  )
}
```

- `useState<Sessao | null>(lerSessao)`: passando a **função** (sem parênteses), o React a chama só na primeira renderização. Assim quem entrou ontem continua logado ao abrir a página hoje (se o token não tiver vencido).
- O `useEffect` com `addEventListener` e o `return` que remove o ouvinte é o padrão do React para "assinar" eventos sem vazar memória.
- Os formulários continuam visíveis sem login: tentar salvar mostra "Faça login para continuar.", que vem do backend. A dica no topo avisa disso.

### 15.5 index.css (no fim)

```css
/* ---------- v0.3: login ---------- */
.login { display: flex; gap: .5rem; flex-wrap: wrap; margin-bottom: 1rem; }
.login input { flex: 1; min-width: 9rem; width: auto; }
.login .erro { flex-basis: 100%; margin: 0; }
.sessao { display: flex; gap: .75rem; align-items: center; margin-bottom: 1rem; }
.dica { font-size: .9rem; }
```

### 15.6 Testes do frontend

1. `frontend/src/test/setup.ts`: dentro do `afterEach`, depois de `cleanup()`, acrescente:

```ts
  // v0.3: apaga a sessão (token) salva no localStorage. Sem isto, um teste que faz login
  // deixaria o token para o próximo, e os testes passariam a depender da ordem.
  localStorage.clear()
```
2. **Novo** `frontend/src/components/PainelLogin.test.tsx`:

```tsx
import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { cadastrar, entrar, ErroApi } from '../api'
import PainelLogin from './PainelLogin'

// Substitui só entrar e cadastrar por funções falsas; o resto do api.ts continua de verdade.
vi.mock('../api', async (importOriginal) => {
  const atual = await importOriginal<typeof import('../api')>()
  return { ...atual, entrar: vi.fn(), cadastrar: vi.fn() }
})

const entrarMock = vi.mocked(entrar)
const cadastrarMock = vi.mocked(cadastrar)
const sessao = { token: 'abc', usuario: { id: 1, nome: 'Victor', email: 'victor@email.com' } }

describe('PainelLogin', () => {
  afterEach(() => {
    vi.clearAllMocks()
  })

  it('entra com e-mail e senha e avisa o App', async () => {
    const user = userEvent.setup()
    const aoEntrar = vi.fn()
    entrarMock.mockResolvedValueOnce(sessao)
    render(<PainelLogin aoEntrar={aoEntrar} />)

    await user.type(screen.getByPlaceholderText('E-mail'), 'victor@email.com')
    await user.type(screen.getByPlaceholderText('Senha'), 'senhaSegura123')
    await user.click(screen.getByRole('button', { name: 'Entrar' }))

    expect(entrarMock).toHaveBeenCalledWith('victor@email.com', 'senhaSegura123')
    expect(aoEntrar).toHaveBeenCalledWith(sessao)
  })

  it('mostra a mensagem do backend quando a senha está errada', async () => {
    const user = userEvent.setup()
    const aoEntrar = vi.fn()
    entrarMock.mockRejectedValueOnce(new ErroApi(401, 'E-mail ou senha inválidos.'))
    render(<PainelLogin aoEntrar={aoEntrar} />)

    await user.type(screen.getByPlaceholderText('E-mail'), 'victor@email.com')
    await user.type(screen.getByPlaceholderText('Senha'), 'errada123')
    await user.click(screen.getByRole('button', { name: 'Entrar' }))

    expect(await screen.findByText('E-mail ou senha inválidos.')).toBeInTheDocument()
    expect(aoEntrar).not.toHaveBeenCalled()
  })

  it('alterna para "Criar conta" e cadastra com nome, e-mail e senha', async () => {
    const user = userEvent.setup()
    const aoEntrar = vi.fn()
    cadastrarMock.mockResolvedValueOnce(sessao)
    render(<PainelLogin aoEntrar={aoEntrar} />)

    await user.click(screen.getByRole('button', { name: 'Criar conta' }))
    await user.type(screen.getByPlaceholderText('Seu nome'), 'Victor')
    await user.type(screen.getByPlaceholderText('E-mail'), 'victor@email.com')
    await user.type(screen.getByPlaceholderText('Senha'), 'senhaSegura123')
    await user.click(screen.getByRole('button', { name: 'Criar conta' }))

    expect(cadastrarMock).toHaveBeenCalledWith('Victor', 'victor@email.com', 'senhaSegura123')
    expect(aoEntrar).toHaveBeenCalledWith(sessao)
  })
})
```

3. `frontend/src/api.test.ts`: acrescente `entrar`, `EVENTO_SESSAO_EXPIRADA` e `lerSessao` aos imports e, antes de `describe('formatação', ...)`, este bloco. Ele confere que o token passa a ir no cabeçalho depois do login e que um 401 apaga a sessão e dispara o evento:

```ts
  describe('sessão (v0.3)', () => {
    const usuario = { id: 1, nome: 'Victor', email: 'victor@email.com' }

    it('guarda a sessão no login e passa a enviar o token no cabeçalho Authorization', async () => {
      fetchMock.mockResolvedValueOnce(
        respostaJson({ token: 'abc.def.ghi', tipo: 'Bearer', expiraEmSegundos: 7200, usuario }),
      )

      const sessao = await entrar('victor@email.com', 'senhaSegura123')

      expect(sessao).toEqual({ token: 'abc.def.ghi', usuario })
      expect(lerSessao()).toEqual({ token: 'abc.def.ghi', usuario })
      expect(fetchMock).toHaveBeenCalledWith('/auth/login', {
        method: 'POST',
        body: JSON.stringify({ email: 'victor@email.com', senha: 'senhaSegura123' }),
        headers: { 'Content-Type': 'application/json' },
      })

      // Depois do login, toda requisição leva o token.
      fetchMock.mockResolvedValueOnce(respostaJson({ id: 5, nome: 'Kabum', site: null }, 201))
      await criarLoja({ nome: 'Kabum', site: '' })

      expect(fetchMock).toHaveBeenLastCalledWith(
        '/lojas',
        expect.objectContaining({
          headers: { 'Content-Type': 'application/json', Authorization: 'Bearer abc.def.ghi' },
        }),
      )
    })

    it('401 com token enviado apaga a sessão e dispara o evento de sessão expirada', async () => {
      localStorage.setItem('busca-facil:sessao', JSON.stringify({ token: 'vencido', usuario }))
      const ouvinte = vi.fn()
      window.addEventListener(EVENTO_SESSAO_EXPIRADA, ouvinte)
      fetchMock.mockResolvedValueOnce(
        respostaJson({ detail: 'Token inválido ou expirado. Entre novamente.' }, 401),
      )

      await expect(criarLoja({ nome: 'Kabum', site: '' })).rejects.toMatchObject({
        status: 401,
        message: 'Token inválido ou expirado. Entre novamente.',
      })
      expect(lerSessao()).toBeNull()
      expect(ouvinte).toHaveBeenCalledTimes(1)

      window.removeEventListener(EVENTO_SESSAO_EXPIRADA, ouvinte)
    })
  })
```

- `respostaJson` e `fetchMock` já existem no arquivo: o `fetch` é trocado por uma função falsa, então nada vai para a rede.
- O primeiro teste mostra que, sem sessão, o cabeçalho é só `Content-Type`; depois do login, o `Authorization` aparece sozinho.

4. `frontend/src/App.test.tsx`: no fim do `describe('App', ...)`:

```tsx
  it('v0.3: mostra o login sem sessão e o nome do usuário com sessão salva', async () => {
    const { unmount } = render(<App />)
    await screen.findByRole('heading', { name: 'Cafeteira' })

    // Sem sessão: formulário de login e nenhum botão Sair.
    expect(screen.getByRole('form', { name: 'Entrar' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Sair' })).not.toBeInTheDocument()
    unmount()

    // Com uma sessão salva (login de antes), o App já abre logado.
    localStorage.setItem(
      'busca-facil:sessao',
      JSON.stringify({ token: 'abc', usuario: { id: 1, nome: 'Victor', email: 'victor@email.com' } }),
    )
    const user = userEvent.setup()
    render(<App />)
    await screen.findByRole('heading', { name: 'Cafeteira' })

    expect(screen.getByText('Victor')).toBeInTheDocument()
    expect(screen.queryByRole('form', { name: 'Entrar' })).not.toBeInTheDocument()

    // Sair apaga a sessão e volta o formulário.
    await user.click(screen.getByRole('button', { name: 'Sair' }))
    expect(screen.getByRole('form', { name: 'Entrar' })).toBeInTheDocument()
    expect(localStorage.getItem('busca-facil:sessao')).toBeNull()
  })
```

- `getByRole('form', { name: 'Entrar' })` acha o `<form>` pelo `aria-label` do `PainelLogin`.
- `unmount()` desmonta o primeiro `App` antes de montar o segundo, já com a sessão salva, simulando "abrir a página de novo".

### 15.7 Rodar

Em `frontend/` (se a pasta `node_modules` não existir, rode antes `npm ci`, que instala exatamente as versões do `package-lock.json`):

```bash
npm run lint      # oxlint: 0 avisos
npm run test      # Vitest
npm run build     # tsc + vite build
```

Saída esperada do `npm run test`:

```
 Test Files  8 passed (8)
      Tests  48 passed (48)
```

Com o backend no ar (`docker compose up -d --build`), rode `npm run dev` e abra `http://127.0.0.1:5173`:

1. Sem entrar, tente cadastrar uma loja: aparece "Faça login para continuar.".
2. Clique em **Criar conta**, preencha nome, e-mail e senha (8+ caracteres) e confirme: aparece "Olá, seu nome" e o botão Sair.
3. Cadastre a loja: agora funciona.
4. Recarregue a página (F5): você continua logado.
5. Clique em **Sair**: volta o formulário de login.

### 15.8 Commit do frontend

Antes, documente: a seção **19** do `docs/frontend.md` (o que muda na tela, proxy, `api.ts`, `PainelLogin`/`App`, testes, problemas comuns), a linha do frontend na v0.3 do `CHANGELOG.md`, a contagem de testes no `docs/testes-frontend.md` e o frontend no `CLAUDE.md`.

```bash
git add frontend CLAUDE.md docs
git commit -m "feat: adiciona tela de login e envio do token (v0.3 frontend)"
git push -u origin feature/v0.3-frontend
```

PR `feature/v0.3-frontend` → `desenvolvimento`, **depois** de mesclar o do backend (como na v0.2).

---

## 16. Problemas

| Sintoma | Causa | Solução |
|---|---|---|
| `Could not resolve placeholder 'JWT_SEGREDO'` ao subir | Falta a variável no `.env` (ou no `environment` do compose) | Passo 5 |
| `JWT_SEGREDO precisa ter pelo menos 32 caracteres` | Chave curta | `openssl rand -base64 48` |
| No log, `Using generated security password: ...` e tudo pede login | O `SegurancaConfig` não foi carregado (pacote ou `@Configuration` errados) | Ele precisa estar em `com.busca_facil.backend.config` |
| 403 em todo POST | CSRF ligado (faltou o `csrf.disable()`), ou teste `@WebMvcTest` sem `@Import(SegurancaConfig.class)` | Passos 8 e 11 |
| 401 com corpo vazio, sem Problem Details | O `AuthenticationEntryPoint` não foi registrado nos dois lugares | Conferir `.oauth2ResourceServer(...authenticationEntryPoint)` e `.exceptionHandling(...)` |
| Depois de reiniciar a API, todo token dá 401 | A chave mudou (ou o token passou de 2 h) | Normal; entre de novo |
| 401 no Swagger mesmo depois do Authorize | Token colado com `Bearer ` na frente | Cole só o token |
| Frontend: login responde 404 | Falta `/auth` no proxy do Vite | Passo 15.1; reinicie o `npm run dev` |
| `curl` com acento dá 400 `Invalid UTF-8` | Git Bash mandando o corpo fora de UTF-8 | Use `--data-binary @arquivo.json` |

---

## 17. Limites

Coisas que esta versão **conscientemente não faz**. É bom citar na apresentação: mostra que vocês sabem onde estão os limites.

- **Token no `localStorage`:** se o site tiver uma falha de XSS (script injetado), o script consegue ler o token. A alternativa mais robusta é um cookie `HttpOnly` (que o JavaScript não lê), mas aí o CSRF volta a importar. Para um projeto de estudo, `localStorage` é o caminho mais comum e mais simples de entender.
- **Sem *refresh token*:** depois de 2 h, é preciso entrar de novo. Sistemas maiores emitem um segundo token, de vida longa, só para renovar o primeiro.
- **Sair não invalida o token no servidor** (consequência do *stateless*): quem copiou o token pode usá-lo até vencer. Mitigação: validade curta, ou uma "lista de tokens revogados".
- **Sem limite de tentativas de login** (*rate limiting*): o BCrypt deixa cada tentativa lenta, mas não há bloqueio após N erros.
- **Sem papéis:** todo usuário logado pode alterar tudo. O próximo passo natural seria um campo `papel` (`USUARIO`, `ADMIN`) e regras como `.hasRole("ADMIN")` no `SegurancaConfig`.
- **HTTPS:** em produção, o token só pode trafegar por HTTPS; em HTTP puro, qualquer um na rede o lê. Localmente não faz diferença.
