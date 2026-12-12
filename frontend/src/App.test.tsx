import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter } from 'react-router'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import {
  atualizarProduto,
  compararPrecos,
  criarProduto,
  ErroApi,
  historicoDePrecos,
  listarLojas,
  listarProdutos,
  removerProduto,
  type Loja,
  type Produto,
} from './api'
import App from './App'

vi.mock('./api', async (importOriginal) => {
  const atual = await importOriginal<typeof import('./api')>()
  return {
    ...atual,
    listarProdutos: vi.fn(),
    criarProduto: vi.fn(),
    atualizarProduto: vi.fn(),
    removerProduto: vi.fn(),
    listarLojas: vi.fn(),
    compararPrecos: vi.fn(),
    historicoDePrecos: vi.fn(),
  }
})

const listarProdutosMock = vi.mocked(listarProdutos)
const criarProdutoMock = vi.mocked(criarProduto)
const atualizarProdutoMock = vi.mocked(atualizarProduto)
const removerProdutoMock = vi.mocked(removerProduto)
const listarLojasMock = vi.mocked(listarLojas)
const compararPrecosMock = vi.mocked(compararPrecos)
const historicoDePrecosMock = vi.mocked(historicoDePrecos)

const produtosIniciais: Produto[] = [
  { id: 1, nome: 'Cafeteira', categoria: 'Eletro', descricao: 'Elétrica' },
  { id: 2, nome: 'Torradeira', categoria: 'Eletro', descricao: null },
]
const lojasIniciais: Loja[] = [{ id: 10, nome: 'Magazine', site: null }]
const sessaoEmpresa = { token: 'abc', usuario: { id: 1, nome: 'Victor', email: 'victor@email.com', perfil: 'EMPRESA' } }
const sessaoCliente = { token: 'def', usuario: { id: 2, nome: 'Ana', email: 'ana@email.com', perfil: 'CLIENTE' } }

// Grava uma sessão no localStorage, como se a pessoa tivesse entrado antes: o App já abre logado.
function entrarComo(sessao: typeof sessaoEmpresa) {
  localStorage.setItem('busca-facil:sessao', JSON.stringify(sessao))
}

// Desde as páginas, o App usa rotas e precisa de um roteador em volta.
// MemoryRouter é um roteador que guarda o endereço na memória (o teste não tem barra de endereços);
// "initialEntries" diz em qual endereço o teste começa.
function renderizarEm(endereco = '/') {
  return render(
    <MemoryRouter initialEntries={[endereco]}>
      <App />
    </MemoryRouter>,
  )
}

