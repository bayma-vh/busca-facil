package com.busca_facil.backend.loja;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Uma loja onde os preços são coletados (ex.: "Amazon", "Kabum").
@Entity
@Table(name = "loja")
@Getter @Setter
@NoArgsConstructor
public class Loja {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // unique = true: o Hibernate cria um índice UNIQUE na coluna. É a "rede de segurança"
    // do banco; a mensagem amigável vem da checagem feita antes no LojaService.
    @Column(nullable = false, length = 100, unique = true)
    private String nome;

    @Column(length = 255)
    private String site;
}
