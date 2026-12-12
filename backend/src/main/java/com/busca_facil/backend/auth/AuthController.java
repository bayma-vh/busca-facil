package com.busca_facil.backend.auth;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.busca_facil.backend.usuario.UsuarioResponse;
import com.busca_facil.backend.usuario.UsuarioService;

@Tag(name = "Autenticação", description = "Cadastro, login e dados do usuário logado")
@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UsuarioService usuarioService;
    private final AuthService authService;

    public AuthController(UsuarioService usuarioService, AuthService authService) {
        this.usuarioService = usuarioService;
        this.authService = authService;
    }

    @Operation(summary = "Cria uma conta",
            description = "A senha é guardada como hash BCrypt, nunca em texto puro. "
                    + "O campo `perfil` (CLIENTE ou EMPRESA) é opcional; sem ele, a conta é CLIENTE. "
                    + "Só contas EMPRESA podem cadastrar, alterar e remover produtos, lojas e preços.")
    @ApiResponse(responseCode = "201", description = "Conta criada")
    @ApiResponse(responseCode = "400", description = "Dados inválidos (o campo `erros` diz o problema de cada campo)")
    @ApiResponse(responseCode = "409", description = "Já existe uma conta com esse e-mail")
    @PostMapping("/cadastro")
    @ResponseStatus(HttpStatus.CREATED)
    public UsuarioResponse cadastrar(@Valid @RequestBody CadastroRequest request) {
        return UsuarioResponse.de(usuarioService.cadastrar(
                request.nome(), request.email(), request.senha(), request.perfil()));
    }

    @Operation(summary = "Entra (login)",
            description = "Devolve um token JWT. Envie-o nas rotas protegidas no cabeçalho "
                    + "`Authorization: Bearer <token>` (no Swagger, use o botão **Authorize**).")
    @ApiResponse(responseCode = "200", description = "Login feito; o corpo traz o token")
    @ApiResponse(responseCode = "400", description = "E-mail ou senha em branco")
    @ApiResponse(responseCode = "401", description = "E-mail ou senha inválidos")
    @PostMapping("/login")
    public TokenResponse entrar(@Valid @RequestBody LoginRequest request) {
        return authService.entrar(request.email(), request.senha());
    }

    // @AuthenticationPrincipal Jwt: o Spring Security já validou o token e entrega o conteúdo dele.
    // O "subject" (sub) é o e-mail que colocamos no TokenService.
    @Operation(summary = "Dados do usuário logado")
    @SecurityRequirement(name = "bearerAuth")
    @ApiResponse(responseCode = "200", description = "Usuário dono do token")
    @ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado")
    @GetMapping("/eu")
    public UsuarioResponse eu(@AuthenticationPrincipal Jwt jwt) {
        return UsuarioResponse.de(usuarioService.buscarPorEmail(jwt.getSubject()));
    }
}
