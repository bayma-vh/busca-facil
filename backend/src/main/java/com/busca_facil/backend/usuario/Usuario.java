package com.busca_facil.backend.usuario;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Uma pessoa cadastrada, que pode entrar (login). O perfil diz se ela pode alterar os dados.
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

    // @Enumerated(EnumType.STRING): grava o NOME do valor ("CLIENTE", "EMPRESA") na coluna.
    // O padrão (ORDINAL) gravaria a posição (0, 1): se um dia alguém reordenar o enum,
    // todas as contas trocariam de perfil sem ninguém perceber. Com STRING isso não acontece.
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Perfil perfil = Perfil.CLIENTE;
}
