package com.busca_facil.backend.usuario;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// Regras de negócio de Usuario: cadastro (com a senha transformada em hash) e consulta por e-mail.
@Service
public class UsuarioService {

    private final UsuarioRepository repository;
    private final PasswordEncoder passwordEncoder;

    // PasswordEncoder é a interface do Spring Security para "embaralhar" e conferir senhas.
    // A implementação (BCrypt) é escolhida no SegurancaConfig; aqui só usamos.
    public UsuarioService(UsuarioRepository repository, PasswordEncoder passwordEncoder) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
    }

    @Transactional
    public Usuario cadastrar(String nome, String email, String senha, Perfil perfil) {
        String emailNormalizado = normalizarEmail(email);
        if (repository.existsByEmail(emailNormalizado)) {
            throw new IllegalStateException("Já existe um usuário com o e-mail " + emailNormalizado + ".");
        }
        Usuario usuario = new Usuario();
        usuario.setNome(nome.trim());
        usuario.setEmail(emailNormalizado);
        // encode() gera o hash BCrypt. Cada chamada usa um "sal" aleatório, então a mesma senha
        // produz hashes diferentes; mesmo assim, matches() consegue conferir (o sal vai dentro do hash).
        usuario.setSenhaHash(passwordEncoder.encode(senha));
        // Sem perfil informado, a conta nasce CLIENTE: o perfil com menos poder é o padrão seguro.
        usuario.setPerfil(perfil == null ? Perfil.CLIENTE : perfil);
        return repository.save(usuario);
    }

    @Transactional(readOnly = true)
    public Usuario buscarPorEmail(String email) {
        return repository.findByEmail(normalizarEmail(email))
                .orElseThrow(() -> new UsuarioNaoEncontradoException(email));
    }

    // "Fulano@Email.com " e "fulano@email.com" são o mesmo e-mail.
    // Normalizar aqui faz a regra valer no MySQL e no H2 (que diferencia maiúsculas no UNIQUE).
    static String normalizarEmail(String email) {
        return email == null ? null : email.trim().toLowerCase();
    }
}
