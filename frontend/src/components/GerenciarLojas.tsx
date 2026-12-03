import { useState, type FormEvent } from 'react'
import { criarLoja, ErroApi, removerLoja, type Loja } from '../api'

type Props = {
  lojas: Loja[]
  aoMudar: () => Promise<void> // o App recarrega a lista de lojas
}

// Lista as lojas, cadastra novas e remove as que não têm preços.
export default function GerenciarLojas({ lojas, aoMudar }: Props) {
  const [nome, setNome] = useState('')
  const [site, setSite] = useState('')
  const [erro, setErro] = useState<string | null>(null)

  async function cadastrar(evento: FormEvent) {
    evento.preventDefault()
    setErro(null)
    try {
      await criarLoja({ nome, site })
      setNome('')
      setSite('')
      await aoMudar()
    } catch (e) {
      // 409 (nome repetido) e 400 (site inválido) chegam aqui como ErroApi.
      setErro(e instanceof ErroApi ? (Object.values(e.erros)[0] ?? e.message) : 'Erro ao cadastrar.')
    }
  }

  async function remover(loja: Loja) {
    if (!confirm(`Remover a loja "${loja.nome}"?`)) return
    setErro(null)
    try {
      await removerLoja(loja.id)
      await aoMudar()
    } catch (e) {
      // 409: a loja tem preços registrados
      setErro(e instanceof ErroApi ? e.message : 'Erro ao remover.')
    }
  }

  return (
    <section className="formulario">
      <h2>Lojas</h2>
      {lojas.length === 0 ? (
        <p className="vazio">Nenhuma loja cadastrada.</p>
      ) : (
        <ul className="historico">
          {lojas.map((loja) => (
            <li key={loja.id}>
              <strong>{loja.nome}</strong>
              <span>{loja.site ?? 'sem site'}</span>
              <button type="button" className="perigo pequeno" onClick={() => remover(loja)}>
                Remover
              </button>
            </li>
          ))}
        </ul>
      )}

      <form className="linha" onSubmit={cadastrar}>
        <input placeholder="Nome da loja" value={nome} onChange={(e) => setNome(e.target.value)} />
        <input placeholder="https://site-da-loja.com.br" value={site} onChange={(e) => setSite(e.target.value)} />
        <button type="submit">Cadastrar loja</button>
      </form>
      {erro && <p className="erro">{erro}</p>}
    </section>
  )
}
