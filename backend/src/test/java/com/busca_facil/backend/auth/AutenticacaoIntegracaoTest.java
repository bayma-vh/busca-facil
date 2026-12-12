package com.busca_facil.backend.auth;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;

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
        cadastrar(email, senha, "");
    }

    // perfilJson: "" (sem o campo, vira CLIENTE) ou, por exemplo, ', "perfil": "EMPRESA"'.
    private void cadastrar(String email, String senha, String perfilJson) throws Exception {
        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Victor", "email": "%s", "senha": "%s" %s }
                                """.formatted(email, senha, perfilJson)))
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
    void contaEmpresaEscreveComToken() throws Exception {
        cadastrar("victor@email.com", "senhaSegura123", ", \"perfil\": \"EMPRESA\"");
        String token = entrar("victor@email.com", "senhaSegura123");

        // A 2ª parte do JWT (o conteúdo) é só Base64: dá para ler e conferir o claim "perfil".
        String conteudo = new String(Base64.getUrlDecoder().decode(token.split("\\.")[1]), StandardCharsets.UTF_8);
        assertThat(conteudo).contains("\"perfil\":\"EMPRESA\"");

        mvc.perform(post("/lojas").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(LOJA))
                .andExpect(status().isCreated());

        mvc.perform(get("/auth/eu").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("victor@email.com"))
                .andExpect(jsonPath("$.perfil").value("EMPRESA"));
    }

    @Test
    void contaClienteLeMasNaoEscreve403() throws Exception {
        cadastrar("cliente@email.com", "senhaSegura123"); // sem perfil: vira CLIENTE
        String token = entrar("cliente@email.com", "senhaSegura123");

        mvc.perform(post("/lojas").header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON).content(LOJA))
                .andExpect(status().isForbidden())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON))
                .andExpect(jsonPath("$.title").value("Acesso negado"));

        mvc.perform(get("/lojas").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
        mvc.perform(get("/auth/eu").header("Authorization", "Bearer " + token))
                .andExpect(jsonPath("$.perfil").value("CLIENTE"));
    }

    @Test
    void perfilInexistenteNoCadastroDevolve400() throws Exception {
        mvc.perform(post("/auth/cadastro").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                { "nome": "Victor", "email": "admin@email.com", "senha": "senhaSegura123", "perfil": "ADMIN" }
                                """))
                .andExpect(status().isBadRequest());

        assertThat(usuarioRepository.findByEmail("admin@email.com")).isEmpty();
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
