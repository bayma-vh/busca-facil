import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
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
    render(<App />)

    expect(screen.getByText('Carregando...')).toBeInTheDocument()

    expect(await screen.findByRole('heading', { name: 'Cafeteira' })).toBeInTheDocument()
    expect(screen.getByRole('heading', { name: 'Torradeira' })).toBeInTheDocument()
    expect(screen.getByText('Magazine')).toBeInTheDocument()
    expect(screen.queryByText('Carregando...')).not.toBeInTheDocument()
  })

  it('exibe erro amigável quando o backend está indisponível', async () => {
    listarProdutosMock.mockRejectedValueOnce(new Error('ECONNREFUSED'))

    render(<App />)

    expect(
      await screen.findByText(
        'Não foi possível carregar os produtos. O backend está rodando na porta 8080?',
      ),
    ).toBeInTheDocument()
  })

  it('busca produtos pelo termo digitado e atualiza o título da listagem', async () => {
    const user = userEvent.setup()
    render(<App />)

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

    render(<App />)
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
    render(<App />)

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

    render(<App />)
    await screen.findByRole('heading', { name: 'Cafeteira' })

    const botoesRemover = screen.getAllByRole('button', { name: 'Remover' })
    await user.click(botoesRemover[0])

    expect(await screen.findByText('Produto possui preços registrados.')).toBeInTheDocument()
  })

  it('v0.3: mostra o login sem sessão e o nome do usuário com sessão salva', async () => {
    const { unmount } = render(<App />)
    await screen.findByRole('heading', { name: 'Cafeteira' })

    // Sem sessão: formulário de login e nenhum botão Sair.
    expect(screen.getByRole('form', { name: 'Entrar' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Sair' })).not.toBeInTheDocument()
    unmount()

    // Com uma sessão salva (login de antes), o App já abre logado.
    localStorage.setItem(
      'busca-facil:sessao',
      JSON.stringify({ token: 'abc', usuario: { id: 1, nome: 'Victor', email: 'victor@email.com' } }),
    )
    const user = userEvent.setup()
    render(<App />)
    await screen.findByRole('heading', { name: 'Cafeteira' })

    expect(screen.getByText('Victor')).toBeInTheDocument()
    expect(screen.queryByRole('form', { name: 'Entrar' })).not.toBeInTheDocument()

    // Sair apaga a sessão e volta o formulário.
    await user.click(screen.getByRole('button', { name: 'Sair' }))
    expect(screen.getByRole('form', { name: 'Entrar' })).toBeInTheDocument()
    expect(localStorage.getItem('busca-facil:sessao')).toBeNull()
  })
})
