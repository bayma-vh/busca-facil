package com.busca_facil.backend.auth;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.busca_facil.backend.usuario.Usuario;
import com.busca_facil.backend.usuario.UsuarioNaoEncontradoException;
import com.busca_facil.backend.usuario.UsuarioResponse;
import com.busca_facil.backend.usuario.UsuarioService;

// Login: confere e-mail e senha e, se estiverem certos, devolve um token.
@Service
public class AuthService {

    private final UsuarioService usuarioService;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;

    public AuthService(UsuarioService usuarioService, PasswordEncoder passwordEncoder,
                       TokenService tokenService) {
        this.usuarioService = usuarioService;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
    }

    @Transactional(readOnly = true)
    public TokenResponse entrar(String email, String senha) {
        Usuario usuario;
        try {
            usuario = usuarioService.buscarPorEmail(email);
        } catch (UsuarioNaoEncontradoException e) {
            throw new CredenciaisInvalidasException(); // mesma resposta da senha errada
        }
        // matches(senhaDigitada, hashGuardado): aplica o BCrypt na senha digitada com o mesmo sal
        // que está dentro do hash e compara. A senha original nunca é "desembaralhada".
        if (!passwordEncoder.matches(senha, usuario.getSenhaHash())) {
            throw new CredenciaisInvalidasException();
        }
        return new TokenResponse(
                tokenService.gerar(usuario),
                "Bearer",
                tokenService.validadeEmSegundos(),
                UsuarioResponse.de(usuario));
    }
}
