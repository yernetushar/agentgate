import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

const api = 'http://localhost:8181'
const paths = ['/chat', '/claims', '/audit', '/me', '/rules', '/catalog', '/loans']

export default defineConfig({
  plugins: [react()],
  server: { proxy: Object.fromEntries(paths.map(p => [p, api])) }
})
