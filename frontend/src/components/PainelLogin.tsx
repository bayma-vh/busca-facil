import { useState, type FormEvent } from 'react'
import { cadastrar, entrar, ErroApi, type Sessao } from '../api'

type Props = {
  aoEntrar: (sessao: Sessao) => void // o App guarda quem está logado
}

// Formulário de login com a opção de criar conta.
// "modo" decide qual das duas versões do formulário aparece.
export default function PainelLogin({ aoEntrar }: Props) {
  const [modo, setModo] = useState<'entrar' | 'cadastrar'>('entrar')
  const [nome, setNome] = useState('')
  const [email, setEmail] = useState('')
  const [senha, setSenha] = useState('')
  const [erro, setErro] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setErro(null)
    setEnviando(true)
    try {
      const sessao = modo === 'entrar' ? await entrar(email, senha) : await cadastrar(nome, email, senha)
      setSenha('') // não deixa a senha parada na memória do formulário
      aoEntrar(sessao)
    } catch (e) {
      // 401 (senha errada), 409 (e-mail já cadastrado) e 400 (campo inválido) chegam como ErroApi.
      setErro(e instanceof ErroApi ? (Object.values(e.erros)[0] ?? e.message) : 'Erro ao falar com o servidor.')
    } finally {
      setEnviando(false)
    }
  }

  function alternarModo() {
    setModo(modo === 'entrar' ? 'cadastrar' : 'entrar')
    setErro(null)
  }

  return (
    <form className="login" onSubmit={enviar} aria-label={modo === 'entrar' ? 'Entrar' : 'Criar conta'}>
      {modo === 'cadastrar' && (
        <input placeholder="Seu nome" value={nome} onChange={(e) => setNome(e.target.value)} />
      )}
      {/* type="email" e type="password": o navegador valida o formato e esconde a senha. */}
      <input type="email" placeholder="E-mail" autoComplete="username"
        value={email} onChange={(e) => setEmail(e.target.value)} />
      <input type="password" placeholder="Senha" autoComplete={modo === 'entrar' ? 'current-password' : 'new-password'}
        value={senha} onChange={(e) => setSenha(e.target.value)} />
      <button type="submit" disabled={enviando}>{modo === 'entrar' ? 'Entrar' : 'Criar conta'}</button>
      <button type="button" className="secundario" onClick={alternarModo}>
        {modo === 'entrar' ? 'Criar conta' : 'Já tenho conta'}
      </button>
      {erro && <p className="erro">{erro}</p>}
    </form>
  )
}
