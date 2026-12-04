import '@testing-library/jest-dom/vitest'
import { cleanup } from '@testing-library/react'
import { afterEach } from 'vitest'

// Limpa o DOM virtual após cada teste para que um teste não interfira no seguinte.
afterEach(() => {
  cleanup()
})
