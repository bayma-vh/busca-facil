import type { ReactNode } from 'react'
import { Navigate, useLocation } from 'react-router'
import type { Sessao } from '../api'

type Props = {
  sessao: Sessao | null
  children: ReactNode // a página que só aparece para quem está logado
}

// "Porteiro" de páginas: sem login, manda para /entrar e lembra de onde a pessoa veio,
// para voltar a ela depois do login. Isso só melhora a experiência: quem protege os dados
// de verdade é o backend, que recusa escritas sem token (401).
export default function RotaProtegida({ sessao, children }: Props) {
  const local = useLocation() // o endereço atual (ex.: { pathname: '/gerenciar-lojas' })
  if (!sessao) {
    // replace: troca a entrada do histórico em vez de criar outra, assim o botão "Voltar"
    // do navegador não devolve a pessoa para a página protegida (que a mandaria de novo para cá).
    return <Navigate to="/entrar" replace state={{ de: local.pathname }} />
  }
  return children
}
