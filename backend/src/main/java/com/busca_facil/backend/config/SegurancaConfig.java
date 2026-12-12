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
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.servlet.HandlerExceptionResolver;

import com.busca_facil.backend.usuario.Perfil;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

// Configuração do Spring Security.
//
// Como funciona: o Spring Security coloca uma "cadeia de filtros" (SecurityFilterChain) NA FRENTE
// dos controllers. Toda requisição passa por ela antes de chegar ao controller:
//   1. o filtro do Resource Server procura o cabeçalho "Authorization: Bearer <token>";
//   2. se houver token, confere a assinatura e a validade (exp) com o JwtDecoder;
//   3. o JwtAuthenticationConverter lê o claim "perfil" do token e o transforma em permissão
//      (ROLE_EMPRESA ou ROLE_CLIENTE);
//   4. as regras de authorizeHttpRequests decidem se a rota precisa de login e de qual perfil;
//   5. sem token válido numa rota protegida: 401 (não sei quem você é);
//      com token, mas sem o perfil exigido: 403 (sei quem você é, mas você não pode).
@Configuration
public class SegurancaConfig {

    // Rotas do catálogo. GET é livre; POST, PUT e DELETE só para contas EMPRESA.
    private static final String[] ROTAS_DO_CATALOGO = {"/produtos/**", "/lojas/**", "/ofertas/**"};
    private static final String[] ROTAS_DA_DOCUMENTACAO = {"/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**"};

    @Bean
    public SecurityFilterChain filtrosDeSeguranca(HttpSecurity http,
                                                  AuthenticationEntryPoint respostaNaoAutenticado,
                                                  AccessDeniedHandler respostaSemPermissao) throws Exception {
        http
                // CSRF protege sites que usam COOKIE de sessão. Nossa API não usa cookie: o token vai
                // num cabeçalho que o navegador não envia sozinho, então o CSRF não se aplica.
                .csrf(csrf -> csrf.disable())
                // STATELESS: o servidor não guarda sessão. Cada requisição se identifica pelo token.
                .sessionManagement(sessao -> sessao.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // As regras são conferidas DE CIMA PARA BAIXO e vale a primeira que casar.
                // Por isso o GET livre vem antes da regra de EMPRESA: um GET /produtos para na 1ª linha.
                .authorizeHttpRequests(regras -> regras
                        .requestMatchers(HttpMethod.GET, ROTAS_DO_CATALOGO).permitAll()
                        .requestMatchers(HttpMethod.POST, "/auth/cadastro", "/auth/login").permitAll()
                        .requestMatchers(ROTAS_DA_DOCUMENTACAO).permitAll()
                        .requestMatchers("/error").permitAll()
                        // Escrita no catálogo (o que sobrou: POST, PUT, DELETE): só contas EMPRESA.
                        // hasRole("EMPRESA") confere se o usuário tem a permissão "ROLE_EMPRESA".
                        .requestMatchers(ROTAS_DO_CATALOGO).hasRole(Perfil.EMPRESA.name())
                        // Todo o resto (por enquanto, só /auth/eu) exige login, de qualquer perfil.
                        .anyRequest().authenticated())
                // Liga a validação de JWT (usa o bean JwtDecoder abaixo).
                .oauth2ResourceServer(rs -> rs
                        .jwt(Customizer.withDefaults())
                        .authenticationEntryPoint(respostaNaoAutenticado))
                // Sem token numa rota protegida (caso 5 acima): 401. Logado sem o perfil certo: 403.
                .exceptionHandling(erros -> erros
                        .authenticationEntryPoint(respostaNaoAutenticado)
                        .accessDeniedHandler(respostaSemPermissao));
        return http.build();
    }

    // Como o conteúdo do token vira permissões ("authorities") do usuário logado.
    // O padrão do Spring lê o claim "scope" e põe o prefixo "SCOPE_". Trocamos para:
    //   claim "perfil": "EMPRESA"   ->   permissão "ROLE_EMPRESA"
    // O prefixo "ROLE_" é a convenção do Spring Security para papéis: é ele que hasRole("EMPRESA")
    // procura. (hasAuthority("ROLE_EMPRESA") daria no mesmo, escrito por extenso.)
    // Por ser um @Bean, o .jwt(Customizer.withDefaults()) o encontra e usa sozinho.
    @Bean
    public JwtAuthenticationConverter conversorDePerfil() {
        JwtGrantedAuthoritiesConverter permissoes = new JwtGrantedAuthoritiesConverter();
        permissoes.setAuthoritiesClaimName("perfil");
        permissoes.setAuthorityPrefix("ROLE_");

        JwtAuthenticationConverter conversor = new JwtAuthenticationConverter();
        conversor.setJwtGrantedAuthoritiesConverter(permissoes);
        return conversor;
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

    // O que responder quando o usuário está logado mas não tem o perfil exigido (AccessDeniedException).
    // Mesmo truque do 401: o TratadorDeErros monta o 403 no formato ProblemDetail.
    @Bean
    public AccessDeniedHandler respostaSemPermissao(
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
