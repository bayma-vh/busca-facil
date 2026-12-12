## Modelo de dados

- **Produto** (id, nome, descrição, categoria) - v0.1 ✅

- **Loja** (id, nome, site) - v0.2 ✅ (`nome` único)

- **Oferta** (id, produto_id, loja_id, preço, data_coleta) - v0.2 ✅ (cada linha é uma coleta de preço; a tabela é o histórico)

- **Usuario** (id, nome, email, senha_hash, perfil) - v0.3 ✅ (`email` único, em minúsculas; `senha_hash` = hash BCrypt; `perfil` = `CLIENTE` ou `EMPRESA`, guardado como texto, padrão `CLIENTE`; só `EMPRESA` altera o catálogo)

- **Favorito** (usuario_id, produto_id) - v0.4

## Relacionamentos

- Um produto tem várias ofertas (1:N) ✅ `oferta.produto_id` → `produto.id`
- Uma loja tem várias ofertas (1:N) ✅ `oferta.loja_id` → `loja.id`
- Um Usuário tem vários Favoritos, que apontam para Produtos (N:N via tabela Favorito)

Detalhes da v0.2: `loja.md` e `oferta.md`. Da v0.3: `autenticacao.md`.
