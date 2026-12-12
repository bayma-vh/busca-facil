// Tudo que conversa com o backend fica neste arquivo.
// Os componentes só chamam estas funções e não precisam saber de URLs nem de HTTP.

// Formato do JSON que o backend DEVOLVE (igual ao ProdutoResponse do Java).
export type Produto = {
  id: number
  nome: string
  descricao: string | null
  categoria: string | null
}

// Formato do JSON que o backend RECEBE (igual ao ProdutoRequest do Java).
// Não tem id: quem gera o id é o banco.
export type DadosProduto = {
  nome: string
  descricao: string
  categoria: string
}

// Erro da API no formato Problem Details (RFC 9457), como o TratadorDeErros devolve.
export class ErroApi extends Error {
  status: number
  erros: Record<string, string>

  constructor(status: number, mensagem: string, erros: Record<string, string> = {}) {
    super(mensagem)
    this.status = status
    this.erros = erros
  }
}

// ---------- v0.3: sessão (token de login) ----------

// Igual ao enum Perfil do Java. Um "union type" do TypeScript: só aceita um destes dois textos.
export type Perfil = 'CLIENTE' | 'EMPRESA'

// Igual ao UsuarioResponse do Java.
export type Usuario = {
  id: number
  nome: string
  email: string
  perfil: Perfil
}

// O que guardamos depois do login: o token JWT e quem está logado.
export type Sessao = {
  token: string
  usuario: Usuario
}

// localStorage = um "armazenamento chave-valor" do navegador que sobrevive a recarregar a página.
// Guardamos a sessão como texto JSON nesta chave.
const CHAVE_SESSAO = 'busca-facil:sessao'

// Nome do evento que avisa o App que o token expirou (ver requisitar).
export const EVENTO_SESSAO_EXPIRADA = 'busca-facil:sessao-expirada'

export function lerSessao(): Sessao | null {
  const texto = localStorage.getItem(CHAVE_SESSAO)
  if (!texto) return null
  try {
    return JSON.parse(texto) as Sessao
  } catch {
    return null // conteúdo estragado: trata como "não logado"
  }
}

function salvarSessao(sessao: Sessao) {
  localStorage.setItem(CHAVE_SESSAO, JSON.stringify(sessao))
}

export function sair() {
  localStorage.removeItem(CHAVE_SESSAO)
}

// Só contas EMPRESA podem cadastrar, alterar e remover (regra do backend, SegurancaConfig).
// O front usa isto apenas para ESCONDER botões que dariam 403; quem protege é o backend.
// Uma sessão salva antes desta mudança não tem "perfil": cai no false e a pessoa entra de novo.
export function ehEmpresa(sessao: Sessao | null): boolean {
  return sessao?.usuario.perfil === 'EMPRESA'
}

// Função central: faz a requisição e transforma respostas de erro em ErroApi.
async function requisitar<T>(url: string, opcoes: RequestInit = {}): Promise<T> {
  // Se houver alguém logado, manda o token em TODA requisição, no cabeçalho
  //   Authorization: Bearer <token>
  // O backend só exige o token nas escritas, mas enviar sempre é mais simples e não atrapalha.
  const sessao = lerSessao()
  const autorizacao: Record<string, string> = sessao ? { Authorization: `Bearer ${sessao.token}` } : {}

  const resposta = await fetch(url, {
    ...opcoes,
    headers: { 'Content-Type': 'application/json', ...autorizacao, ...opcoes.headers },
  })

  // 401 com token enviado = o token venceu (2 h) ou é inválido. Apagamos a sessão e avisamos o App,
  // que volta a mostrar o formulário de login.
  if (resposta.status === 401 && sessao) {
    sair()
    window.dispatchEvent(new Event(EVENTO_SESSAO_EXPIRADA))
  }

  if (!resposta.ok) {
    // Tenta ler o corpo do erro; se não for JSON (ex.: backend fora do ar), usa uma mensagem genérica.
    const problema = await resposta.json().catch(() => null)
    throw new ErroApi(
      resposta.status,
      problema?.detail ?? `Erro ${resposta.status} ao falar com o servidor.`,
      problema?.erros ?? {},
    )
  }

  // 204 No Content (remoção) não tem corpo para ler.
  if (resposta.status === 204) return undefined as T
  return resposta.json()
}

