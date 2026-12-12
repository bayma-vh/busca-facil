import { render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import {
  compararPrecos,
  ErroApi,
  historicoDePrecos,
  registrarOferta,
  removerOferta,
  type Loja,
  type Oferta,
  type Produto,
} from '../api'
import PainelPrecos from './PainelPrecos'

vi.mock('../api', async (importOriginal) => {
  const atual = await importOriginal<typeof import('../api')>()
  return {
    ...atual,
    compararPrecos: vi.fn(),
    historicoDePrecos: vi.fn(),
    registrarOferta: vi.fn(),
    removerOferta: vi.fn(),
  }
})

const compararPrecosMock = vi.mocked(compararPrecos)
const historicoDePrecosMock = vi.mocked(historicoDePrecos)
const registrarOfertaMock = vi.mocked(registrarOferta)
const removerOfertaMock = vi.mocked(removerOferta)

const produto: Produto = { id: 1, nome: 'Notebook Dell', categoria: 'Informática', descricao: null }
const lojas: Loja[] = [
  { id: 10, nome: 'Kabum', site: 'https://kabum.com.br' },
  { id: 20, nome: 'Loja Física', site: null },
]
const ofertas: Oferta[] = [
  {
    id: 100,
    produtoId: 1,
    produtoNome: 'Notebook Dell',
    lojaId: 10,
    lojaNome: 'Kabum',
    lojaSite: 'https://kabum.com.br',
    preco: 4299.9,
    dataColeta: '2026-11-20T10:00:00',
  },
  {
    id: 101,
    produtoId: 1,
    produtoNome: 'Notebook Dell',
    lojaId: 20,
    lojaNome: 'Loja Física',
    lojaSite: null,
    preco: 4599.0,
    dataColeta: '2026-11-19T14:00:00',
  },
]

describe('PainelPrecos', () => {
  beforeEach(() => {
    compararPrecosMock.mockResolvedValue([])
    historicoDePrecosMock.mockResolvedValue([])
  })

  afterEach(() => {
    vi.restoreAllMocks()
    vi.clearAllMocks()
  })

  it('carrega comparação e histórico ao abrir e destaca o menor preço', async () => {
    compararPrecosMock.mockResolvedValueOnce(ofertas)
    historicoDePrecosMock.mockResolvedValueOnce(ofertas)

    render(<PainelPrecos produto={produto} lojas={lojas} podeEditar aoFechar={vi.fn()} />)

    expect(screen.getByRole('heading', { name: 'Preços de Notebook Dell' })).toBeInTheDocument()

    const tabela = await screen.findByRole('table')
    const linhas = within(tabela).getAllByRole('row')
    // linha 0 = cabeçalho, linha 1 = menor preço, linha 2 = segunda loja
    expect(linhas[1]).toHaveClass('menor-preco')
    expect(within(linhas[1]).getByText('menor preço')).toBeInTheDocument()
    expect(within(linhas[1]).getByRole('link', { name: 'Kabum' })).toHaveAttribute(
      'href',
      'https://kabum.com.br',
    )
    expect(within(linhas[2]).queryByRole('link')).not.toBeInTheDocument()
    expect(within(linhas[2]).getByText('Loja Física')).toBeInTheDocument()
  })

  it('exibe estados vazios e aviso quando não há lojas cadastradas', async () => {
    render(<PainelPrecos produto={produto} lojas={[]} podeEditar aoFechar={vi.fn()} />)

    expect(await screen.findByText('Nenhum preço registrado ainda.')).toBeInTheDocument()
    expect(screen.getByText('Cadastre uma loja na página Lojas para registrar preços.')).toBeInTheDocument()
    expect(screen.getByText('Sem histórico.')).toBeInTheDocument()
  })

  it('registra oferta convertendo vírgula para ponto e recarrega as listas', async () => {
    const user = userEvent.setup()
    registrarOfertaMock.mockResolvedValueOnce(ofertas[0])

    render(<PainelPrecos produto={produto} lojas={lojas} podeEditar aoFechar={vi.fn()} />)

    await screen.findByText('Nenhum preço registrado ainda.')

    await user.selectOptions(screen.getByRole('combobox'), '10')
    const campoPreco = screen.getByPlaceholderText('Preço (ex.: 4299,90)')
    await user.type(campoPreco, '4299,90')
    await user.click(screen.getByRole('button', { name: 'Registrar' }))

    expect(registrarOfertaMock).toHaveBeenCalledWith({
      produtoId: 1,
      lojaId: 10,
      preco: 4299.9,
    })
    expect(campoPreco).toHaveValue('')
    expect(compararPrecosMock).toHaveBeenCalledTimes(2)
    expect(historicoDePrecosMock).toHaveBeenCalledTimes(2)
  })

  it('mostra erro de validação retornado pela API ao registrar preço inválido', async () => {
    const user = userEvent.setup()
    registrarOfertaMock.mockRejectedValueOnce(
      new ErroApi(400, 'Dados inválidos.', { preco: 'deve ser maior que zero' }),
    )

    render(<PainelPrecos produto={produto} lojas={lojas} podeEditar aoFechar={vi.fn()} />)

    await screen.findByText('Nenhum preço registrado ainda.')

    await user.selectOptions(screen.getByRole('combobox'), '10')
    await user.type(screen.getByPlaceholderText('Preço (ex.: 4299,90)'), '0')
    await user.click(screen.getByRole('button', { name: 'Registrar' }))

    expect(await screen.findByText('deve ser maior que zero')).toBeInTheDocument()
  })

  it('remove oferta do histórico após confirmação e chama aoFechar ao clicar em Fechar', async () => {
    const user = userEvent.setup()
    const aoFechar = vi.fn()
    vi.spyOn(window, 'confirm').mockReturnValue(true)
    compararPrecosMock.mockResolvedValue(ofertas)
    historicoDePrecosMock.mockResolvedValue(ofertas)
    removerOfertaMock.mockResolvedValueOnce(undefined)

    render(<PainelPrecos produto={produto} lojas={lojas} podeEditar aoFechar={aoFechar} />)

    const botoesRemover = await screen.findAllByRole('button', { name: 'Remover' })
    await user.click(botoesRemover[0])

    expect(removerOfertaMock).toHaveBeenCalledWith(100)
    expect(compararPrecosMock).toHaveBeenCalledTimes(2)

    await user.click(screen.getByRole('button', { name: 'Fechar' }))
    expect(aoFechar).toHaveBeenCalledTimes(1)
  })

  it('sem permissão de edição, mostra comparação e histórico mas esconde registrar e remover', async () => {
    compararPrecosMock.mockResolvedValue(ofertas)
    historicoDePrecosMock.mockResolvedValue(ofertas)

    render(<PainelPrecos produto={produto} lojas={lojas} podeEditar={false} aoFechar={vi.fn()} />)

    expect(await screen.findByRole('heading', { name: 'Histórico' })).toBeInTheDocument()
    expect(screen.getAllByText(ofertas[0].lojaNome).length).toBeGreaterThan(0)
    expect(screen.queryByRole('heading', { name: 'Registrar preço' })).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Remover' })).not.toBeInTheDocument()
  })

  it('exibe erro caso o carregamento inicial dos preços falhe', async () => {
    compararPrecosMock.mockRejectedValueOnce(new Error('Network error'))

    render(<PainelPrecos produto={produto} lojas={lojas} podeEditar aoFechar={vi.fn()} />)

    expect(await screen.findByText('Não foi possível carregar os preços.')).toBeInTheDocument()
  })
})
