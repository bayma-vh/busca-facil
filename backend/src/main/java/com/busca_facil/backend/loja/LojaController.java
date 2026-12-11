package com.busca_facil.backend.loja;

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
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

// Mesmo formato do ProdutoController, agora para /lojas.
@Tag(name = "Lojas", description = "Cadastro das lojas onde os preços são observados")
@RestController
@RequestMapping("/lojas")
public class LojaController {

    private final LojaService service;

    public LojaController(LojaService service) {
        this.service = service;
    }

    @Operation(summary = "Lista as lojas", description = "Em ordem alfabética de nome.")
    @ApiResponse(responseCode = "200", description = "Lista de lojas (pode ser vazia)")
    @GetMapping
    public List<LojaResponse> listar() {
        return service.listarTodas().stream().map(LojaResponse::de).toList();
    }

    @Operation(summary = "Busca uma loja pelo id")
    @ApiResponse(responseCode = "200", description = "Loja encontrada")
    @ApiResponse(responseCode = "404", description = "Loja não encontrada")
    @GetMapping("/{id}")
    public LojaResponse buscar(@PathVariable Long id) {
        return LojaResponse.de(service.buscarPorId(id));
    }

    @Operation(summary = "Cria uma loja", description = "O nome precisa ser único.")
    @ApiResponse(responseCode = "201", description = "Loja criada")
    @ApiResponse(responseCode = "400", description = "Dados inválidos (o campo `erros` diz o problema de cada campo)")
    @ApiResponse(responseCode = "409", description = "Já existe uma loja com esse nome")
    @PostMapping
    public ResponseEntity<LojaResponse> criar(@Valid @RequestBody LojaRequest request) {
        Loja criada = service.criar(request.paraEntidade());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(criada.getId())
                .toUri();
        return ResponseEntity.created(location).body(LojaResponse.de(criada));
    }

    @Operation(summary = "Atualiza uma loja", description = "Substitui todos os dados da loja.")
    @ApiResponse(responseCode = "200", description = "Loja atualizada")
    @ApiResponse(responseCode = "400", description = "Dados inválidos")
    @ApiResponse(responseCode = "404", description = "Loja não encontrada")
    @ApiResponse(responseCode = "409", description = "Já existe outra loja com esse nome")
    @PutMapping("/{id}")
    public LojaResponse atualizar(@PathVariable Long id, @Valid @RequestBody LojaRequest request) {
        return LojaResponse.de(service.atualizar(id, request.paraEntidade()));
    }

    @Operation(summary = "Remove uma loja")
    @ApiResponse(responseCode = "204", description = "Loja removida")
    @ApiResponse(responseCode = "404", description = "Loja não encontrada")
    @ApiResponse(responseCode = "409", description = "A loja tem preços registrados e não pode ser removida")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remover(@PathVariable Long id) {
        service.remover(id);
        return ResponseEntity.noContent().build();
    }
}
