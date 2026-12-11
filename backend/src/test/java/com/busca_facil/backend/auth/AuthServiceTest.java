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
