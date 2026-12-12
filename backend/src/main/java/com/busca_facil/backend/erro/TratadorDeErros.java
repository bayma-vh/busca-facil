package com.busca_facil.backend.erro;

import java.util.LinkedHashMap;
import java.util.Map;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import com.busca_facil.backend.auth.CredenciaisInvalidasException;

// @RestControllerAdvice: "vigia" todos os controllers. Quando um deles lança uma exceção,
// o método @ExceptionHandler correspondente monta a resposta HTTP.
// ProblemDetail = formato padrão de erro em JSON (RFC 9457), Content-Type application/problem+json.
//
// @Order(HIGHEST_PRECEDENCE): com spring.mvc.problemdetails.enabled=true, o Spring Boot registra
// o SEU PRÓPRIO tratador (ProblemDetailsExceptionHandler), que também trata
// MethodArgumentNotValidException e respondia antes do nosso ("Invalid request content.", sem o
// mapa "erros"). Com prioridade máxima, o nosso é consultado primeiro; o do Spring continua
// tratando os casos que não cobrimos (JSON malformado, id não numérico...).
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class TratadorDeErros {

    // Qualquer "não encontrado" (produto, loja, oferta) -> 404 Not Found.
    // Funciona para as subclasses porque o Spring procura o handler pela hierarquia da exceção.
    @ExceptionHandler(RecursoNaoEncontradoException.class)
    public ProblemDetail naoEncontrado(RecursoNaoEncontradoException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.NOT_FOUND, ex.getMessage());
        problema.setTitle("Recurso não encontrado");
        return problema;
    }

    // Regra de negócio violada no service (ex.: nome em branco) -> 400 Bad Request
    @ExceptionHandler(IllegalArgumentException.class)
    public ProblemDetail regraViolada(IllegalArgumentException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, ex.getMessage());
        problema.setTitle("Requisição inválida");
        return problema;
    }

    // Pedido válido, mas que conflita com o estado atual dos dados -> 409 Conflict.
    // Ex.: loja com nome repetido, remover produto que ainda tem ofertas.
    @ExceptionHandler(IllegalStateException.class)
    public ProblemDetail conflito(IllegalStateException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.CONFLICT, ex.getMessage());
        problema.setTitle("Conflito");
        return problema;
    }

    // @Valid falhou no DTO -> 400 Bad Request, listando o erro de cada campo
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ProblemDetail validacao(MethodArgumentNotValidException ex) {
        Map<String, String> erros = new LinkedHashMap<>();
        ex.getBindingResult().getFieldErrors()
                .forEach(erro -> erros.putIfAbsent(erro.getField(), erro.getDefaultMessage()));

        ProblemDetail problema = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Um ou mais campos são inválidos.");
        problema.setTitle("Dados inválidos");
        problema.setProperty("erros", erros);   // campo extra no JSON: { "nome": "é obrigatório" }
        return problema;
    }

    // ---------- v0.3: autenticação -> 401 Unauthorized ----------
    // O cabeçalho WWW-Authenticate: Bearer é o padrão HTTP para dizer "esta rota pede um token Bearer".

    // Login com e-mail ou senha errados.
    @ExceptionHandler(CredenciaisInvalidasException.class)
    public ResponseEntity<ProblemDetail> credenciaisInvalidas(CredenciaisInvalidasException ex) {
        return naoAutenticado("Credenciais inválidas", ex.getMessage());
    }

    // Lançada pelo Spring Security (e repassada pelo SegurancaConfig): rota protegida sem token,
    // ou com token adulterado/expirado.
    @ExceptionHandler(AuthenticationException.class)
    public ResponseEntity<ProblemDetail> semLogin(AuthenticationException ex) {
        String detalhe = ex instanceof InvalidBearerTokenException
                ? "Token inválido ou expirado. Entre novamente."
                : "Faça login para continuar.";
        return naoAutenticado("Não autenticado", detalhe);
    }

    // ---------- Perfis: logado, mas sem permissão -> 403 Forbidden ----------
    // Lançada pelo Spring Security (e repassada pelo SegurancaConfig) quando uma conta CLIENTE
    // tenta criar, alterar ou remover algo do catálogo.
    @ExceptionHandler(AccessDeniedException.class)
    public ProblemDetail semPermissao(AccessDeniedException ex) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.FORBIDDEN,
                "Só contas de empresa podem cadastrar, alterar e remover produtos, lojas e preços.");
        problema.setTitle("Acesso negado");
        return problema;
    }

    private ResponseEntity<ProblemDetail> naoAutenticado(String titulo, String detalhe) {
        ProblemDetail problema = ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, detalhe);
        problema.setTitle(titulo);
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .header(HttpHeaders.WWW_AUTHENTICATE, "Bearer")
                .body(problema);
    }
}
