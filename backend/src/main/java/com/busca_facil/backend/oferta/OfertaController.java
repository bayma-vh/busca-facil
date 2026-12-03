package com.busca_facil.backend.oferta;

import java.net.URI;
import java.util.List;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

// Sem @RequestMapping na classe: as rotas usam dois prefixos diferentes.
//   /ofertas/...                -> a oferta em si (criar, consultar, remover)
//   /produtos/{id}/ofertas      -> ofertas DE UM produto (recurso aninhado)
//   /produtos/{id}/precos       -> comparação de preços de um produto
@RestController
public class OfertaController {

    private final OfertaService service;

    public OfertaController(OfertaService service) {
        this.service = service;
    }

    // POST /ofertas  -> registra um preço observado
    @PostMapping("/ofertas")
    public ResponseEntity<OfertaResponse> registrar(@Valid @RequestBody OfertaRequest request) {
        Oferta criada = service.registrar(
                request.produtoId(), request.lojaId(), request.preco(), request.dataColeta());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(criada.getId())
                .toUri();
        return ResponseEntity.created(location).body(OfertaResponse.de(criada));
    }

    @GetMapping("/ofertas/{id}")
    public OfertaResponse buscar(@PathVariable Long id) {
        return OfertaResponse.de(service.buscarPorId(id));
    }

    @DeleteMapping("/ofertas/{id}")
    public ResponseEntity<Void> remover(@PathVariable Long id) {
        service.remover(id);
        return ResponseEntity.noContent().build();
    }

    // GET /produtos/5/ofertas -> histórico completo (mais recente primeiro)
    @GetMapping("/produtos/{produtoId}/ofertas")
    public List<OfertaResponse> historico(@PathVariable Long produtoId) {
        return service.historico(produtoId).stream().map(OfertaResponse::de).toList();
    }

    // GET /produtos/5/precos -> preço atual em cada loja, do menor para o maior
    @GetMapping("/produtos/{produtoId}/precos")
    public List<OfertaResponse> compararPrecos(@PathVariable Long produtoId) {
        return service.compararPrecos(produtoId).stream().map(OfertaResponse::de).toList();
    }
}
