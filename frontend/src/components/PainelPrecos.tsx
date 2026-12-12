import { useEffect, useState, type FormEvent } from 'react'
import {
  compararPrecos,
  ErroApi,
  formatarData,
  formatarPreco,
  historicoDePrecos,
  registrarOferta,
  removerOferta,
  type Loja,
  type Oferta,
  type Produto,
} from '../api'

type Props = {
  produto: Produto
  lojas: Loja[]
  podeEditar: boolean // só contas EMPRESA registram e removem preços
  aoFechar: () => void
}

// Painel de preços de UM produto: comparação entre lojas, registro de preço e histórico.
// O App passa key={produto.id}: ao trocar de produto, o painel é recriado do zero.
export default function PainelPrecos({ produto, lojas, podeEditar, aoFechar }: Props) {
  const [comparacao, setComparacao] = useState<Oferta[]>([])
  const [historico, setHistorico] = useState<Oferta[]>([])
  const [lojaId, setLojaId] = useState('')
  const [preco, setPreco] = useState('')
  const [erro, setErro] = useState<string | null>(null)

  // Busca as duas listas ao mesmo tempo. Promise.all espera as duas terminarem.
  async function carregar() {
    const [precos, coletas] = await Promise.all([
      compararPrecos(produto.id),
      historicoDePrecos(produto.id),
    ])
    setComparacao(precos)
    setHistorico(coletas)
  }

  // Roda quando o painel aparece. [produto.id] = roda de novo se o produto mudar.
  useEffect(() => {
    Promise.all([compararPrecos(produto.id), historicoDePrecos(produto.id)])
      .then(([precos, coletas]) => {
        setComparacao(precos)
        setHistorico(coletas)
      })
      .catch(() => setErro('Não foi possível carregar os preços.'))
  }, [produto.id])

  async function registrar(evento: FormEvent) {
    evento.preventDefault()
    setErro(null)
    try {
      // O input guarda texto; Number("4299.90") vira o número 4299.9.
      // replace troca vírgula por ponto, para aceitar "4299,90" digitado no padrão brasileiro.
      await registrarOferta({
        produtoId: produto.id,
        lojaId: Number(lojaId),
        preco: Number(preco.replace(',', '.')),
      })
      setPreco('')
      await carregar()
    } catch (e) {
      if (e instanceof ErroApi) {
        // Mostra o primeiro erro de campo, se houver; senão, a mensagem geral.
        setErro(Object.values(e.erros)[0] ?? e.message)
      } else {
        setErro('Não foi possível registrar o preço.')
      }
    }
  }

  async function remover(oferta: Oferta) {
    if (!confirm(`Remover o preço de ${formatarPreco(oferta.preco)} da ${oferta.lojaNome}?`)) return
    try {
      await removerOferta(oferta.id)
      await carregar()
    } catch {
      setErro('Não foi possível remover o preço.')
    }
  }

  return (
    <section className="painel">
      <div className="painel-topo">
        <h2>Preços de {produto.nome}</h2>
        <button type="button" className="secundario" onClick={aoFechar}>
          Fechar
        </button>
      </div>

      <h3>Comparação (preço atual de cada loja)</h3>
      {comparacao.length === 0 ? (
        <p className="vazio">Nenhum preço registrado ainda.</p>
      ) : (
        <table>
          <thead>
            <tr>
              <th>Loja</th>
              <th>Preço</th>
              <th>Coletado em</th>
            </tr>
          </thead>
          <tbody>
            {comparacao.map((oferta, posicao) => (
              <tr key={oferta.id} className={posicao === 0 ? 'menor-preco' : undefined}>
                <td>
                  {oferta.lojaSite ? (
                    <a href={oferta.lojaSite} target="_blank" rel="noreferrer">
                      {oferta.lojaNome}
                    </a>
                  ) : (
                    oferta.lojaNome
                  )}
                  {posicao === 0 && <span className="etiqueta">menor preço</span>}
                </td>
                <td>{formatarPreco(oferta.preco)}</td>
                <td>{formatarData(oferta.dataColeta)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      {/* O bloco de registro inteiro só existe para contas EMPRESA.
          <> </> é um "fragmento": agrupa elementos sem criar uma tag a mais no HTML. */}
      {podeEditar && (
        <>
          <h3>Registrar preço</h3>
          {lojas.length === 0 ? (
            <p className="vazio">Cadastre uma loja na página Lojas para registrar preços.</p>
          ) : (
            <form className="linha" onSubmit={registrar}>
              <select value={lojaId} onChange={(e) => setLojaId(e.target.value)} required>
                <option value="">Escolha a loja</option>
                {lojas.map((loja) => (
                  <option key={loja.id} value={loja.id}>
                    {loja.nome}
                  </option>
                ))}
              </select>
              <input
                placeholder="Preço (ex.: 4299,90)"
                inputMode="decimal"
                value={preco}
                onChange={(e) => setPreco(e.target.value)}
                required
              />
              <button type="submit">Registrar</button>
            </form>
          )}
        </>
      )}

      {erro && <p className="erro">{erro}</p>}

      <h3>Histórico</h3>
      {historico.length === 0 ? (
        <p className="vazio">Sem histórico.</p>
      ) : (
        <ul className="historico">
          {historico.map((oferta) => (
            <li key={oferta.id}>
              <span>{formatarData(oferta.dataColeta)}</span>
              <span>{oferta.lojaNome}</span>
              <strong>{formatarPreco(oferta.preco)}</strong>
              {podeEditar && (
                <button type="button" className="perigo pequeno" onClick={() => remover(oferta)}>
                  Remover
                </button>
              )}
            </li>
          ))}
        </ul>
      )}
    </section>
  )
}
