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
