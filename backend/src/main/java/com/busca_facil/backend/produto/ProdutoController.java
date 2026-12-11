package com.busca_facil.backend.produto;

import java.net.URI;
import java.util.List;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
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
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

// @RestController: cada método responde a uma requisição HTTP e o retorno vira JSON.
// @RequestMapping: prefixo comum a todas as rotas desta classe.
// O controller só traduz HTTP <-> Java; as regras ficam no ProdutoService.
// @Tag: agrupa as rotas desta classe numa seção do Swagger UI.
@Tag(name = "Produtos", description = "Cadastro e busca de produtos")
@RestController
@RequestMapping("/produtos")
public class ProdutoController {

    private final ProdutoService service;

    public ProdutoController(ProdutoService service) {
        this.service = service;
    }

    // GET /produtos            -> todos
    // GET /produtos?nome=note  -> filtra por parte do nome
    // @Operation: título (summary) e explicação (description) da rota no Swagger.
    // @ApiResponse: cada status HTTP que a rota pode devolver, com o motivo.
    // @Parameter: descreve um parâmetro da URL (aqui, ?nome=).
    @Operation(summary = "Lista ou pesquisa produtos",
            description = "Sem o parâmetro `nome`, devolve todos. Com ele, devolve os produtos cujo nome "
                    + "contém o texto, sem diferenciar maiúsculas de minúsculas.")
    @ApiResponse(responseCode = "200", description = "Lista de produtos (pode ser vazia)")
    @GetMapping
    public List<ProdutoResponse> listar(
            @Parameter(description = "Parte do nome a pesquisar", example = "note")
            @RequestParam(required = false) String nome) {
        return service.buscarPorNome(nome).stream()
                .map(ProdutoResponse::de)
                .toList();
    }

    // GET /produtos/5
    @Operation(summary = "Busca um produto pelo id")
    @ApiResponse(responseCode = "200", description = "Produto encontrado")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    @GetMapping("/{id}")
    public ProdutoResponse buscar(@PathVariable Long id) {
        return ProdutoResponse.de(service.buscarPorId(id));
    }

    // POST /produtos  (corpo JSON) -> 201 Created + cabeçalho Location: /produtos/{id}
    @Operation(summary = "Cria um produto",
            description = "Devolve o produto criado e o cabeçalho `Location` com a URL dele.")
    @ApiResponse(responseCode = "201", description = "Produto criado")
    @ApiResponse(responseCode = "400", description = "Dados inválidos (o campo `erros` diz o problema de cada campo)")
    @PostMapping
    public ResponseEntity<ProdutoResponse> criar(@Valid @RequestBody ProdutoRequest request) {
        Produto criado = service.criar(request.paraEntidade());
        URI location = ServletUriComponentsBuilder.fromCurrentRequest()
                .path("/{id}")
                .buildAndExpand(criado.getId())
                .toUri();
        return ResponseEntity.created(location).body(ProdutoResponse.de(criado));
    }

    // PUT /produtos/5  (corpo JSON) -> substitui os dados do produto 5
    @Operation(summary = "Atualiza um produto", description = "Substitui todos os dados do produto.")
    @ApiResponse(responseCode = "200", description = "Produto atualizado")
    @ApiResponse(responseCode = "400", description = "Dados inválidos")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    @PutMapping("/{id}")
    public ProdutoResponse atualizar(@PathVariable Long id,
                                     @Valid @RequestBody ProdutoRequest request) {
        return ProdutoResponse.de(service.atualizar(id, request.paraEntidade()));
    }

    // DELETE /produtos/5 -> 204 No Content (sucesso, sem corpo)
    @Operation(summary = "Remove um produto")
    @ApiResponse(responseCode = "204", description = "Produto removido")
    @ApiResponse(responseCode = "404", description = "Produto não encontrado")
    @ApiResponse(responseCode = "409", description = "O produto tem preços registrados e não pode ser removido")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> remover(@PathVariable Long id) {
        service.remover(id);
        return ResponseEntity.noContent().build();
    }
}
