import { render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { describe, expect, it, vi } from 'vitest'
import type { Produto } from '../api'
import CartaoProduto from './CartaoProduto'

const produtoCompleto: Produto = {
  id: 1,
  nome: 'Monitor 27"',
  categoria: 'Periféricos',
  descricao: 'Painel IPS 144Hz',
}

describe('CartaoProduto', () => {
  it('exibe nome, categoria e descrição quando informados', () => {
    render(
      <CartaoProduto
        produto={produtoCompleto}
        selecionado={false}
        aoVerPrecos={vi.fn()}
        aoEditar={vi.fn()}
        aoRemover={vi.fn()}
      />,
    )

    expect(screen.getByRole('heading', { name: 'Monitor 27"' })).toBeInTheDocument()
    expect(screen.getByText('Periféricos')).toBeInTheDocument()
    expect(screen.getByText('Painel IPS 144Hz')).toBeInTheDocument()
    expect(screen.getByRole('listitem')).toHaveClass('cartao')
    expect(screen.getByRole('listitem')).not.toHaveClass('selecionado')
  })

  it('omite categoria e descrição quando forem nulas e aplica classe selecionado', () => {
    const produtoMinimo: Produto = { id: 2, nome: 'Cabo HDMI', categoria: null, descricao: null }

    render(
      <CartaoProduto
        produto={produtoMinimo}
        selecionado={true}
        aoVerPrecos={vi.fn()}
        aoEditar={vi.fn()}
        aoRemover={vi.fn()}
      />,
    )

    expect(screen.getByRole('heading', { name: 'Cabo HDMI' })).toBeInTheDocument()
    expect(screen.getByRole('listitem')).toHaveClass('cartao', 'selecionado')
  })

  it('dispara os callbacks corretos ao clicar em Preços, Editar e Remover', async () => {
    const user = userEvent.setup()
    const aoVerPrecos = vi.fn()
    const aoEditar = vi.fn()
    const aoRemover = vi.fn()

    render(
      <CartaoProduto
        produto={produtoCompleto}
        selecionado={false}
        aoVerPrecos={aoVerPrecos}
        aoEditar={aoEditar}
        aoRemover={aoRemover}
      />,
    )

    await user.click(screen.getByRole('button', { name: 'Preços' }))
    await user.click(screen.getByRole('button', { name: 'Editar' }))
    await user.click(screen.getByRole('button', { name: 'Remover' }))

    expect(aoVerPrecos).toHaveBeenCalledWith(produtoCompleto)
    expect(aoEditar).toHaveBeenCalledWith(produtoCompleto)
    expect(aoRemover).toHaveBeenCalledWith(produtoCompleto)
  })
})
