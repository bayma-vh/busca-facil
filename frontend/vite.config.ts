import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    // Escuta em IPv4 explicitamente. Sem isso, no Windows com Node 17+, "localhost"
    // resolve só para ::1 (IPv6) e http://127.0.0.1:5173 não responde.
    host: '127.0.0.1',
    port: 5173,
    // Se a 5173 estiver ocupada, falha com erro claro em vez de pular para outra porta.
    strictPort: true,
    proxy: {
      // Toda requisição que começa com estes caminhos é repassada ao backend Spring.
      // Assim o navegador só conversa com o Vite (mesma origem) e não há bloqueio de CORS.
      // /produtos também cobre /produtos/{id}/precos e /produtos/{id}/ofertas.
      '/produtos': 'http://localhost:8080',
      '/lojas': 'http://localhost:8080',
      '/ofertas': 'http://localhost:8080',
      // v0.3: cadastro, login e /auth/eu.
      '/auth': 'http://localhost:8080',
    },
  },
})
