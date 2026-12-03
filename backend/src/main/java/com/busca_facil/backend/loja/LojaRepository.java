package com.busca_facil.backend.loja;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface LojaRepository extends JpaRepository<Loja, Long> {

    // Lista em ordem alfabética: select ... from loja order by nome asc
    List<Loja> findAllByOrderByNomeAsc();

    // "Já existe loja com esse nome?" (ignorando maiúsculas). Usado ao CRIAR.
    boolean existsByNomeIgnoreCase(String nome);

    // "Já existe OUTRA loja (id diferente) com esse nome?". Usado ao ATUALIZAR,
    // para a loja não "conflitar com ela mesma".
    boolean existsByNomeIgnoreCaseAndIdNot(String nome, Long id);
}
