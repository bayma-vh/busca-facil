import { defineConfig, mergeConfig } from 'vitest/config'
import viteConfig from './vite.config.ts'

export default mergeConfig(
  viteConfig,
  defineConfig({
    test: {
      // Simula um navegador em memória (DOM, window, document) usando jsdom.
      environment: 'jsdom',
      // Arquivo executado antes de cada suíte de testes (configura matchers e limpeza).
      setupFiles: './src/test/setup.ts',
    },
  }),
)
