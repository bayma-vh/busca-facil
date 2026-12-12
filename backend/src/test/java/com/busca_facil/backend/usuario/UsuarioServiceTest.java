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

        Usuario salvo = service.cadastrar("  Victor  ", " Victor@Email.COM ", "senhaSegura123", Perfil.EMPRESA);

        assertThat(salvo.getNome()).isEqualTo("Victor");
        assertThat(salvo.getEmail()).isEqualTo("victor@email.com");
        assertThat(salvo.getSenhaHash()).isEqualTo("$2a$10$hashFalso"); // o hash, nunca a senha
        assertThat(salvo.getPerfil()).isEqualTo(Perfil.EMPRESA);
    }

    @Test
    void cadastrarSemPerfilCriaContaCliente() {
        // Menor privilégio: na dúvida, a conta nasce com o perfil de menos poder.
        when(repository.existsByEmail("ana@email.com")).thenReturn(false);
        when(passwordEncoder.encode("senhaSegura123")).thenReturn("$2a$10$hashFalso");
        when(repository.save(any(Usuario.class))).thenAnswer(chamada -> chamada.getArgument(0));

        Usuario salvo = service.cadastrar("Ana", "ana@email.com", "senhaSegura123", null);

        assertThat(salvo.getPerfil()).isEqualTo(Perfil.CLIENTE);
    }

    @Test
    void cadastrarComEmailRepetidoLancaIllegalStateENaoSalva() {
        when(repository.existsByEmail("victor@email.com")).thenReturn(true);

        assertThatThrownBy(() -> service.cadastrar("Victor", "VICTOR@email.com", "senhaSegura123", null))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("victor@email.com");

        verify(repository, never()).save(any());
    }
}
