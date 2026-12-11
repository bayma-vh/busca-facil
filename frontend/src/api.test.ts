import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import {
  atualizarProduto,
  compararPrecos,
  criarLoja,
  criarProduto,
  entrar,
  ErroApi,
  EVENTO_SESSAO_EXPIRADA,
  formatarData,
  formatarPreco,
  historicoDePrecos,
  lerSessao,
  listarLojas,
  listarProdutos,
  registrarOferta,
  removerLoja,
  removerOferta,
  removerProduto,
} from './api'

function respostaJson(corpo: unknown, status = 200): Response {
  return new Response(JSON.stringify(corpo), {
    status,
    headers: { 'Content-Type': 'application/json' },
  })
}

describe('api', () => {
  const fetchMock = vi.fn<typeof fetch>()

  beforeEach(() => {
    vi.stubGlobal('fetch', fetchMock)
  })

  afterEach(() => {
    vi.unstubAllGlobals()
    fetchMock.mockReset()
  })

  describe('produtos', () => {
    it('lista todos os produtos quando o filtro é vazio ou só espaços', async () => {
      fetchMock.mockResolvedValueOnce(respostaJson([]))

      const resultado = await listarProdutos('   ')

      expect(resultado).toEqual([])
      expect(fetchMock).toHaveBeenCalledWith(
        '/produtos',
        expect.objectContaining({
          headers: { 'Content-Type': 'application/json' },
        }),
      )
    })

    it('codifica o termo de busca na URL ao listar produtos por nome', async () => {
      fetchMock.mockResolvedValueOnce(respostaJson([{ id: 1, nome: 'Café 3 Corações', descricao: null, categoria: null }]))

      const resultado = await listarProdutos('  Café 3  ')

      expect(resultado).toHaveLength(1)
      expect(fetchMock).toHaveBeenCalledWith(
        '/produtos?nome=Caf%C3%A9%203',
        expect.any(Object),
      )
    })

    it('envia POST ao criar produto', async () => {
      const novo = { nome: 'Notebook', descricao: '16GB', categoria: 'Informática' }
      fetchMock.mockResolvedValueOnce(respostaJson({ id: 10, ...novo }, 201))

      const criado = await criarProduto(novo)

      expect(criado).toEqual({ id: 10, ...novo })
      expect(fetchMock).toHaveBeenCalledWith('/produtos', {
        method: 'POST',
        body: JSON.stringify(novo),
        headers: { 'Content-Type': 'application/json' },
      })
    })

    it('envia PUT ao atualizar produto', async () => {
      const dados = { nome: 'Notebook Pro', descricao: '32GB', categoria: 'Informática' }
      fetchMock.mockResolvedValueOnce(respostaJson({ id: 10, ...dados }))

      const atualizado = await atualizarProduto(10, dados)

      expect(atualizado.nome).toBe('Notebook Pro')
      expect(fetchMock).toHaveBeenCalledWith('/produtos/10', {
        method: 'PUT',
        body: JSON.stringify(dados),
        headers: { 'Content-Type': 'application/json' },
      })
    })

    it('envia DELETE e trata resposta 204 No Content sem corpo', async () => {
      fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }))

      const retorno = await removerProduto(10)

      expect(retorno).toBeUndefined()
      expect(fetchMock).toHaveBeenCalledWith('/produtos/10', {
        method: 'DELETE',
        headers: { 'Content-Type': 'application/json' },
      })
    })
  })

  describe('lojas e ofertas', () => {
    it('lista lojas em /lojas', async () => {
      fetchMock.mockResolvedValueOnce(respostaJson([{ id: 1, nome: 'Loja A', site: null }]))

      const lojas = await listarLojas()

      expect(lojas).toHaveLength(1)
      expect(fetchMock).toHaveBeenCalledWith('/lojas', expect.any(Object))
    })

    it('envia site como null quando o campo de site está em branco', async () => {
      fetchMock.mockResolvedValueOnce(respostaJson({ id: 1, nome: 'Loja Local', site: null }, 201))

      await criarLoja({ nome: 'Loja Local', site: '   ' })

      expect(fetchMock).toHaveBeenCalledWith('/lojas', {
        method: 'POST',
        body: JSON.stringify({ nome: 'Loja Local', site: null }),
        headers: { 'Content-Type': 'application/json' },
      })
    })

    it('mantém o endereço do site quando preenchido ao criar loja', async () => {
      fetchMock.mockResolvedValueOnce(
        respostaJson({ id: 2, nome: 'Loja Web', site: 'https://loja.com.br' }, 201),
      )

      await criarLoja({ nome: 'Loja Web', site: 'https://loja.com.br' })

      expect(fetchMock).toHaveBeenCalledWith('/lojas', {
        method: 'POST',
        body: JSON.stringify({ nome: 'Loja Web', site: 'https://loja.com.br' }),
        headers: { 'Content-Type': 'application/json' },
      })
    })

    it('remove loja com DELETE /lojas/{id}', async () => {
      fetchMock.mockResolvedValueOnce(new Response(null, { status: 204 }))

      await removerLoja(3)

      expect(fetchMock).toHaveBeenCalledWith('/lojas/3', {
        method: 'DELETE',
        headers: { 'Content-Type': 'application/json' },
      })
    })

    it('chama os endpoints corretos de ofertas, comparação e histórico', async () => {
      fetchMock
        .mockResolvedValueOnce(respostaJson({ id: 1 }, 201))
        .mockResolvedValueOnce(new Response(null, { status: 204 }))
        .mockResolvedValueOnce(respostaJson([]))
        .mockResolvedValueOnce(respostaJson([]))

      await registrarOferta({ produtoId: 1, lojaId: 2, preco: 99.9 })
      await removerOferta(7)
      await compararPrecos(1)
      await historicoDePrecos(1)

      expect(fetchMock).toHaveBeenNthCalledWith(1, '/ofertas', {
        method: 'POST',
        body: JSON.stringify({ produtoId: 1, lojaId: 2, preco: 99.9 }),
        headers: { 'Content-Type': 'application/json' },
      })
      expect(fetchMock).toHaveBeenNthCalledWith(2, '/ofertas/7', {
        method: 'DELETE',
        headers: { 'Content-Type': 'application/json' },
      })
      expect(fetchMock).toHaveBeenNthCalledWith(3, '/produtos/1/precos', expect.any(Object))
      expect(fetchMock).toHaveBeenNthCalledWith(4, '/produtos/1/ofertas', expect.any(Object))
    })
  })

  describe('tratamento de erros (ErroApi)', () => {
    it('lança ErroApi com detail e mapa de erros do Problem Details', async () => {
      fetchMock.mockResolvedValueOnce(
        respostaJson(
          {
            detail: 'Dados inválidos.',
            erros: { nome: 'é obrigatório' },
          },
          400,
        ),
      )

      const promessa = criarProduto({ nome: '', descricao: '', categoria: '' })

      await expect(promessa).rejects.toBeInstanceOf(ErroApi)
      await expect(promessa).rejects.toMatchObject({
        status: 400,
        message: 'Dados inválidos.',
        erros: { nome: 'é obrigatório' },
      })
    })

    it('usa mensagem genérica quando a resposta de erro não é JSON válido', async () => {
      fetchMock.mockResolvedValueOnce(new Response('Bad Gateway', { status: 502 }))

      await expect(listarProdutos()).rejects.toMatchObject({
        status: 502,
        message: 'Erro 502 ao falar com o servidor.',
        erros: {},
      })
    })
  })

  describe('sessão (v0.3)', () => {
    const usuario = { id: 1, nome: 'Victor', email: 'victor@email.com' }

    it('guarda a sessão no login e passa a enviar o token no cabeçalho Authorization', async () => {
      fetchMock.mockResolvedValueOnce(
        respostaJson({ token: 'abc.def.ghi', tipo: 'Bearer', expiraEmSegundos: 7200, usuario }),
      )

      const sessao = await entrar('victor@email.com', 'senhaSegura123')

      expect(sessao).toEqual({ token: 'abc.def.ghi', usuario })
      expect(lerSessao()).toEqual({ token: 'abc.def.ghi', usuario })
      expect(fetchMock).toHaveBeenCalledWith('/auth/login', {
        method: 'POST',
        body: JSON.stringify({ email: 'victor@email.com', senha: 'senhaSegura123' }),
        headers: { 'Content-Type': 'application/json' },
      })

      // Depois do login, toda requisição leva o token.
      fetchMock.mockResolvedValueOnce(respostaJson({ id: 5, nome: 'Kabum', site: null }, 201))
      await criarLoja({ nome: 'Kabum', site: '' })

      expect(fetchMock).toHaveBeenLastCalledWith(
        '/lojas',
        expect.objectContaining({
          headers: { 'Content-Type': 'application/json', Authorization: 'Bearer abc.def.ghi' },
        }),
      )
    })

    it('401 com token enviado apaga a sessão e dispara o evento de sessão expirada', async () => {
      localStorage.setItem('busca-facil:sessao', JSON.stringify({ token: 'vencido', usuario }))
      const ouvinte = vi.fn()
      window.addEventListener(EVENTO_SESSAO_EXPIRADA, ouvinte)
      fetchMock.mockResolvedValueOnce(
        respostaJson({ detail: 'Token inválido ou expirado. Entre novamente.' }, 401),
      )

      await expect(criarLoja({ nome: 'Kabum', site: '' })).rejects.toMatchObject({
        status: 401,
        message: 'Token inválido ou expirado. Entre novamente.',
      })
      expect(lerSessao()).toBeNull()
      expect(ouvinte).toHaveBeenCalledTimes(1)

      window.removeEventListener(EVENTO_SESSAO_EXPIRADA, ouvinte)
    })
  })

  describe('formatação', () => {
    it('formata valores numéricos como moeda brasileira (BRL)', () => {
      expect(formatarPreco(4299.9)).toMatch(/^R\$\s*4\.299,90$/)
      expect(formatarPreco(0)).toMatch(/^R\$\s*0,00$/)
    })

    it('formata data ISO no padrão brasileiro curto', () => {
      const formatado = formatarData('2026-11-20T10:30:00')
      expect(formatado).toMatch(/20\/11\/2026/)
      expect(formatado).toMatch(/10:30/)
    })
  })
})
