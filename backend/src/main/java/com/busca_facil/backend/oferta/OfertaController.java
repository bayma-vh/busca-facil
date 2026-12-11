package com.busca_facil.backend.oferta;

import java.net.URI;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;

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
@Tag(name = "Ofertas e preços", description = "Registro de preços, comparação entre lojas e histórico")
@RestController
public class OfertaController {

    private final OfertaService service;

    public OfertaController(OfertaService service) {
        this.service = service;
    }

    // POST /ofertas  -> registra um preço observado
    @Operation(summary = "Registra um preço observado",
            description = "Sem `dataColeta`, usa a data e hora atuais. Cada registro entra no histórico; "
                    + "ofertas não são atualizadas.")
    @ApiResponse(responseCode = "201", description = "Oferta registrada")
    @ApiResponse(responseCode = "400", description = "Dados inválidos (preço, data no futuro...)")
    @ApiResponse(responseCode = "404", description = "Produto ou loja não encontrados")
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

    @Operation(summary = "Busca uma oferta pelo id")
    @ApiResponse(responseCode = "200", description = "Oferta encontrada")
    @ApiResponse(responseCode = "404", description = "Oferta não encontrada")
    @GetMapping("/ofertas/{id}")
    public OfertaResponse buscar(@PathVariable Long id) {
        return OfertaResponse.de(service.buscarPorId(id));
    }

    @Operation(summary = "Remove uma oferta", description = "Para corrigir um preço digitado errado.")
    @ApiResponse(responseCode = "204", description = "Oferta removida")
    @ApiResponse(responseCode = "404", description = "Oferta não encontrada")
    @DeleteMapping("/ofertas/{id}")
    public ResponseEntity<Void> remover(@PathVariable Long id) {
        service.remover(id);
        return ResponseEntity.noContent().build();
    }

    // GET /produtos/5/ofertas -> histórico completo (mais recente primeiro)
    @Operation(summary = "Histórico de preços de um produto",
            description = "Todas as ofertas do produto, em todas as lojas, da mais recente para a mais antiga.")
    @ApiResponse(responseCode = "200", description = "Histórico (pode ser vazio)")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    @GetMapping("/produtos/{produtoId}/ofertas")
    public List<OfertaResponse> historico(@PathVariable Long produtoId) {
        return service.historico(produtoId).stream().map(OfertaResponse::de).toList();
    }

    // GET /produtos/5/precos -> preço atual em cada loja, do menor para o maior
    @Operation(summary = "Compara os preços de um produto",
            description = "O preço mais recente de cada loja, do menor para o maior. O primeiro item é a melhor oferta.")
    @ApiResponse(responseCode = "200", description = "Um preço por loja (pode ser vazio)")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    @GetMapping("/produtos/{produtoId}/precos")
    public List<OfertaResponse> compararPrecos(@PathVariable Long produtoId) {
        return service.compararPrecos(produtoId).stream().map(OfertaResponse::de).toList();
    }
}
