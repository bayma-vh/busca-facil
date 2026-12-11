import { useEffect, useState } from 'react'
import {
  atualizarProduto,
  criarProduto,
  ErroApi,
  EVENTO_SESSAO_EXPIRADA,
  lerSessao,
  listarLojas,
  listarProdutos,
  removerProduto,
  sair,
  type DadosProduto,
  type Loja,
  type Produto,
  type Sessao,
} from './api'
import BarraDeBusca from './components/BarraDeBusca'
import CartaoProduto from './components/CartaoProduto'
import FormularioProduto from './components/FormularioProduto'
import GerenciarLojas from './components/GerenciarLojas'
import PainelLogin from './components/PainelLogin'
import PainelPrecos from './components/PainelPrecos'

const MENSAGEM_SEM_BACKEND =
  'Não foi possível carregar os produtos. O backend está rodando na porta 8080?'

// Componente principal: guarda o estado da tela e coordena os componentes filhos.
export default function App() {
  const [produtos, setProdutos] = useState<Produto[]>([])
  const [termo, setTermo] = useState('')
  const [carregando, setCarregando] = useState(true)
  const [erro, setErro] = useState<string | null>(null)
  const [emEdicao, setEmEdicao] = useState<Produto | null>(null)
  const [lojas, setLojas] = useState<Loja[]>([])
  const [comPrecosAbertos, setComPrecosAbertos] = useState<Produto | null>(null)
  // v0.3: quem está logado. Começa com o que estiver salvo no navegador (login de antes).
  const [sessao, setSessao] = useState<Sessao | null>(lerSessao)

  async function carregar(nome: string) {
    setCarregando(true)
    setErro(null)
    try {
      setProdutos(await listarProdutos(nome))
    } catch {
      setErro(MENSAGEM_SEM_BACKEND)
    } finally {
      setCarregando(false)
    }
  }

  // Executa uma vez, quando a tela abre ([] = sem dependências): carrega produtos e lojas.
  // O "carregando" já começa como true, então aqui só esperamos a resposta.
  useEffect(() => {
    listarProdutos()
      .then(setProdutos)
      .catch(() => setErro(MENSAGEM_SEM_BACKEND))
      .finally(() => setCarregando(false))
    listarLojas()
      .then(setLojas)
      .catch(() => setErro(MENSAGEM_SEM_BACKEND))
  }, [])

  // v0.3: quando o api.ts avisa que o token expirou, volta a mostrar o formulário de login.
  // O "return" remove o ouvinte quando o App sai da tela (boa prática de efeitos com eventos).
  useEffect(() => {
    const expirou = () => {
      setSessao(null)
      setErro('Sua sessão expirou. Entre novamente para continuar.')
    }
    window.addEventListener(EVENTO_SESSAO_EXPIRADA, expirou)
    return () => window.removeEventListener(EVENTO_SESSAO_EXPIRADA, expirou)
  }, [])

  function encerrarSessao() {
    sair()
    setSessao(null)
  }

  async function carregarLojas() {
    setLojas(await listarLojas())
  }

  function buscar(novoTermo: string) {
    setTermo(novoTermo)
    carregar(novoTermo)
  }

  async function salvar(dados: DadosProduto) {
    if (emEdicao) {
      await atualizarProduto(emEdicao.id, dados)
      setEmEdicao(null)
    } else {
      await criarProduto(dados)
    }
    await carregar(termo) // recarrega a lista para mostrar a mudança
  }

  async function remover(produto: Produto) {
    if (!confirm(`Remover "${produto.nome}"?`)) return
    try {
      await removerProduto(produto.id)
      if (emEdicao?.id === produto.id) setEmEdicao(null)
      if (comPrecosAbertos?.id === produto.id) setComPrecosAbertos(null)
      await carregar(termo)
    } catch (e) {
      // 409 = o produto tem preços registrados; a mensagem vem do backend.
      setErro(e instanceof ErroApi ? e.message : `Não foi possível remover "${produto.nome}".`)
    }
  }

  return (
    <main>
      <header>
        <h1>Busca Fácil</h1>
        <p>Pesquise produtos, compare preços entre lojas e acompanhe o histórico.</p>
        {/* v0.3: logado, mostra o nome e o botão Sair; senão, o formulário de login. */}
        {sessao ? (
          <div className="sessao">
            <span>Olá, <strong>{sessao.usuario.nome}</strong></span>
            <button type="button" className="secundario pequeno" onClick={encerrarSessao}>Sair</button>
          </div>
        ) : (
          <>
            <p className="dica">Entre para cadastrar, alterar e remover dados. A consulta é livre.</p>
            <PainelLogin aoEntrar={(nova) => { setSessao(nova); setErro(null) }} />
          </>
        )}
      </header>

      <BarraDeBusca aoBuscar={buscar} />

      {erro && <p className="erro">{erro}</p>}

      <section>
        <h2>{termo ? `Resultados para "${termo}"` : 'Todos os produtos'}</h2>
        {carregando ? (
          <p>Carregando...</p>
        ) : produtos.length === 0 ? (
          <p className="vazio">Nenhum produto encontrado.</p>
        ) : (
          <ul className="lista">
            {produtos.map((p) => (
              <CartaoProduto
                key={p.id}
                produto={p}
                selecionado={comPrecosAbertos?.id === p.id}
                aoVerPrecos={setComPrecosAbertos}
                aoEditar={setEmEdicao}
                aoRemover={remover}
              />
            ))}
          </ul>
        )}
      </section>

      {comPrecosAbertos && (
        <PainelPrecos
          key={comPrecosAbertos.id}
          produto={comPrecosAbertos}
          lojas={lojas}
          aoFechar={() => setComPrecosAbertos(null)}
        />
      )}

      <FormularioProduto
        key={emEdicao?.id ?? 'novo'}
        produtoEmEdicao={emEdicao}
        aoSalvar={salvar}
        aoCancelar={() => setEmEdicao(null)}
      />

      <GerenciarLojas lojas={lojas} aoMudar={carregarLojas} />
    </main>
  )
}
