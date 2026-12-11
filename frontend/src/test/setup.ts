import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterEach } from 'vitest'

// Limpa o DOM virtual (e o localStorage) após cada teste para que um teste não interfira no seguinte.
afterEach(() => {
  cleanup()
  // v0.3: apaga a sessão (token) salva no localStorage. Sem isto, um teste que faz login
  // deixaria o token para o próximo, e os testes passariam a depender da ordem.
  localStorage.clear()
})
