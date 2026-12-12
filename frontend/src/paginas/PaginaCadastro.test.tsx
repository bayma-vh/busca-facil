import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { MemoryRouter, Route, Routes } from 'react-router'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { cadastrar, ErroApi, type Sessao } from '../api'
import PaginaCadastro from './PaginaCadastro'

vi.mock('../api', async (importOriginal) => {
  const atual = await importOriginal<typeof import('../api')>()
  return { ...atual, cadastrar: vi.fn() }
})

const cadastrarMock = vi.mocked(cadastrar)
const sessao: Sessao = { token: 'abc', usuario: { id: 1, nome: 'Victor', email: 'victor@email.com', perfil: 'CLIENTE' } }

function renderizar(aoEntrar = vi.fn()) {
  render(
    <MemoryRouter initialEntries={['/cadastro']}>
      <Routes>
        <Route path="/cadastro" element={<PaginaCadastro sessao={null} aoEntrar={aoEntrar} />} />
        <Route path="/" element={<p>Página inicial</p>} />
      </Routes>
    </MemoryRouter>,
  )
  return aoEntrar
}

async function preencher(nome: string, email: string, senha: string, confirmacao: string) {
  const user = userEvent.setup()
  if (nome) await user.type(screen.getByLabelText('Nome'), nome)
  if (email) await user.type(screen.getByLabelText('E-mail'), email)
  if (senha) await user.type(screen.getByLabelText(/^Senha/), senha)
  if (confirmacao) await user.type(screen.getByLabelText('Confirme a senha'), confirmacao)
  await user.click(screen.getByRole('button', { name: 'Criar conta' }))
}

describe('PaginaCadastro', () => {
  afterEach(() => {
    vi.clearAllMocks()
  })

  it('cria a conta, entra e vai para a página inicial', async () => {
    cadastrarMock.mockResolvedValueOnce(sessao)
    const aoEntrar = renderizar()

    await preencher('Victor', 'victor@email.com', 'senhaSegura123', 'senhaSegura123')

    expect(cadastrarMock).toHaveBeenCalledWith('Victor', 'victor@email.com', 'senhaSegura123', 'CLIENTE')
    expect(aoEntrar).toHaveBeenCalledWith(sessao)
    expect(await screen.findByText('Página inicial')).toBeInTheDocument()
  })

  it('envia o perfil EMPRESA quando a pessoa marca "Empresa"', async () => {
    cadastrarMock.mockResolvedValueOnce({ ...sessao, usuario: { ...sessao.usuario, perfil: 'EMPRESA' } })
    renderizar()

    // O rádio começa em Cliente (o perfil com menos poder).
    expect(screen.getByLabelText(/^Cliente/)).toBeChecked()
    await userEvent.setup().click(screen.getByLabelText(/^Empresa/))
    await preencher('Loja Exemplo', 'empresa@email.com', 'senhaSegura123', 'senhaSegura123')

    expect(cadastrarMock).toHaveBeenCalledWith('Loja Exemplo', 'empresa@email.com', 'senhaSegura123', 'EMPRESA')
  })

  it('não chama o backend quando a confirmação de senha é diferente', async () => {
    renderizar()

    await preencher('Victor', 'victor@email.com', 'senhaSegura123', 'outraSenha456')

    expect(screen.getByText('Confirmação: as senhas não conferem')).toBeInTheDocument()
    expect(cadastrarMock).not.toHaveBeenCalled()
  })

  it('mostra os erros de validação do backend embaixo de cada campo (400)', async () => {
    cadastrarMock.mockRejectedValueOnce(
      new ErroApi(400, 'Dados inválidos.', { nome: 'é obrigatório', senha: 'deve ter entre 8 e 72 caracteres' }),
    )
    renderizar()

    await preencher('', 'victor@email.com', 'curta', 'curta')

    expect(await screen.findByText('Nome é obrigatório')).toBeInTheDocument()
    expect(screen.getByText('Senha deve ter entre 8 e 72 caracteres')).toBeInTheDocument()
  })

  it('mostra a mensagem do backend quando o e-mail já existe (409)', async () => {
    cadastrarMock.mockRejectedValueOnce(new ErroApi(409, 'Já existe um usuário com o e-mail victor@email.com.'))
    const aoEntrar = renderizar()

    await preencher('Victor', 'victor@email.com', 'senhaSegura123', 'senhaSegura123')

    expect(await screen.findByText('Já existe um usuário com o e-mail victor@email.com.')).toBeInTheDocument()
    expect(aoEntrar).not.toHaveBeenCalled()
  })
})
