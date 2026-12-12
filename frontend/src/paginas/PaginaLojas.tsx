import GerenciarLojas from '../components/GerenciarLojas'
import type { Loja } from '../api'

type Props = {
  lojas: Loja[]
  erro: string | null
  aoMudar: () => Promise<void>
}

// Página de cadastro e gerenciamento de lojas (endereço /gerenciar-lojas).
// Reaproveita o componente GerenciarLojas da v0.2: a página só dá a ele um endereço próprio.
export default function PaginaLojas({ lojas, erro, aoMudar }: Props) {
  return (
    <>
      <p className="dica">Cadastre as lojas onde os preços são coletados. Uma loja com preços registrados não pode ser removida.</p>
      {erro && <p className="erro">{erro}</p>}
      <GerenciarLojas lojas={lojas} aoMudar={aoMudar} />
    </>
  )
}
