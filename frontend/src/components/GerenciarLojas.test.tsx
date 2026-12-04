import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { criarLoja, ErroApi, removerLoja, type Loja } from '../api'
import GerenciarLojas from './GerenciarLojas'

vi.mock('../api', async (importOriginal) => {
  const atual = await importOriginal<typeof import('../api')>()
  return {
    ...atual,
    criarLoja: vi.fn(),
    removerLoja: vi.fn(),
  }
})

const criarLojaMock = vi.mocked(criarLoja)
const removerLojaMock = vi.mocked(removerLoja)

const lojasExemplo: Loja[] = [
  { id: 1, nome: 'Kabum', site: 'https://kabum.com.br' },
  { id: 2, nome: 'Loja do Bairro', site: null },
]

describe('GerenciarLojas', () => {
  afterEach(() => {
    vi.restoreAllMocks()
    vi.clearAllMocks()
  })

  it('mostra mensagem de lista vazia quando não há lojas', () => {
    render(<GerenciarLojas lojas={[]} aoMudar={vi.fn()} />)

    expect(screen.getByText('Nenhuma loja cadastrada.')).toBeInTheDocument()
  })

  it('lista as lojas exibindo site ou "sem site"', () => {
    render(<GerenciarLojas lojas={lojasExemplo} aoMudar={vi.fn()} />)

    expect(screen.getByText('Kabum')).toBeInTheDocument()
    expect(screen.getByText('https://kabum.com.br')).toBeInTheDocument()
    expect(screen.getByText('Loja do Bairro')).toBeInTheDocument()
    expect(screen.getByText('sem site')).toBeInTheDocument()
  })

  it('cadastra uma loja, limpa os campos e chama aoMudar', async () => {
    const user = userEvent.setup()
    const aoMudar = vi.fn().mockResolvedValue(undefined)
    criarLojaMock.mockResolvedValueOnce({ id: 3, nome: 'Amazon', site: 'https://amazon.com.br' })

    render(<GerenciarLojas lojas={[]} aoMudar={aoMudar} />)

    const campoNome = screen.getByPlaceholderText('Nome da loja')
    const campoSite = screen.getByPlaceholderText('https://site-da-loja.com.br')

    await user.type(campoNome, 'Amazon')
    await user.type(campoSite, 'https://amazon.com.br')
    await user.click(screen.getByRole('button', { name: 'Cadastrar loja' }))

    expect(criarLojaMock).toHaveBeenCalledWith({
      nome: 'Amazon',
      site: 'https://amazon.com.br',
    })
    expect(aoMudar).toHaveBeenCalledTimes(1)
    expect(campoNome).toHaveValue('')
    expect(campoSite).toHaveValue('')
  })

  it('exibe erro retornado pela API ao tentar cadastrar loja inválida ou duplicada', async () => {
    const user = userEvent.setup()
    criarLojaMock.mockRejectedValueOnce(
      new ErroApi(409, 'Já existe uma loja com este nome.', {}),
    )

    render(<GerenciarLojas lojas={lojasExemplo} aoMudar={vi.fn()} />)

    await user.type(screen.getByPlaceholderText('Nome da loja'), 'Kabum')
    await user.click(screen.getByRole('button', { name: 'Cadastrar loja' }))

    expect(await screen.findByText('Já existe uma loja com este nome.')).toBeInTheDocument()
  })

  it('remove loja após confirmação e não remove se usuário cancelar', async () => {
    const user = userEvent.setup()
    const aoMudar = vi.fn().mockResolvedValue(undefined)
    const confirmSpy = vi.spyOn(window, 'confirm')
    removerLojaMock.mockResolvedValue(undefined)

    render(<GerenciarLojas lojas={lojasExemplo} aoMudar={aoMudar} />)

    const botoesRemover = screen.getAllByRole('button', { name: 'Remover' })

    confirmSpy.mockReturnValueOnce(false)
    await user.click(botoesRemover[0])
    expect(removerLojaMock).not.toHaveBeenCalled()

    confirmSpy.mockReturnValueOnce(true)
    await user.click(botoesRemover[1])
    expect(confirmSpy).toHaveBeenCalledWith('Remover a loja "Loja do Bairro"?')
    expect(removerLojaMock).toHaveBeenCalledWith(2)
    expect(aoMudar).toHaveBeenCalledTimes(1)
  })

  it('exibe erro quando remoção falha porque a loja possui preços', async () => {
    const user = userEvent.setup()
    vi.spyOn(window, 'confirm').mockReturnValue(true)
    removerLojaMock.mockRejectedValueOnce(
      new ErroApi(409, 'Loja possui preços registrados.'),
    )

    render(<GerenciarLojas lojas={lojasExemplo} aoMudar={vi.fn()} />)

    await user.click(screen.getAllByRole('button', { name: 'Remover' })[0])

    expect(await screen.findByText('Loja possui preços registrados.')).toBeInTheDocument()
  })
})
