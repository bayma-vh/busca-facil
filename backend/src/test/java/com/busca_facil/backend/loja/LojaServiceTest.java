package com.busca_facil.backend.loja;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.busca_facil.backend.oferta.OfertaRepository;

// Teste unitário do LojaService: Mockito, sem Spring e sem banco.
@ExtendWith(MockitoExtension.class)
class LojaServiceTest {

    @Mock
    private LojaRepository repository;

    @Mock
    private OfertaRepository ofertaRepository;

    @InjectMocks
    private LojaService service;

    @Test
    void criarLimpaEspacosESalva() {
        when(repository.existsByNomeIgnoreCase("Kabum")).thenReturn(false);
        when(repository.save(any(Loja.class))).thenAnswer(inv -> inv.getArgument(0));

        Loja salva = service.criar(loja(" Kabum ", "  "));

        assertThat(salva.getNome()).isEqualTo("Kabum");
        assertThat(salva.getSite()).isNull();   // "  " virou null
    }

    @Test
    void criarRecusaNomeRepetido() {
        when(repository.existsByNomeIgnoreCase("Kabum")).thenReturn(true);

        assertThatThrownBy(() -> service.criar(loja("Kabum", null)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Já existe");
        verify(repository, never()).save(any());
    }

    @Test
    void atualizarPermiteManterOProprioNome() {
        Loja existente = loja("Kabum", null);
        existente.setId(1L);
        when(repository.findById(1L)).thenReturn(Optional.of(existente));
        when(repository.existsByNomeIgnoreCaseAndIdNot("Kabum", 1L)).thenReturn(false);

        Loja resultado = service.atualizar(1L, loja("Kabum", "https://www.kabum.com.br"));

        assertThat(resultado.getSite()).isEqualTo("https://www.kabum.com.br");
    }

    @Test
    void removerLojaComOfertasLancaExcecaoENaoApaga() {
        when(repository.existsById(1L)).thenReturn(true);
        when(ofertaRepository.existsByLojaId(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.remover(1L))
                .isInstanceOf(IllegalStateException.class);
        verify(repository, never()).deleteById(any());
    }

    private Loja loja(String nome, String site) {
        Loja l = new Loja();
        l.setNome(nome);
        l.setSite(site);
        return l;
    }
}
