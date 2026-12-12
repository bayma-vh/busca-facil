import { NavLink, Outlet } from 'react-router'
import { ehEmpresa, type Sessao } from '../api'

type Props = {
  sessao: Sessao | null
  aoSair: () => void
}

// Moldura comum a todas as páginas: título, menu de navegação e área da página atual.
export default function Layout({ sessao, aoSair }: Props) {
  return (
    <main>
      <header>
        <h1>Busca Fácil</h1>
        <p>Pesquise produtos, compare preços entre lojas e acompanhe o histórico.</p>

        {/* NavLink é um <Link> que ganha a classe "active" quando o endereço é o dele.
            O CSS usa essa classe para destacar a página atual no menu.
            "end" faz o "/" só ficar ativo no endereço exato (senão casaria com tudo). */}
        <nav className="menu" aria-label="Menu principal">
          <NavLink to="/" end>Produtos</NavLink>
          {/* O link de lojas só aparece para quem pode usar a página. */}
          {ehEmpresa(sessao) && <NavLink to="/gerenciar-lojas">Lojas</NavLink>}
          <span className="espaco" />
          {sessao ? (
            <>
              <span>
                Olá, <strong>{sessao.usuario.nome}</strong>{' '}
                <span className="etiqueta">{ehEmpresa(sessao) ? 'empresa' : 'cliente'}</span>
              </span>
              <button type="button" className="secundario pequeno" onClick={aoSair}>Sair</button>
            </>
          ) : (
            <>
              <NavLink to="/entrar">Entrar</NavLink>
              <NavLink to="/cadastro">Criar conta</NavLink>
            </>
          )}
        </nav>
      </header>

      {/* Outlet: aqui o React Router desenha a página da rota atual. */}
      <Outlet />
    </main>
  )
}
