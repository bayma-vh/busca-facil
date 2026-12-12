import { Link } from 'react-router'

// Aparece em qualquer endereço que não existe (rota "*").
export default function PaginaNaoEncontrada() {
  return (
    <section className="painel">
      <h2>Página não encontrada</h2>
      <p>O endereço digitado não existe. <Link to="/">Voltar para os produtos</Link>.</p>
    </section>
  )
}
