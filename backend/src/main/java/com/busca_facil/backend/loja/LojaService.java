package com.busca_facil.backend.loja;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.busca_facil.backend.oferta.OfertaRepository;

// Regras de negócio de Loja. Mesmo formato do ProdutoService.
@Service
public class LojaService {

    private final LojaRepository repository;
    private final OfertaRepository ofertaRepository;

    public LojaService(LojaRepository repository, OfertaRepository ofertaRepository) {
        this.repository = repository;
        this.ofertaRepository = ofertaRepository;
    }

    @Transactional(readOnly = true)
    public List<Loja> listarTodas() {
        return repository.findAllByOrderByNomeAsc();
    }

    @Transactional(readOnly = true)
    public Loja buscarPorId(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new LojaNaoEncontradaException(id));
    }

    @Transactional
    public Loja criar(Loja loja) {
        loja.setId(null);
        normalizarEValidar(loja);
        if (repository.existsByNomeIgnoreCase(loja.getNome())) {
            throw new IllegalStateException("Já existe uma loja com o nome \"" + loja.getNome() + "\".");
        }
        return repository.save(loja);
    }

    @Transactional
    public Loja atualizar(Long id, Loja dados) {
        Loja existente = buscarPorId(id);
        existente.setNome(dados.getNome());
        existente.setSite(dados.getSite());
        normalizarEValidar(existente);
        if (repository.existsByNomeIgnoreCaseAndIdNot(existente.getNome(), id)) {
            throw new IllegalStateException("Já existe uma loja com o nome \"" + existente.getNome() + "\".");
        }
        return existente; // dirty checking: o UPDATE sai sozinho no fim da transação
    }

    // Uma loja com ofertas não pode sumir: o histórico de preços perderia a referência.
    @Transactional
    public void remover(Long id) {
        if (!repository.existsById(id)) {
            throw new LojaNaoEncontradaException(id);
        }
        if (ofertaRepository.existsByLojaId(id)) {
            throw new IllegalStateException("A loja tem preços registrados e não pode ser removida.");
        }
        repository.deleteById(id);
    }

    // ---------- Regras de negócio ----------

    private void normalizarEValidar(Loja loja) {
        loja.setNome(limpar(loja.getNome()));
        loja.setSite(limpar(loja.getSite()));
        if (loja.getNome() == null) {
            throw new IllegalArgumentException("O nome da loja é obrigatório.");
        }
    }

    // Remove espaços das pontas; texto vazio vira null.
    private String limpar(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        return texto.trim();
    }
}
