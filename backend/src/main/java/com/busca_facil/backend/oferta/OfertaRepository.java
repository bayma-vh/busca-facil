package com.busca_facil.backend.oferta;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OfertaRepository extends JpaRepository<Oferta, Long> {

    // Histórico de um produto, do preço mais recente para o mais antigo.
    // findBy + Produto.Id (navega pelo relacionamento) + OrderBy DataColeta Desc.
    //
    // @EntityGraph: produto e loja são LAZY, então normalmente NÃO viriam nessa consulta.
    // O EntityGraph manda o Hibernate trazê-los junto, num único SELECT com JOIN.
    // Sem isso, montar o OfertaResponse (que usa loja.getNome()) fora da transação
    // daria LazyInitializationException (lembre: open-in-view=false).
    @EntityGraph(attributePaths = {"produto", "loja"})
    List<Oferta> findByProdutoIdOrderByDataColetaDesc(Long produtoId);

    // Sobrescreve o findById herdado só para acrescentar o @EntityGraph.
    @Override
    @EntityGraph(attributePaths = {"produto", "loja"})
    Optional<Oferta> findById(Long id);

    // Usados para impedir a remoção de produto/loja que ainda têm ofertas.
    boolean existsByProdutoId(Long produtoId);

    boolean existsByLojaId(Long lojaId);
}