// POST /auth/login: confere e-mail e senha; se der certo, guarda a sessão.
export async function entrar(email: string, senha: string): Promise<Sessao> {
  const resposta = await requisitar<{ token: string; usuario: Usuario }>('/auth/login', {
    method: 'POST',
    body: JSON.stringify({ email, senha }),
  })
  const sessao = { token: resposta.token, usuario: resposta.usuario }
  salvarSessao(sessao)
  return sessao
}

// POST /auth/cadastro e, em seguida, login automático com a mesma senha.
export async function cadastrar(nome: string, email: string, senha: string, perfil: Perfil): Promise<Sessao> {
  await requisitar<Usuario>('/auth/cadastro', {
    method: 'POST',
    body: JSON.stringify({ nome, email, senha, perfil }),
  })
  return entrar(email, senha)
}

export function listarProdutos(nome = ''): Promise<Produto[]> {
  const filtro = nome.trim()
  const url = filtro ? `/produtos?nome=${encodeURIComponent(filtro)}` : '/produtos'
  return requisitar<Produto[]>(url)
}

export function criarProduto(dados: DadosProduto): Promise<Produto> {
  return requisitar<Produto>('/produtos', { method: 'POST', body: JSON.stringify(dados) })
}

export function atualizarProduto(id: number, dados: DadosProduto): Promise<Produto> {
  return requisitar<Produto>(`/produtos/${id}`, { method: 'PUT', body: JSON.stringify(dados) })
}

export function removerProduto(id: number): Promise<void> {
  return requisitar<void>(`/produtos/${id}`, { method: 'DELETE' })
}

// ---------- v0.2: Lojas ----------

// Igual ao LojaResponse do Java.
export type Loja = {
  id: number
  nome: string
  site: string | null
}

// Igual ao LojaRequest do Java.
export type DadosLoja = {
  nome: string
  site: string
}

export function listarLojas(): Promise<Loja[]> {
  return requisitar<Loja[]>('/lojas')
}

export function criarLoja(dados: DadosLoja): Promise<Loja> {
  // Site vazio vai como null: o backend só aceita null ou um endereço começando com http(s)://
  const corpo = { nome: dados.nome, site: dados.site.trim() || null }
  return requisitar<Loja>('/lojas', { method: 'POST', body: JSON.stringify(corpo) })
}

export function removerLoja(id: number): Promise<void> {
  return requisitar<void>(`/lojas/${id}`, { method: 'DELETE' })
}

// ---------- v0.2: Ofertas (preços) ----------

// Igual ao OfertaResponse do Java. O JSON traz o preço como número e a data como texto ISO
// ("2026-11-20T10:00:00").
export type Oferta = {
  id: number
  produtoId: number
  produtoNome: string
  lojaId: number
  lojaNome: string
  lojaSite: string | null
  preco: number
  dataColeta: string
}

export type DadosOferta = {
  produtoId: number
  lojaId: number
  preco: number
}

export function registrarOferta(dados: DadosOferta): Promise<Oferta> {
  return requisitar<Oferta>('/ofertas', { method: 'POST', body: JSON.stringify(dados) })
}

export function removerOferta(id: number): Promise<void> {
  return requisitar<void>(`/ofertas/${id}`, { method: 'DELETE' })
}

// Preço atual em cada loja, do menor para o maior.
export function compararPrecos(produtoId: number): Promise<Oferta[]> {
  return requisitar<Oferta[]>(`/produtos/${produtoId}/precos`)
}

// Todas as coletas de preço do produto, da mais recente para a mais antiga.
export function historicoDePrecos(produtoId: number): Promise<Oferta[]> {
  return requisitar<Oferta[]>(`/produtos/${produtoId}/ofertas`)
}

// ---------- Formatação ----------

// Intl = API de internacionalização do navegador. Formata no padrão brasileiro.
const formatadorDeMoeda = new Intl.NumberFormat('pt-BR', { style: 'currency', currency: 'BRL' })

export function formatarPreco(valor: number): string {
  return formatadorDeMoeda.format(valor) // 4299.9 -> "R$ 4.299,90"
}

export function formatarData(iso: string): string {
  return new Date(iso).toLocaleString('pt-BR', { dateStyle: 'short', timeStyle: 'short' })
}
