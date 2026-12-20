import { defineConfig } from 'vitest/config'
import react from '@vitejs/plugin-react'
import tailwindcss from '@tailwindcss/vite'

export default defineConfig({
  plugins: [react(), tailwindcss()],
  // The app calls /api on its own origin; in development Vite passes that on to Spring Boot
  server: { proxy: { '/api': 'http://localhost:8080' } },
  test: { environment: 'jsdom', restoreMocks: true },
})
