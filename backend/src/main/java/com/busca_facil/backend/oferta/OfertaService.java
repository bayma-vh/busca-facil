package com.busca_facil.backend.oferta;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.busca_facil.backend.loja.Loja;
import com.busca_facil.backend.loja.LojaService;
import com.busca_facil.backend.produto.Produto;
import com.busca_facil.backend.produto.ProdutoService;

@Service
public class OfertaService {

    private final OfertaRepository repository;
    private final ProdutoService produtoService;
    private final LojaService lojaService;
    private final Clock relogio;

    // Clock = "relógio" do Java. Recebê-lo por injeção (em vez de chamar LocalDateTime.now()
    // direto) permite que os testes usem um relógio parado numa data conhecida.
    public OfertaService(OfertaRepository repository, ProdutoService produtoService,
                         LojaService lojaService, Clock relogio) {
        this.repository = repository;
        this.produtoService = produtoService;
        this.lojaService = lojaService;
        this.relogio = relogio;
    }

    // Registra um preço observado. Reaproveita os services de Produto e Loja:
    // se o id não existir, eles já lançam a exceção certa (vira 404).
    @Transactional
    public Oferta registrar(Long produtoId, Long lojaId, BigDecimal preco, LocalDateTime dataColeta) {
        Produto produto = produtoService.buscarPorId(produtoId);
        Loja loja = lojaService.buscarPorId(lojaId);

        if (preco == null || preco.signum() <= 0) {
            throw new IllegalArgumentException("O preço deve ser maior que zero.");
        }
        LocalDateTime agora = LocalDateTime.now(relogio);
        if (dataColeta != null && dataColeta.isAfter(agora)) {
            throw new IllegalArgumentException("A data da coleta não pode estar no futuro.");
        }

        Oferta oferta = new Oferta();
        oferta.setProduto(produto);
        oferta.setLoja(loja);
        oferta.setPreco(preco);
        // Sem data = agora. truncatedTo(SECONDS) descarta as frações de segundo (não interessam aqui).
        oferta.setDataColeta(dataColeta != null ? dataColeta : agora.truncatedTo(ChronoUnit.SECONDS));
        return repository.save(oferta);
    }

    @Transactional(readOnly = true)
    public Oferta buscarPorId(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new OfertaNaoEncontradaException(id));
    }

    // HISTÓRICO: todas as ofertas do produto, da mais recente para a mais antiga.
    @Transactional(readOnly = true)
    public List<Oferta> historico(Long produtoId) {
        produtoService.buscarPorId(produtoId); // produto inexistente -> 404 (e não lista vazia)
        return repository.findByProdutoIdOrderByDataColetaDesc(produtoId);
    }

    // COMPARAÇÃO: o preço ATUAL de cada loja (a oferta mais recente de cada uma),
    // ordenado do mais barato para o mais caro. O primeiro da lista é o menor preço.
    @Transactional(readOnly = true)
    public List<Oferta> compararPrecos(Long produtoId) {
        List<Oferta> historico = historico(produtoId); // já vem da mais recente para a mais antiga

        // toMap agrupa por loja. Quando a mesma loja aparece de novo, a função
        // (primeira, repetida) -> primeira mantém a PRIMEIRA vista, ou seja, a mais recente.
        // LinkedHashMap::new = mapa que preserva a ordem de inserção.
        var maisRecentePorLoja = historico.stream()
                .collect(Collectors.toMap(
                        oferta -> oferta.getLoja().getId(),
                        oferta -> oferta,
                        (primeira, repetida) -> primeira,
                        LinkedHashMap::new));

        return maisRecentePorLoja.values().stream()
                .sorted(Comparator.comparing(Oferta::getPreco))
                .toList();
    }

    // Para corrigir um preço digitado errado. O histórico é "só de inclusão":
    // não existe atualizar oferta, só remover e registrar de novo.
    @Transactional
    public void remover(Long id) {
        if (!repository.existsById(id)) {
            throw new OfertaNaoEncontradaException(id);
        }
        repository.deleteById(id);
    }
}
