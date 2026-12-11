import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { cadastrar, entrar, ErroApi } from '../api'
import PainelLogin from './PainelLogin'

// Substitui só entrar e cadastrar por funções falsas; o resto do api.ts continua de verdade.
vi.mock('../api', async (importOriginal) => {
  const atual = await importOriginal<typeof import('../api')>()
  return { ...atual, entrar: vi.fn(), cadastrar: vi.fn() }
})

const entrarMock = vi.mocked(entrar)
const cadastrarMock = vi.mocked(cadastrar)
const sessao = { token: 'abc', usuario: { id: 1, nome: 'Victor', email: 'victor@email.com' } }

describe('PainelLogin', () => {
  afterEach(() => {
    vi.clearAllMocks()
  })

  it('entra com e-mail e senha e avisa o App', async () => {
    const user = userEvent.setup()
    const aoEntrar = vi.fn()
    entrarMock.mockResolvedValueOnce(sessao)
    render(<PainelLogin aoEntrar={aoEntrar} />)

    await user.type(screen.getByPlaceholderText('E-mail'), 'victor@email.com')
    await user.type(screen.getByPlaceholderText('Senha'), 'senhaSegura123')
    await user.click(screen.getByRole('button', { name: 'Entrar' }))

    expect(entrarMock).toHaveBeenCalledWith('victor@email.com', 'senhaSegura123')
    expect(aoEntrar).toHaveBeenCalledWith(sessao)
  })

  it('mostra a mensagem do backend quando a senha está errada', async () => {
    const user = userEvent.setup()
    const aoEntrar = vi.fn()
    entrarMock.mockRejectedValueOnce(new ErroApi(401, 'E-mail ou senha inválidos.'))
    render(<PainelLogin aoEntrar={aoEntrar} />)

    await user.type(screen.getByPlaceholderText('E-mail'), 'victor@email.com')
    await user.type(screen.getByPlaceholderText('Senha'), 'errada123')
    await user.click(screen.getByRole('button', { name: 'Entrar' }))

    expect(await screen.findByText('E-mail ou senha inválidos.')).toBeInTheDocument()
    expect(aoEntrar).not.toHaveBeenCalled()
  })

  it('alterna para "Criar conta" e cadastra com nome, e-mail e senha', async () => {
    const user = userEvent.setup()
    const aoEntrar = vi.fn()
    cadastrarMock.mockResolvedValueOnce(sessao)
    render(<PainelLogin aoEntrar={aoEntrar} />)

    await user.click(screen.getByRole('button', { name: 'Criar conta' }))
    await user.type(screen.getByPlaceholderText('Seu nome'), 'Victor')
    await user.type(screen.getByPlaceholderText('E-mail'), 'victor@email.com')
    await user.type(screen.getByPlaceholderText('Senha'), 'senhaSegura123')
    await user.click(screen.getByRole('button', { name: 'Criar conta' }))

    expect(cadastrarMock).toHaveBeenCalledWith('Victor', 'victor@email.com', 'senhaSegura123')
    expect(aoEntrar).toHaveBeenCalledWith(sessao)
  })
})
