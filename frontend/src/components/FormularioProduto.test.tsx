import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import { ErroApi, type Produto } from '../api'
import FormularioProduto from './FormularioProduto'

describe('FormularioProduto', () => {
  it('cadastra um novo produto e limpa os campos após sucesso', async () => {
    const user = userEvent.setup()
    const aoSalvar = vi.fn().mockResolvedValue(undefined)

    render(<FormularioProduto produtoEmEdicao={null} aoSalvar={aoSalvar} aoCancelar={vi.fn()} />)

    expect(screen.getByRole('heading', { name: 'Cadastrar produto' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Cancelar' })).not.toBeInTheDocument()

    const campoNome = screen.getByLabelText(/Nome/)
    const campoCategoria = screen.getByLabelText('Categoria')
    const campoDescricao = screen.getByLabelText('Descrição')

    await user.type(campoNome, 'Teclado Mecânico')
    await user.type(campoCategoria, 'Periféricos')
    await user.type(campoDescricao, 'Switch marrom')
    await user.click(screen.getByRole('button', { name: 'Cadastrar' }))

    expect(aoSalvar).toHaveBeenCalledWith({
      nome: 'Teclado Mecânico',
      categoria: 'Periféricos',
      descricao: 'Switch marrom',
    })
    expect(campoNome).toHaveValue('')
    expect(campoCategoria).toHaveValue('')
    expect(campoDescricao).toHaveValue('')
  })

  it('preenche os campos no modo edição e chama aoCancelar ao cancelar', async () => {
    const user = userEvent.setup()
    const aoSalvar = vi.fn().mockResolvedValue(undefined)
    const aoCancelar = vi.fn()
    const produto: Produto = { id: 5, nome: 'Mouse', categoria: null, descricao: 'Sem fio' }

    render(<FormularioProduto produtoEmEdicao={produto} aoSalvar={aoSalvar} aoCancelar={aoCancelar} />)

    expect(screen.getByRole('heading', { name: 'Editando: Mouse' })).toBeInTheDocument()
    expect(screen.getByLabelText(/Nome/)).toHaveValue('Mouse')
    expect(screen.getByLabelText('Categoria')).toHaveValue('')
    expect(screen.getByLabelText('Descrição')).toHaveValue('Sem fio')

    await user.clear(screen.getByLabelText(/Nome/))
    await user.type(screen.getByLabelText(/Nome/), 'Mouse Gamer')
    await user.click(screen.getByRole('button', { name: 'Salvar alterações' }))

    expect(aoSalvar).toHaveBeenCalledWith({
      nome: 'Mouse Gamer',
      categoria: '',
      descricao: 'Sem fio',
    })

    await user.click(screen.getByRole('button', { name: 'Cancelar' }))
    expect(aoCancelar).toHaveBeenCalledTimes(1)
  })

  it('mostra erros por campo e mensagem geral quando aoSalvar falha com ErroApi', async () => {
    const user = userEvent.setup()
    const aoSalvar = vi
      .fn()
      .mockRejectedValue(new ErroApi(400, 'Erro de validação.', { nome: 'é obrigatório' }))

    render(<FormularioProduto produtoEmEdicao={null} aoSalvar={aoSalvar} aoCancelar={vi.fn()} />)

    await user.click(screen.getByRole('button', { name: 'Cadastrar' }))

    expect(await screen.findByText('é obrigatório')).toBeInTheDocument()
    expect(screen.getByText('Erro de validação.')).toBeInTheDocument()
  })

  it('mostra mensagem genérica de rede quando ocorre erro inesperado e desabilita botão enquanto salva', async () => {
    const user = userEvent.setup()
    let rejeitar!: (erro: Error) => void
    const aoSalvar = vi.fn(
      () =>
        new Promise<void>((_, reject) => {
          rejeitar = reject
        }),
    )

    render(<FormularioProduto produtoEmEdicao={null} aoSalvar={aoSalvar} aoCancelar={vi.fn()} />)

    await user.click(screen.getByRole('button', { name: 'Cadastrar' }))

    const botaoSalvando = screen.getByRole('button', { name: 'Salvando...' })
    expect(botaoSalvando).toBeDisabled()

    rejeitar(new Error('Failed to fetch'))

    expect(await screen.findByText('Não foi possível falar com o servidor.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Cadastrar' })).toBeEnabled()
  })
})
