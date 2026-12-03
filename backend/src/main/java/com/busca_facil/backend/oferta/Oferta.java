package com.busca_facil.backend.oferta;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import com.busca_facil.backend.loja.Loja;
import com.busca_facil.backend.produto.Produto;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

// Uma Oferta é UMA OBSERVAÇÃO de preço: "o produto X custava R$ Y na loja Z no momento W".
// Cada nova coleta de preço gera uma nova linha; nada é sobrescrito.
// Por isso a própria tabela oferta já É o histórico de preços.
@Entity
@Table(name = "oferta")
@Getter @Setter
@NoArgsConstructor
public class Oferta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // @ManyToOne: MUITAS ofertas apontam para UM produto (lado N do relacionamento 1:N).
    // No banco vira a coluna produto_id, uma chave estrangeira (FK) para produto.id.
    // fetch = LAZY: o produto só é lido do banco quando alguém realmente usa o objeto.
    // optional = false + nullable = false: toda oferta precisa ter produto.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "produto_id", nullable = false)
    private Produto produto;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "loja_id", nullable = false)
    private Loja loja;

    // BigDecimal: número decimal EXATO (double erra centavos: 0.1 + 0.2 = 0.30000000000000004).
    // precision = 10 dígitos no total, scale = 2 depois da vírgula -> DECIMAL(10,2), até 99.999.999,99.
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal preco;

    // Data e hora em que o preço foi observado. No banco: coluna data_coleta (DATETIME).
    @Column(name = "data_coleta", nullable = false)
    private LocalDateTime dataColeta;
}
