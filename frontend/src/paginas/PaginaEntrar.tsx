import { useState, type FormEvent } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router'
import { entrar, ErroApi, type Sessao } from '../api'

type Props = {
  sessao: Sessao | null
  aoEntrar: (sessao: Sessao) => void // o App guarda quem está logado
}

// O que pode chegar no "state" da navegação: de onde a pessoa veio (RotaProtegida)
// e um aviso (sessão expirada, mandado pelo App).
type EstadoDaNavegacao = { de?: string; aviso?: string } | null

// Página de login (endereço /entrar).
export default function PaginaEntrar({ sessao, aoEntrar }: Props) {
  const [email, setEmail] = useState('')
  const [senha, setSenha] = useState('')
  const [erro, setErro] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)
  const navegar = useNavigate()
  const estado = useLocation().state as EstadoDaNavegacao

  // Já está logado? Não faz sentido mostrar o login: vai para a página inicial.
  if (sessao) return <Navigate to="/" replace />

  async function enviar(evento: FormEvent) {
    evento.preventDefault() // impede o navegador de recarregar a página ao enviar o form
    setErro(null)
    setEnviando(true)
    try {
      const nova = await entrar(email, senha)
      aoEntrar(nova)
      // Volta para a página que pediu login (se houver) ou para a inicial.
      navegar(estado?.de ?? '/', { replace: true })
    } catch (e) {
      // 401 (e-mail ou senha errados) e 400 (campo vazio) chegam como ErroApi.
      setErro(e instanceof ErroApi ? (Object.values(e.erros)[0] ?? e.message) : 'Erro ao falar com o servidor.')
      setEnviando(false)
    }
  }

  return (
    <section className="formulario pagina-estreita">
      <h2>Entrar</h2>
      {estado?.aviso && <p className="aviso">{estado.aviso}</p>}
      {estado?.de && !estado.aviso && <p className="aviso">Entre para acessar essa página.</p>}

      <form className="campos" onSubmit={enviar} aria-label="Entrar">
        <label>
          E-mail
          {/* type="email": o navegador confere o formato. autoComplete ajuda o gerenciador de senhas. */}
          <input type="email" autoComplete="username" value={email} onChange={(e) => setEmail(e.target.value)} />
        </label>
        <label>
          Senha
          <input type="password" autoComplete="current-password" value={senha}
            onChange={(e) => setSenha(e.target.value)} />
        </label>
        {erro && <p className="erro">{erro}</p>}
        <button type="submit" disabled={enviando}>{enviando ? 'Entrando...' : 'Entrar'}</button>
      </form>

      {/* Link troca de página SEM recarregar o site (diferente de <a href>, que recarrega tudo). */}
      <p className="dica">Ainda não tem conta? <Link to="/cadastro">Crie a sua</Link>.</p>
    </section>
  )
}
