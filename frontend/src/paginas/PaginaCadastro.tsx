import { useState, type ChangeEvent, type FormEvent } from 'react'
import { Link, Navigate, useNavigate } from 'react-router'
import { cadastrar, ErroApi, type Perfil, type Sessao } from '../api'

type Props = {
  sessao: Sessao | null
  aoEntrar: (sessao: Sessao) => void
}

type Campos = { nome: string; email: string; senha: string; confirmacao: string; perfil: Perfil }
const VAZIO: Campos = { nome: '', email: '', senha: '', confirmacao: '', perfil: 'CLIENTE' }

// Página de cadastro de usuário (endereço /cadastro). Usa POST /auth/cadastro e já entra na conta.
export default function PaginaCadastro({ sessao, aoEntrar }: Props) {
  const [campos, setCampos] = useState<Campos>(VAZIO)
  // Erros por campo: { senha: 'deve ter entre 8 e 72 caracteres' }. Vêm do backend (mapa "erros"
  // do TratadorDeErros) ou da checagem local da confirmação de senha.
  const [errosDosCampos, setErrosDosCampos] = useState<Record<string, string>>({})
  const [erro, setErro] = useState<string | null>(null)
  const [enviando, setEnviando] = useState(false)
  const navegar = useNavigate()

  if (sessao) return <Navigate to="/" replace />

  // Uma só função de onChange para todos os campos (inclusive os rádios do tipo de conta):
  // o "name" do input diz qual campo mudou.
  function mudar(evento: ChangeEvent<HTMLInputElement>) {
    setCampos({ ...campos, [evento.target.name]: evento.target.value })
  }

  async function enviar(evento: FormEvent) {
    evento.preventDefault()
    setErro(null)
    setErrosDosCampos({})

    // Checagem que só o front consegue fazer: o backend nem recebe a confirmação.
    if (campos.senha !== campos.confirmacao) {
      setErrosDosCampos({ confirmacao: 'as senhas não conferem' })
      return
    }

    setEnviando(true)
    try {
      const nova = await cadastrar(campos.nome, campos.email, campos.senha, campos.perfil)
      aoEntrar(nova)
      navegar('/', { replace: true })
    } catch (e) {
      if (e instanceof ErroApi && Object.keys(e.erros).length > 0) {
        setErrosDosCampos(e.erros) // 400: um texto embaixo de cada campo inválido
      } else {
        // 409 (e-mail já cadastrado) ou falha de rede
        setErro(e instanceof ErroApi ? e.message : 'Erro ao falar com o servidor.')
      }
      setEnviando(false)
    }
  }

  return (
    <section className="formulario pagina-estreita">
      <h2>Criar conta</h2>
      <form className="campos" onSubmit={enviar} aria-label="Criar conta" noValidate>
        <label>
          Nome
          <input name="nome" autoComplete="name" value={campos.nome} onChange={mudar} />
          {errosDosCampos.nome && <span className="erro">Nome {errosDosCampos.nome}</span>}
        </label>
        {/* fieldset + legend agrupam os rádios sob um título (leitores de tela anunciam "Tipo de conta").
            Rádios com o mesmo "name" formam um grupo: marcar um desmarca o outro. */}
        <fieldset className="tipo-de-conta">
          <legend>Tipo de conta</legend>
          <label>
            <input type="radio" name="perfil" value="CLIENTE" checked={campos.perfil === 'CLIENTE'} onChange={mudar} />
            Cliente (consulta e compara preços)
          </label>
          <label>
            <input type="radio" name="perfil" value="EMPRESA" checked={campos.perfil === 'EMPRESA'} onChange={mudar} />
            Empresa (cadastra produtos, lojas e preços)
          </label>
        </fieldset>
        <label>
          E-mail
          <input name="email" type="email" autoComplete="email" value={campos.email} onChange={mudar} />
          {errosDosCampos.email && <span className="erro">E-mail {errosDosCampos.email}</span>}
        </label>
        <label>
          Senha (mínimo de 8 caracteres)
          <input name="senha" type="password" autoComplete="new-password" value={campos.senha} onChange={mudar} />
          {errosDosCampos.senha && <span className="erro">Senha {errosDosCampos.senha}</span>}
        </label>
        <label>
          Confirme a senha
          <input name="confirmacao" type="password" autoComplete="new-password" value={campos.confirmacao}
            onChange={mudar} />
          {errosDosCampos.confirmacao && <span className="erro">Confirmação: {errosDosCampos.confirmacao}</span>}
        </label>
        {erro && <p className="erro">{erro}</p>}
        <button type="submit" disabled={enviando}>{enviando ? 'Criando...' : 'Criar conta'}</button>
      </form>
      <p className="dica">Já tem conta? <Link to="/entrar">Entre</Link>.</p>
    </section>
  )
}
