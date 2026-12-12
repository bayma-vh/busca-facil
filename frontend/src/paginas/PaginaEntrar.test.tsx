import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { entrar, ErroApi, type Sessao } from '../api'
import PaginaEntrar from './PaginaEntrar'

// Substitui só a função entrar por uma falsa; o resto do api.ts continua de verdade.
vi.mock('../api', async (importOriginal) => {
  const atual = await importOriginal<typeof import('../api')>()
  return { ...atual, entrar: vi.fn() }
})

const entrarMock = vi.mocked(entrar)
const sessao: Sessao = { token: 'abc', usuario: { id: 1, nome: 'Victor', email: 'victor@email.com', perfil: 'CLIENTE' } }

// Monta um mini-roteador: /entrar mostra a página e os outros endereços mostram só um texto,
// para o teste conferir para onde a página navegou depois do login.
function renderizar(aoEntrar = vi.fn(), estado?: object) {
  render(
    <MemoryRouter initialEntries={[{ pathname: '/entrar', state: estado }]}>
      <Routes>
        <Route path="/entrar" element={<PaginaEntrar sessao={null} aoEntrar={aoEntrar} />} />
        <Route path="/" element={<p>Página inicial</p>} />
        <Route path="/gerenciar-lojas" element={<p>Página de lojas</p>} />
      </Routes>
    </MemoryRouter>,
  )
  return aoEntrar
}

async function preencherEEnviar(email: string, senha: string) {
  const user = userEvent.setup()
  await user.type(screen.getByLabelText('E-mail'), email)
  await user.type(screen.getByLabelText('Senha'), senha)
  await user.click(screen.getByRole('button', { name: 'Entrar' }))
}

describe('PaginaEntrar', () => {
  afterEach(() => {
    vi.clearAllMocks()
  })

  it('entra, avisa o App e vai para a página inicial', async () => {
    entrarMock.mockResolvedValueOnce(sessao)
    const aoEntrar = renderizar()

    await preencherEEnviar('victor@email.com', 'senhaSegura123')

    expect(entrarMock).toHaveBeenCalledWith('victor@email.com', 'senhaSegura123')
    expect(aoEntrar).toHaveBeenCalledWith(sessao)
    expect(await screen.findByText('Página inicial')).toBeInTheDocument()
  })

  it('volta para a página que pediu login (state.de da RotaProtegida)', async () => {
    entrarMock.mockResolvedValueOnce(sessao)
    renderizar(vi.fn(), { de: '/gerenciar-lojas' })

    expect(screen.getByText('Entre para acessar essa página.')).toBeInTheDocument()
    await preencherEEnviar('victor@email.com', 'senhaSegura123')

    expect(await screen.findByText('Página de lojas')).toBeInTheDocument()
  })

  it('mostra a mensagem do backend quando a senha está errada e continua na página', async () => {
    entrarMock.mockRejectedValueOnce(new ErroApi(401, 'E-mail ou senha inválidos.'))
    const aoEntrar = renderizar()

    await preencherEEnviar('victor@email.com', 'errada123')

    expect(await screen.findByText('E-mail ou senha inválidos.')).toBeInTheDocument()
    expect(aoEntrar).not.toHaveBeenCalled()
    expect(screen.getByRole('heading', { name: 'Entrar' })).toBeInTheDocument()
  })

  it('mostra o aviso de sessão expirada que veio na navegação', () => {
    renderizar(vi.fn(), { aviso: 'Sua sessão expirou. Entre novamente para continuar.' })

    expect(screen.getByText('Sua sessão expirou. Entre novamente para continuar.')).toBeInTheDocument()
  })
})
