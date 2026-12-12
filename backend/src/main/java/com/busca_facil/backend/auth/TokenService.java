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
                // claim "perfil": o SegurancaConfig transforma em permissão (ROLE_EMPRESA ou
                // ROLE_CLIENTE). Pode ir no token porque não é sigiloso; e ninguém consegue
                // trocar CLIENTE por EMPRESA sem quebrar a assinatura.
                .claim("perfil", usuario.getPerfil().name())
                .build();
        JwsHeader cabecalho = JwsHeader.with(MacAlgorithm.HS256).build();
        return encoder.encode(JwtEncoderParameters.from(cabecalho, claims)).getTokenValue();
    }

    public long validadeEmSegundos() {
        return validade.toSeconds();
    }
}
