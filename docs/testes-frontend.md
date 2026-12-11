# Testes automatizados do Front-end (Busca Fácil)

Este documento explica, passo a passo e em linguagem simples, como funcionam os **42 testes automatizados** (da v0.2; a v0.3 acrescentou 6, de login e sessão, descritos em [`frontend.md`](frontend.md), seção 19.5, total de **48**) criados para o front-end do **Busca Fácil**, quais ferramentas são usadas, por que cada escolha foi feita e o que cada teste verifica.

---

## Sumário

1. [Por que testar o front-end separado do back-end?](#1-por-que-testar-o-front-end-separado-do-back-end)
2. [Ferramentas usadas (o que são, como funcionam e por que usar)](#2-ferramentas-usadas-o-que-são-como-funcionam-e-por-que-usar)
3. [Como o ambiente de testes foi configurado](#3-como-o-ambiente-de-testes-foi-configurado)
4. [Conceitos importantes para ler qualquer teste](#4-conceitos-importantes-para-ler-qualquer-teste)
5. [Explicação detalhada de cada arquivo de teste (42 testes)](#5-explicação-detalhada-de-cada-arquivo-de-teste-42-testes)
   - [5.1 `src/api.test.ts` (14 testes)](#51-srcapitestts-14-testes)
   - [5.2 `src/components/BarraDeBusca.test.tsx` (3 testes)](#52-srccomponentsbarradebuscatesttsx-3-testes)
   - [5.3 `src/components/CartaoProduto.test.tsx` (3 testes)](#53-srccomponentscartaoprodutotesttsx-3-testes)
   - [5.4 `src/components/FormularioProduto.test.tsx` (4 testes)](#54-srccomponentsformularioprodutotesttsx-4-testes)
   - [5.5 `src/components/GerenciarLojas.test.tsx` (6 testes)](#55-srccomponentsgerenciarlojastesttsx-6-testes)
   - [5.6 `src/components/PainelPrecos.test.tsx` (6 testes)](#56-srccomponentspainelprecostesttsx-6-testes)
   - [5.7 `src/App.test.tsx` (6 testes)](#57-srcapptesttsx-6-testes)
6. [Comandos para rodar no dia a dia](#6-comandos-para-rodar-no-dia-a-dia)
7. [Problemas comuns e cuidados ao criar novos testes](#7-problemas-comuns-e-cuidados-ao-criar-novos-testes)

---

## 1. Por que testar o front-end separado do back-end?

No back-end Java, os testes rodam contra um banco em memória (**H2**) para não depender do MySQL nem da rede. No front-end fazemos a mesma coisa ao contrário: testamos a interface **React** sem precisar ligar a API Spring Boot nem o banco de dados.

Em vez de fazer requisições reais para `http://localhost:8080`, nós **simulamos** as respostas do servidor (o que chamamos de *mock*). Isso traz três ganhos:

- **Velocidade:** todos os 42 testes rodam em cerca de 3 a 4 segundos.
- **Previsibilidade:** conseguimos simular facilmente erros difíceis de reproduzir na mão, como erro `502 Bad Gateway`, conflito `409` ou servidor fora do ar.
- **Independência:** você descobre exatamente se um bug está na tela (React/TypeScript) ou na API (Java).

---

## 2. Ferramentas usadas (o que são, como funcionam e por que usar)

Todas foram instaladas como `devDependencies` em `frontend/package.json`, ou seja, **só existem durante o desenvolvimento e os testes** e não aumentam o tamanho do site final gerado em `dist/`.

| Ferramenta | O que é | Como funciona | Por que usar neste projeto |
|---|---|---|---|
| **Vitest** (`5.1.2`) | Executor de testes (*test runner*) para projetos JavaScript/TypeScript. | Lê a configuração do Vite, compila `.ts` e `.tsx` na hora e executa os arquivos `*.test.ts` / `*.test.tsx`, comparando o resultado real com o esperado (`expect`). | O projeto usa **Vite 8**; o Vitest compartilha o mesmo motor, evitando configurar Babel ou Jest do zero. |
| **jsdom** | Simulador de navegador em memória para Node.js. | Implementa objetos de navegador (`window`, `document`, elementos HTML, eventos) dentro do terminal, sem precisar abrir Chrome ou Firefox. | Componentes React precisam de um DOM (*Document Object Model*, a árvore de elementos HTML) para renderizar. |
| **@testing-library/react** | Biblioteca de utilitários para testar componentes React. | Oferece a função `render()` (desenha o componente no `jsdom`) e `screen` (permite buscar botões, textos e campos como uma pessoa usuária faria). | Testa **comportamento visível** em vez de detalhes internos (como nomes de variáveis de estado). |
| **@testing-library/user-event** | Simulador realista de ações do usuário. | Dispara toda a cadeia de eventos do navegador ao digitar (`user.type`), clicar (`user.click`) ou escolher opção num `<select>` (`user.selectOptions`). | Garante que eventos como `onChange` e `onSubmit` funcionem exatamente como no navegador real. |
| **@testing-library/jest-dom** | Pacote de verificações (*matchers*) extras para HTML. | Adiciona métodos ao `expect(...)`, como `.toBeInTheDocument()`, `.toHaveValue()`, `.toBeDisabled()`, `.toHaveClass()` e `.toHaveAttribute()`. | Deixa o código do teste muito mais legível e gera mensagens de erro claras se falhar. |

---

## 3. Como o ambiente de testes foi configurado

Quatro arquivos sustentam a execução da suíte:

1. **`frontend/package.json`**
   - Adicionou o script `"test": "vitest run"` (executa todos os testes uma vez e termina) e `"test:watch": "vitest"` (fica aberto reexecutando testes automaticamente quando você salva um arquivo).
2. **`frontend/vitest.config.ts`**
   - Usa `mergeConfig` para aproveitar toda a configuração de `frontend/vite.config.ts` (como o plugin do React) e acrescenta:
     - `environment: 'jsdom'`: ativa o navegador simulado em memória.
     - `setupFiles: './src/test/setup.ts'`: aponta o arquivo que prepara o ambiente antes dos testes.
3. **`frontend/tsconfig.node.json`**
   - Incluiu `vitest.config.ts` em `"include"` para o compilador TypeScript (`tsc -b`) validar também o arquivo de configuração dos testes durante o `npm run build`.
4. **`frontend/src/test/setup.ts`**
   - Importa `@testing-library/jest-dom/vitest` para ativar os *matchers* extras no Vitest.
   - Registra `afterEach(() => { cleanup() })` para apagar do DOM virtual tudo o que foi renderizado após cada teste, garantindo que um teste nunca suje o próximo.

---

## 4. Conceitos importantes para ler qualquer teste

Antes de olhar cada arquivo, vale entender 5 peças que aparecem o tempo todo:

### A) `describe`, `it` e `expect`
- `describe('Nome', () => { ... })`: agrupa testes relacionados (como uma pasta).
- `it('faz tal coisa', () => { ... })`: define **um caso de teste**. O padrão segue *Arrange – Act – Assert* (Preparar → Agir → Verificar).
- `expect(valor).toBe(...)`: afirma o resultado esperado. Se não bater, o teste falha.

### B) `vi.fn()`, `vi.mock()`, `vi.stubGlobal()` e `vi.spyOn()` (Mocks e Espiões)
Um **mock** é um "dublê" programável: ele finge ser uma função real e registra quantas vezes foi chamado e com quais argumentos.
- `vi.fn()`: cria uma função falsa (ex.: `const aoBuscar = vi.fn()`). Podemos configurar o retorno dela com `.mockResolvedValue(...)` (quando retorna uma `Promise` de sucesso) ou `.mockRejectedValue(...)` (quando simula falha).
- `vi.stubGlobal('fetch', fetchMock)`: substitui a função global `fetch` do navegador por um dublê, evitando chamadas HTTP reais.
- `vi.mock('../api', ...)`: intercepta um módulo inteiro. Nos testes de componentes, usamos `importOriginal` para manter intactas classes e funções puras (como `ErroApi`, `formatarPreco` e `formatarData`) e substituir apenas as funções de rede (`criarLoja`, `listarProdutos`, etc.).
- `vi.spyOn(window, 'confirm')`: observa e controla o popup nativo `confirm(...)` do navegador, retornando `true` (usuário clicou em OK) ou `false` (usuário cancelou).

### C) Como a Testing Library encontra elementos (`getBy`, `queryBy`, `findBy`)
Existem três prefixos para buscar algo na tela via `screen`:
- **`getBy...`**: procura **agora** e **falha** se não encontrar. Use quando o elemento já deve estar visível.
- **`queryBy...`**: procura **agora** e devolve `null` se não encontrar. Use junto com `.not.toBeInTheDocument()` para provar que algo **sumiu** ou **não apareceu**.
- **`findBy...`**: **espera** de forma assíncrona (`await`) o elemento aparecer (útil depois de um `useEffect` ou clique que chama a API).

### D) `within(elemento)`
Limita a busca para dentro de um bloco específico da tela (por exemplo, dentro da `<table>` ou de uma `<tr>` específica), evitando confundir botões ou textos repetidos em outros lugares da página.

### E) `userEvent.setup()`
Cria uma sessão de usuário simulado (`const user = userEvent.setup()`). Todas as ações (`await user.type(...)`, `await user.click(...)`) são assíncronas e precisam de `await`.

---

## 5. Explicação detalhada de cada arquivo de teste (42 testes)

### 5.1 `src/api.test.ts` (14 testes)

Testa toda a camada de comunicação HTTP e formatação em `frontend/src/api.ts`. Substitui o `fetch` global usando `vi.stubGlobal('fetch', fetchMock)` e devolve objetos `Response` simulados.

#### Grupo: `produtos` (5 testes)
1. **`lista todos os produtos quando o filtro é vazio ou só espaços`**
   - Chama `listarProdutos('   ')`.
   - Verifica se o `.trim()` funcionou e a requisição foi para `'/produtos'` (sem `?nome=`).
2. **`codifica o termo de busca na URL ao listar produtos por nome`**
   - Chama `listarProdutos('  Café 3  ')`.
   - Confirma que os espaços extras foram removidos e o texto foi codificado com `encodeURIComponent`, gerando `'/produtos?nome=Caf%C3%A9%203'`.
3. **`envia POST ao criar produto`**
   - Chama `criarProduto(...)` e verifica método `POST`, cabeçalho `Content-Type: application/json`, corpo serializado em JSON e retorno do objeto criado.
4. **`envia PUT ao atualizar produto`**
   - Chama `atualizarProduto(10, ...)` e confirma envio de `PUT` para `'/produtos/10'` com os novos dados.
5. **`envia DELETE e trata resposta 204 No Content sem corpo`**
   - Simula resposta HTTP `204` (sem JSON no corpo) para `removerProduto(10)`.
   - Garante que a função retorna `undefined` em vez de tentar fazer `resposta.json()` e quebrar.

#### Grupo: `lojas e ofertas` (5 testes)
6. **`lista lojas em /lojas`**
   - Confirma que `listarLojas()` chama `'/lojas'` e retorna a lista recebida.
7. **`envia site como null quando o campo de site está em branco`**
   - Chama `criarLoja({ nome: 'Loja Local', site: '   ' })`.
   - Verifica a regra do front-end: como o back-end só aceita `null` ou URL `http(s)://`, espaços viram `site: null` no JSON enviado.
8. **`mantém o endereço do site quando preenchido ao criar loja`**
   - Garante que um site válido (`'https://loja.com.br'`) é preservado no corpo enviado ao `POST /lojas`.
9. **`remove loja com DELETE /lojas/{id}`**
   - Confirma `DELETE` na rota `'/lojas/3'` com resposta `204`.
10. **`chama os endpoints corretos de ofertas, comparação e histórico`**
    - Executa em sequência `registrarOferta`, `removerOferta`, `compararPrecos` e `historicoDePrecos`.
    - Verifica cada rota e método na ordem exata: `POST /ofertas`, `DELETE /ofertas/7`, `GET /produtos/1/precos` e `GET /produtos/1/ofertas`.

#### Grupo: `tratamento de erros (ErroApi)` (2 testes)
11. **`lança ErroApi com detail e mapa de erros do Problem Details`**
    - Simula resposta HTTP `400` no padrão RFC 9457 (`{ detail: 'Dados inválidos.', erros: { nome: 'é obrigatório' } }`).
    - Garante que `criarProduto` rejeita com uma instância de `ErroApi` contendo `status: 400`, `message` e o mapa `erros`.
12. **`usa mensagem genérica quando a resposta de erro não é JSON válido`**
    - Simula resposta HTTP `502` com texto puro (`'Bad Gateway'`, não JSON).
    - Garante que o `.catch(() => null)` evita falha de parse e gera `ErroApi` com `'Erro 502 ao falar com o servidor.'` e `erros: {}`.

#### Grupo: `formatação` (2 testes)
13. **`formata valores numéricos como moeda brasileira (BRL)`**
    - Verifica que `formatarPreco(4299.9)` vira `R$ 4.299,90` e `formatarPreco(0)` vira `R$ 0,00` (usando regex `\s*` porque `Intl.NumberFormat` coloca um espaço inseparável `\u00a0` após `R$`).
14. **`formata data ISO no padrão brasileiro curto`**
    - Verifica que `formatarData('2026-11-20T10:30:00')` exibe dia/mês/ano (`20/11/2026`) e hora (`10:30`).

---

### 5.2 `src/components/BarraDeBusca.test.tsx` (3 testes)

Testa o formulário de pesquisa (`BarraDeBusca.tsx`). Não faz chamadas HTTP; apenas recebe a prop `aoBuscar`.

1. **`renderiza o campo de busca e oculta o botão Limpar quando vazio`**
   - Renderiza o componente sem digitar nada.
   - Garante que o input (`placeholder="Buscar produto pelo nome..."`) e o botão `Buscar` existem, mas `Limpar` **não** aparece (`queryByRole` é `null`).
2. **`envia o termo digitado ao clicar em Buscar`**
   - Digita `'Notebook'` e clica em `Buscar`.
   - Verifica que `aoBuscar` foi chamado uma vez com `'Notebook'` (provando que o `onSubmit` capturou o evento e evitou recarregar a página).
3. **`mostra o botão Limpar ao digitar e limpa a busca ao clicar nele`**
   - Digita `'Mouse'`, confirma que o botão `Limpar` apareceu e clica nele.
   - Verifica três coisas: o campo voltou a ficar vazio (`''`), `aoBuscar` foi chamado com `''` (para recarregar todos os produtos) e o botão `Limpar` desapareceu novamente.

---

### 5.3 `src/components/CartaoProduto.test.tsx` (3 testes)

Testa o cartão individual de produto (`CartaoProduto.tsx`), que recebe `produto`, `selecionado` e três callbacks (`aoVerPrecos`, `aoEditar`, `aoRemover`).

1. **`exibe nome, categoria e descrição quando informados`**
   - Renderiza um produto completo.
   - Verifica o título `<h3>`, a etiqueta de categoria, o texto da descrição e a classe CSS `'cartao'` sem `'selecionado'`.
2. **`omite categoria e descrição quando forem nulas e aplica classe selecionado`**
   - Renderiza um produto com `categoria: null` e `descricao: null` e `selecionado={true}`.
   - Garante que o componente não quebra com valores `null` e aplica as classes `'cartao'` e `'selecionado'`.
3. **`dispara os callbacks corretos ao clicar em Preços, Editar e Remover`**
   - Clica nos três botões do cartão.
   - Garante que `aoVerPrecos`, `aoEditar` e `aoRemover` são chamados recebendo o objeto `produto` correspondente.

---

### 5.4 `src/components/FormularioProduto.test.tsx` (4 testes)

Testa o formulário compartilhado de cadastro e edição de produto (`FormularioProduto.tsx`).

1. **`cadastra um novo produto e limpa os campos após sucesso`**
   - Renderiza com `produtoEmEdicao={null}` (modo cadastro).
   - Confirma título `'Cadastrar produto'` e ausência do botão `'Cancelar'`.
   - Preenche Nome, Categoria e Descrição, clica em `'Cadastrar'`, verifica os dados passados para `aoSalvar` e confirma que os três campos são limpos em seguida.
2. **`preenche os campos no modo edição e chama aoCancelar ao cancelar`**
   - Renderiza com um `produtoEmEdicao` onde `categoria` é `null`.
   - Confirma título `'Editando: Mouse'`, conversão de `null` para string vazia `''` no campo Categoria, edição do nome e envio via `'Salvar alterações'`.
   - Clica em `'Cancelar'` e verifica se `aoCancelar` foi chamado.
3. **`mostra erros por campo e mensagem geral quando aoSalvar falha com ErroApi`**
   - Configura `aoSalvar` para rejeitar com `new ErroApi(400, 'Erro de validação.', { nome: 'é obrigatório' })`.
   - Submete o formulário e garante que tanto a mensagem do campo (`'é obrigatório'`) quanto a geral (`'Erro de validação.'`) aparecem na tela.
4. **`mostra mensagem genérica de rede quando ocorre erro inesperado e desabilita botão enquanto salva`**
   - Cria uma `Promise` controlada manualmente (fica pendente até o teste decidir rejeitá-la).
   - Logo após o clique em `'Cadastrar'`, verifica que o texto muda para `'Salvando...'` e o botão fica `disabled` (evitando cliques duplos).
   - Depois rejeita com `new Error('Failed to fetch')` e verifica a mensagem `'Não foi possível falar com o servidor.'` e a reabilitação do botão.

---

### 5.5 `src/components/GerenciarLojas.test.tsx` (6 testes)

Testa o painel de listagem, cadastro e remoção de lojas (`GerenciarLojas.tsx`). Faz mock parcial de `../api` para controlar `criarLoja` e `removerLoja` mantendo `ErroApi` real.

1. **`mostra mensagem de lista vazia quando não há lojas`**
   - Renderiza com `lojas={[]}` e verifica o texto `'Nenhuma loja cadastrada.'`.
2. **`lista as lojas exibindo site ou "sem site"`**
   - Renderiza duas lojas (uma com URL, outra com `site: null`) e confere que a segunda exibe `'sem site'`.
3. **`cadastra uma loja, limpa os campos e chama aoMudar`**
   - Preenche nome e site, envia o formulário e confirma que `criarLoja` recebeu os dados, `aoMudar` foi chamado para atualizar a lista no `App`, e os inputs foram limpos.
4. **`exibe erro retornado pela API ao tentar cadastrar loja inválida ou duplicada`**
   - Simula `ErroApi(409, 'Já existe uma loja com este nome.', {})` e confirma que a mensagem de conflito aparece na tela.
5. **`remove loja após confirmação e não remove se usuário cancelar`**
   - Usa `vi.spyOn(window, 'confirm')`.
   - Na primeira tentativa simula usuário clicando em *Cancelar* (`false`) e confirma que `removerLoja` **não** foi chamado.
   - Na segunda simula *OK* (`true`), confirma o texto da pergunta (`'Remover a loja "Loja do Bairro"?'`), a chamada `removerLoja(2)` e o recarregamento via `aoMudar`.
6. **`exibe erro quando remoção falha porque a loja possui preços`**
   - Simula `confirm` retornando `true` e `removerLoja` rejeitando com `ErroApi(409, 'Loja possui preços registrados.')`, verificando a exibição da mensagem.

---

### 5.6 `src/components/PainelPrecos.test.tsx` (6 testes)

Testa o painel de comparação, registro de oferta e histórico de um produto (`PainelPrecos.tsx`). Faz mock das funções `compararPrecos`, `historicoDePrecos`, `registrarOferta` e `removerOferta`.

1. **`carrega comparação e histórico ao abrir e destaca o menor preço`**
   - Simula duas ofertas retornadas em paralelo.
   - Usa `within(tabela)` para inspecionar as linhas: confirma que a primeira linha de dados tem classe CSS `'menor-preco'`, etiqueta `'menor preço'` e link `<a href="https://kabum.com.br">` para loja com site, enquanto a loja sem `lojaSite` aparece como texto simples sem `<a>`.
2. **`exibe estados vazios e aviso quando não há lojas cadastradas`**
   - Renderiza sem ofertas e com `lojas={[]}`.
   - Confirma as três mensagens de estado vazio: `'Nenhum preço registrado ainda.'`, `'Cadastre uma loja abaixo para registrar preços.'` e `'Sem histórico.'`.
3. **`registra oferta convertendo vírgula para ponto e recarrega as listas`**
   - Seleciona a loja `'10'` no `<select>`, digita `'4299,90'` (padrão brasileiro com vírgula) e envia.
   - Garante que `registrarOferta` recebeu `preco: 4299.9` (número JavaScript válido), que o campo foi limpo e que `compararPrecos` e `historicoDePrecos` foram chamados novamente (2 vezes ao todo).
4. **`mostra erro de validação retornado pela API ao registrar preço inválido`**
   - Simula `ErroApi(400, 'Dados inválidos.', { preco: 'deve ser maior que zero' })` ao enviar preço `'0'` e verifica a exibição do erro do campo.
5. **`remove oferta do histórico após confirmação e chama aoFechar ao clicar em Fechar`**
   - Confirma remoção com `window.confirm` retornando `true`, verifica `removerOferta(100)` e o recarregamento das listas; depois clica em `'Fechar'` e valida a chamada de `aoFechar`.
6. **`exibe erro caso o carregamento inicial dos preços falhe`**
   - Faz `compararPrecos` rejeitar na abertura do painel e verifica a mensagem `'Não foi possível carregar os preços.'`.

---

### 5.7 `src/App.test.tsx` (6 testes)

Testa o componente raiz (`App.tsx`) integrando todos os componentes filhos juntos (`BarraDeBusca`, `CartaoProduto`, `FormularioProduto`, `GerenciarLojas` e `PainelPrecos`), simulando apenas as chamadas de `src/api.ts`.

1. **`carrega produtos e lojas inicialmente e remove mensagem de carregamento`**
   - Verifica que `'Carregando...'` aparece imediatamente após montar o `App`.
   - Depois aguarda com `findByRole` a renderização dos produtos e lojas retornados pela API simulada e confirma que `'Carregando...'` desapareceu.
2. **`exibe erro amigável quando o backend está indisponível`**
   - Simula falha de rede no carregamento inicial (`listarProdutos` rejeita).
   - Confirma que a mensagem `'Não foi possível carregar os produtos. O backend está rodando na porta 8080?'` aparece.
3. **`busca produtos pelo termo digitado e atualiza o título da listagem`**
   - Digita `'Café'` na `BarraDeBusca` e clica em `'Buscar'`.
   - Verifica que `listarProdutos('Café')` foi chamado e o subtítulo mudou de `'Todos os produtos'` para `'Resultados para "Café"'`.
4. **`permite cadastrar um novo produto e editar um existente`**
   - Preenche `'Batedeira'` no `FormularioProduto` e cadastra (`criarProduto`).
   - Em seguida clica em `'Editar'` num cartão existente, confirma que o formulário entra no modo `'Editando: Cafeteira'`, altera o nome para `'Cafeteira Expressa'` e salva (`atualizarProduto`).
5. **`abre e fecha o painel de preços de um produto`**
   - Clica em `'Preços'` em um produto, aguarda aparecer `'Preços de Cafeteira'` e depois clica em `'Fechar'`, confirmando que o painel é removido da tela.
6. **`exibe erro da API quando não é possível remover produto com preços registrados`**
   - Simula `confirm` retornando `true` e `removerProduto` rejeitando com `ErroApi(409, 'Produto possui preços registrados.')`, verificando que o aviso de conflito aparece no topo da tela.

---

## 6. Comandos para rodar no dia a dia

Todos os comandos devem ser executados dentro da pasta `frontend/` (no Windows PowerShell, use `npm.cmd` caso a política de execução bloqueie `npm.ps1`):

| Objetivo | Comando | O que faz |
|---|---|---|
| Rodar todos os testes uma vez | `npm test` | Executa `vitest run` em todos os arquivos `*.test.ts(x)` e mostra o resumo. |
| Modo observação (*watch*) | `npm run test:watch` | Reexecuta automaticamente os testes afetados cada vez que você salva um arquivo. |
| Rodar só um arquivo de teste | `npx vitest run src/api.test.ts` | Útil para focar em um único componente enquanto corrige algo. |
| Verificar boas práticas (linter) | `npm run lint` | Executa o **oxlint** em todos os arquivos (incluindo os testes). |
| Conferir tipos TypeScript e build | `npm run build` | Roda `tsc -b` + `vite build` garantindo que nada quebrou a compilação de produção. |

---

## 7. Problemas comuns e cuidados ao criar novos testes

- **Espaço inseparável em valores monetários:** `Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })` gera `"R$\u00a04.299,90"` (com espaço inseparável `\u00a0`, não espaço comum `" "`). Por isso, prefira comparar com regex `/R\$\s*4\.299,90/`.
- **Esquecer `await` em ações assíncronas:** sempre use `await user.click(...)`, `await user.type(...)` e `await screen.findBy...` quando houver chamada de API ou mudança assíncrona de estado.
- **Erros no `jsdom` com `window.confirm`:** o `jsdom` não implementa caixas de diálogo reais por padrão; por isso, sempre use `vi.spyOn(window, 'confirm').mockReturnValue(true)` (ou `false`) em testes de remoção e restaure com `vi.restoreAllMocks()` no `afterEach`.
- **Não quebrar `instanceof ErroApi`:** ao fazer `vi.mock('../api', ...)` em componentes que verificam `e instanceof ErroApi`, use `importOriginal` para manter a classe `ErroApi` original no módulo mockado.
