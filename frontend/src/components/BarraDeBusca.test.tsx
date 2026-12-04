import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import BarraDeBusca from './BarraDeBusca'

describe('BarraDeBusca', () => {
  it('renderiza o campo de busca e oculta o botão Limpar quando vazio', () => {
    render(<BarraDeBusca aoBuscar={vi.fn()} />)

    expect(screen.getByPlaceholderText('Buscar produto pelo nome...')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: 'Buscar' })).toBeInTheDocument()
    expect(screen.queryByRole('button', { name: 'Limpar' })).not.toBeInTheDocument()
  })

  it('envia o termo digitado ao clicar em Buscar', async () => {
    const user = userEvent.setup()
    const aoBuscar = vi.fn()
    render(<BarraDeBusca aoBuscar={aoBuscar} />)

    await user.type(screen.getByPlaceholderText('Buscar produto pelo nome...'), 'Notebook')
    await user.click(screen.getByRole('button', { name: 'Buscar' }))

    expect(aoBuscar).toHaveBeenCalledTimes(1)
    expect(aoBuscar).toHaveBeenCalledWith('Notebook')
  })

  it('mostra o botão Limpar ao digitar e limpa a busca ao clicar nele', async () => {
    const user = userEvent.setup()
    const aoBuscar = vi.fn()
    render(<BarraDeBusca aoBuscar={aoBuscar} />)

    const campo = screen.getByPlaceholderText('Buscar produto pelo nome...')
    await user.type(campo, 'Mouse')

    const botaoLimpar = screen.getByRole('button', { name: 'Limpar' })
    expect(botaoLimpar).toBeInTheDocument()

    await user.click(botaoLimpar)

    expect(campo).toHaveValue('')
    expect(aoBuscar).toHaveBeenCalledWith('')
    expect(screen.queryByRole('button', { name: 'Limpar' })).not.toBeInTheDocument()
  })
})
