package com.busca_facil.backend.config;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;

import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;

// Atalhos para os testes de controller (@WebMvcTest).
// .with(jwt()) puro cria um usuário logado "de mentira" só com a permissão SCOPE_read, que NÃO
// passa em hasRole("EMPRESA"): toda escrita daria 403. Aqui damos o papel certo ao usuário falso.
public final class UsuariosDeTeste {

    // Construtor privado: a classe é só um "estojo" de métodos static, ninguém cria objetos dela.
    private UsuariosDeTeste() {
    }

    // Conta EMPRESA: pode criar, alterar e remover.
    public static JwtRequestPostProcessor empresa() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_EMPRESA"));
    }

    // Conta CLIENTE: logada, mas sem permissão de escrita (deve receber 403).
    public static JwtRequestPostProcessor cliente() {
        return jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENTE"));
    }
}
