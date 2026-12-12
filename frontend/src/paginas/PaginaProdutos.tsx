import { useEffect, useState } from 'react'
import { Link } from 'react-router'
import {
  atualizarProduto,
  criarProduto,
  ErroApi,
  listarProdutos,
  removerProduto,
  type DadosProduto,
  type Loja,
  type Produto,
} from '../api'
import BarraDeBusca from '../components/BarraDeBusca'
import CartaoProduto from '../components/CartaoProduto'
import FormularioProduto from '../components/FormularioProduto'
import PainelPrecos from '../components/PainelPrecos'

const MENSAGEM_SEM_BACKEND =
  'Não foi possível carregar os produtos. O backend está rodando na porta 8080?'

type Props = {
  lojas: Loja[] // o painel de preços precisa da lista de lojas (que mora no App)
  logado: boolean
  podeEditar: boolean // conta EMPRESA: mostra formulário e botões de edição
}

// Página inicial (endereço /): busca, lista, cadastro e edição de produtos, e o painel de preços.
// É o conteúdo que antes ficava direto no App.
export default function PaginaProdutos({ lojas, logado, podeEditar }: Props) {
  const [produtos, setProdutos] = useState<Produto[]>([])
  const [termo, setTermo] = useState('')
  const [carregando, setCarregando] = useState(true)
  const [erro, setErro] = useState<string | null>(null)
  const [emEdicao, setEmEdicao] = useState<Produto | null>(null)
  const [comPrecosAbertos, setComPrecosAbertos] = useState<Produto | null>(null)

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

  // Executa quando a página abre: carrega todos os produtos.
  useEffect(() => {
    listarProdutos()
      .then(setProdutos)
      .catch(() => setErro(MENSAGEM_SEM_BACKEND))
      .finally(() => setCarregando(false))
  }, [])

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
    <>
      {!logado && (
        <p className="dica">
          A consulta é livre. Para cadastrar, alterar e remover dados, <Link to="/entrar">entre</Link> com uma
          conta de empresa ou <Link to="/cadastro">crie uma</Link>.
        </p>
      )}
      {logado && !podeEditar && (
        <p className="dica">Sua conta é de cliente: você pode consultar produtos e comparar preços.</p>
      )}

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
                // undefined = o cartão não mostra o botão (ver CartaoProduto)
                aoEditar={podeEditar ? setEmEdicao : undefined}
                aoRemover={podeEditar ? remover : undefined}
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
          podeEditar={podeEditar}
          aoFechar={() => setComPrecosAbertos(null)}
        />
      )}

      {podeEditar && (
        <FormularioProduto
          key={emEdicao?.id ?? 'novo'}
          produtoEmEdicao={emEdicao}
          aoSalvar={salvar}
          aoCancelar={() => setEmEdicao(null)}
        />
      )}
    </>
  )
}
