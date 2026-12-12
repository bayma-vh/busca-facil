import { useEffect, useState } from 'react'
import { Route, Routes, useNavigate } from 'react-router'
import { ehEmpresa, EVENTO_SESSAO_EXPIRADA, lerSessao, listarLojas, sair, type Loja, type Sessao } from './api'
import Layout from './components/Layout'
import RotaProtegida from './components/RotaProtegida'
import PaginaCadastro from './paginas/PaginaCadastro'
import PaginaEntrar from './paginas/PaginaEntrar'
import PaginaLojas from './paginas/PaginaLojas'
import PaginaNaoEncontrada from './paginas/PaginaNaoEncontrada'
import PaginaProdutos from './paginas/PaginaProdutos'

// Componente principal: guarda o estado que várias páginas usam (sessão e lojas)
// e diz qual página aparece em cada endereço (as rotas).
export default function App() {
  // Quem está logado. Começa com o que estiver salvo no navegador (login de antes).
  const [sessao, setSessao] = useState<Sessao | null>(lerSessao)
  // A lista de lojas é usada em duas páginas (preços dos produtos e gerenciar lojas),
  // por isso mora aqui, no "pai" das duas (estado elevado).
  const [lojas, setLojas] = useState<Loja[]>([])
  const [erroLojas, setErroLojas] = useState<string | null>(null)
  // useNavigate devolve uma função que troca de página pelo código (sem clique em link).
  const navegar = useNavigate()

  useEffect(() => {
    listarLojas()
      .then(setLojas)
      .catch(() => setErroLojas('Não foi possível carregar as lojas. O backend está rodando na porta 8080?'))
  }, [])

  // Quando o api.ts avisa que o token expirou, limpa a sessão e leva para a página de login.
  // "state" é um pacote de dados que viaja junto com a navegação (não aparece na URL).
  useEffect(() => {
    const expirou = () => {
      setSessao(null)
      navegar('/entrar', { state: { aviso: 'Sua sessão expirou. Entre novamente para continuar.' } })
    }
    window.addEventListener(EVENTO_SESSAO_EXPIRADA, expirou)
    return () => window.removeEventListener(EVENTO_SESSAO_EXPIRADA, expirou)
  }, [navegar])

  // Calculado a cada renderização a partir da sessão: não precisa de um useState próprio.
  const podeEditar = ehEmpresa(sessao)

  async function recarregarLojas() {
    setLojas(await listarLojas())
  }

  function encerrarSessao() {
    sair()
    setSessao(null)
    navegar('/')
  }

  return (
    <Routes>
      {/* Rota "pai" sem path: o Layout (cabeçalho + menu) envolve todas as páginas abaixo.
          Cada página aparece no lugar do <Outlet /> que está dentro do Layout. */}
      <Route element={<Layout sessao={sessao} aoSair={encerrarSessao} />}>
        {/* index = a rota do endereço "/" (a página inicial) */}
        <Route index element={<PaginaProdutos lojas={lojas} logado={sessao !== null} podeEditar={podeEditar} />} />
        <Route path="entrar" element={<PaginaEntrar sessao={sessao} aoEntrar={setSessao} />} />
        <Route path="cadastro" element={<PaginaCadastro sessao={sessao} aoEntrar={setSessao} />} />
        {/* Atenção: o endereço NÃO pode começar com /lojas, porque o proxy do Vite
            mandaria /lojas... para o backend (ver vite.config.ts). */}
        <Route
          path="gerenciar-lojas"
          element={
            <RotaProtegida sessao={sessao} exigirEmpresa>
              <PaginaLojas lojas={lojas} erro={erroLojas} aoMudar={recarregarLojas} />
            </RotaProtegida>
          }
        />
        {/* "*" = qualquer endereço que não casou com as rotas acima */}
        <Route path="*" element={<PaginaNaoEncontrada />} />
      </Route>
    </Routes>
  )
}
