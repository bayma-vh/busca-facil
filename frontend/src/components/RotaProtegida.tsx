import type { ReactNode } from 'react'
import { Navigate, useLocation } from 'react-router'
import { ehEmpresa, type Sessao } from '../api'

type Props = {
  sessao: Sessao | null
  exigirEmpresa?: boolean // true = além de logado, precisa ser conta EMPRESA
  children: ReactNode // a página que só aparece para quem está logado
}

// "Porteiro" de páginas: sem login, manda para /entrar e lembra de onde a pessoa veio,
// para voltar a ela depois do login. Isso só melhora a experiência: quem protege os dados
// de verdade é o backend, que recusa escritas sem token (401).
export default function RotaProtegida({ sessao, exigirEmpresa = false, children }: Props) {
  const local = useLocation() // o endereço atual (ex.: { pathname: '/gerenciar-lojas' })
  if (!sessao) {
    // replace: troca a entrada do histórico em vez de criar outra, assim o botão "Voltar"
    // do navegador não devolve a pessoa para a página protegida (que a mandaria de novo para cá).
    return <Navigate to="/entrar" replace state={{ de: local.pathname }} />
  }
  // Logado, mas com conta CLIENTE: não adianta mandar para o login. Explica o motivo.
  // (É o equivalente, na tela, ao 403 que o backend devolveria.)
  if (exigirEmpresa && !ehEmpresa(sessao)) {
    return (
      <section className="pagina-estreita">
        <h2>Acesso só para empresas</h2>
        <p className="aviso">Esta página é só para contas de empresa. Sua conta é de cliente: você pode consultar produtos e preços.</p>
      </section>
    )
  }
  return children
}
