package com.busca_facil.backend.usuario;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    // select ... from usuario where email = ?   (usado no login)
    Optional<Usuario> findByEmail(String email);

    // "Esse e-mail já está cadastrado?"   (usado no cadastro)
    boolean existsByEmail(String email);
}