describe('App', () => {
  beforeEach(() => {
    listarProdutosMock.mockResolvedValue(produtosIniciais)
    listarLojasMock.mockResolvedValue(lojasIniciais)
    compararPrecosMock.mockResolvedValue([])
    historicoDePrecosMock.mockResolvedValue([])
  })

  afterEach(() => {
    vi.restoreAllMocks()
    vi.clearAllMocks()
  })

  it('carrega produtos e lojas inicialmente e remove mensagem de carregamento', async () => {
    renderizarEm()

    expect(screen.getByText('Carregando...')).toBeInTheDocument()

    expect(await screen.findByRole('heading', { name: 'Cafeteira' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Torradeira' })).toBeInTheDocument()
    expect(listarLojasMock).toHaveBeenCalled() // as lojas são carregadas para o painel de preços
    expect(screen.queryByText('Carregando...')).not.toBeInTheDocument()
  })

  it('exibe erro amigável quando o backend está indisponível', async () => {
    listarProdutosMock.mockRejectedValueOnce(new Error('ECONNREFUSED'))

    renderizarEm()

    expect(
      await screen.findByText(
        'Não foi possível carregar os produtos. O backend está rodando na porta 8080?',
      ),
    ).toBeInTheDocument()
  })

  it('busca produtos pelo termo digitado e atualiza o título da listagem', async () => {
    const user = userEvent.setup()
    renderizarEm()

    await screen.findByRole('heading', { name: 'Cafeteira' })

    listarProdutosMock.mockResolvedValueOnce([produtosIniciais[0]])

    await user.type(screen.getByPlaceholderText('Buscar produto pelo nome...'), 'Café')
    await user.click(screen.getByRole('button', { name: 'Buscar' }))

    expect(listarProdutosMock).toHaveBeenLastCalledWith('Café')
    expect(await screen.findByRole('heading', { name: 'Resultados para "Café"' })).toBeInTheDocument()
  })

  it('permite cadastrar um novo produto e editar um existente', async () => {
    const user = userEvent.setup()
    criarProdutoMock.mockResolvedValueOnce({ id: 3, nome: 'Batedeira', categoria: '', descricao: '' })
    atualizarProdutoMock.mockResolvedValueOnce({
      id: 1,
      nome: 'Cafeteira Expressa',
      categoria: 'Eletro',
      descricao: 'Elétrica',
    })

    entrarComo(sessaoEmpresa) // só contas EMPRESA veem o formulário e o botão Editar
    renderizarEm()
    await screen.findByRole('heading', { name: 'Cafeteira' })

    await user.type(screen.getByLabelText(/Nome/), 'Batedeira')
    await user.click(screen.getByRole('button', { name: 'Cadastrar' }))

    expect(criarProdutoMock).toHaveBeenCalledWith({
      nome: 'Batedeira',
      categoria: '',
      descricao: '',
    })

    const botoesEditar = screen.getAllByRole('button', { name: 'Editar' })
    await user.click(botoesEditar[0])

    expect(screen.getByRole('heading', { name: 'Editando: Cafeteira' })).toBeInTheDocument()
    const campoNome = screen.getByLabelText(/Nome/)
    await user.clear(campoNome)
    await user.type(campoNome, 'Cafeteira Expressa')
    await user.click(screen.getByRole('button', { name: 'Salvar alterações' }))

    expect(atualizarProdutoMock).toHaveBeenCalledWith(1, {
      nome: 'Cafeteira Expressa',
      categoria: 'Eletro',
      descricao: 'Elétrica',
    })
  })

  it('abre e fecha o painel de preços de um produto', async () => {
    const user = userEvent.setup()
    renderizarEm()

    await screen.findByRole('heading', { name: 'Cafeteira' })

    const botoesPrecos = screen.getAllByRole('button', { name: 'Preços' })
    await user.click(botoesPrecos[0])

    expect(await screen.findByRole('heading', { name: 'Preços de Cafeteira' })).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: 'Fechar' }))
    expect(screen.queryByRole('heading', { name: 'Preços de Cafeteira' })).not.toBeInTheDocument()
  })

  it('exibe erro da API quando não é possível remover produto com preços registrados', async () => {
    const user = userEvent.setup()
    vi.spyOn(window, 'confirm').mockReturnValue(true)
    removerProdutoMock.mockRejectedValueOnce(
      new ErroApi(409, 'Produto possui preços registrados.'),
    )

    entrarComo(sessaoEmpresa)
    renderizarEm()
    await screen.findByRole('heading', { name: 'Cafeteira' })

    const botoesRemover = screen.getAllByRole('button', { name: 'Remover' })
    await user.click(botoesRemover[0])

    expect(await screen.findByText('Produto possui preços registrados.')).toBeInTheDocument()
  })

  it('sem sessão, o menu mostra Entrar e Criar conta; com sessão, o nome e Sair', async () => {
    const { unmount } = renderizarEm()
    await screen.findByRole('heading', { name: 'Cafeteira' })

    expect(screen.getByRole('link', { name: 'Entrar' })).toBeInTheDocument()
    expect(screen.getByRole('link', { name: 'Criar conta' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Sair' })).not.toBeInTheDocument()
    unmount()

    // Com uma sessão salva (login de antes), o App já abre logado.
    entrarComo(sessaoEmpresa)
    const user = userEvent.setup()
    renderizarEm()
    await screen.findByRole('heading', { name: 'Cafeteira' })
    expect(screen.getByText('Victor')).toBeInTheDocument()

    // Sair apaga a sessão e o menu volta a oferecer o login.
    await user.click(screen.getByRole('button', { name: 'Sair' }))
    expect(screen.getByRole('link', { name: 'Entrar' })).toBeInTheDocument()
    expect(localStorage.getItem('busca-facil:sessao')).toBeNull()
  })

  it('navega pelo menu entre a página de produtos e a de criar conta', async () => {
    const user = userEvent.setup()
    renderizarEm()
    await screen.findByRole('heading', { name: 'Cafeteira' })

    await user.click(screen.getByRole('link', { name: 'Criar conta' }))
    expect(screen.getByRole('heading', { name: 'Criar conta' })).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Cafeteira' })).not.toBeInTheDocument()

    await user.click(screen.getByRole('link', { name: 'Produtos' }))
    expect(await screen.findByRole('heading', { name: 'Cafeteira' })).toBeInTheDocument()
  })

  it('a página de lojas exige login: sem sessão, leva para /entrar', async () => {
    renderizarEm('/gerenciar-lojas')

    expect(screen.getByRole('heading', { name: 'Entrar' })).toBeInTheDocument()
    expect(screen.getByText('Entre para acessar essa página.')).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Lojas' })).not.toBeInTheDocument()
  })

  it('a página de lojas abre com sessão e mostra as lojas carregadas', async () => {
    entrarComo(sessaoEmpresa)
    renderizarEm('/gerenciar-lojas')

    expect(screen.getByRole('heading', { name: 'Lojas' })).toBeInTheDocument()
    expect(await screen.findByText('Magazine')).toBeInTheDocument()
  })

  it('conta CLIENTE em /gerenciar-lojas vê "Acesso só para empresas" e o menu não mostra Lojas', async () => {
    entrarComo(sessaoCliente)
    renderizarEm('/gerenciar-lojas')

    expect(screen.getByRole('heading', { name: 'Acesso só para empresas' })).toBeInTheDocument()
    expect(screen.queryByRole('heading', { name: 'Lojas' })).not.toBeInTheDocument()
    expect(screen.queryByRole('link', { name: 'Lojas' })).not.toBeInTheDocument()
  })

  it('visitante e conta CLIENTE não veem o formulário de produto nem Editar/Remover', async () => {
    const { unmount } = renderizarEm()
    await screen.findByRole('heading', { name: 'Cafeteira' })
    expect(screen.queryByRole('button', { name: 'Cadastrar' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Editar' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Remover' })).not.toBeInTheDocument()
    unmount()

    entrarComo(sessaoCliente)
    renderizarEm()
    await screen.findByRole('heading', { name: 'Cafeteira' })
    expect(screen.getByText('Sua conta é de cliente: você pode consultar produtos e comparar preços.')).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Cadastrar' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Editar' })).not.toBeInTheDocument()
    // Ver os preços continua liberado.
    expect(screen.getAllByRole('button', { name: 'Preços' }).length).toBe(2)
  })

  it('mostra "Página não encontrada" em um endereço que não existe', () => {
    renderizarEm('/endereco-que-nao-existe')

    expect(screen.getByRole('heading', { name: 'Página não encontrada' })).toBeInTheDocument()
  })
})
