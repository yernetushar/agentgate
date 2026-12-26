import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

const api = 'http://localhost:8181'

export default defineConfig({
  plugins: [react()],
  server: { proxy: { '/chat': api, '/claims': api, '/audit': api, '/me': api } }
})
