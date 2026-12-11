import react from '@vitejs/plugin-react'
import { defineConfig } from 'vite'

// https://vite.dev/config/
export default defineConfig({
  plugins: [react()],
  server: {
    allowedHosts: [
      '.serveousercontent.com',
      '.trycloudflare.com',
      '.loca.lt',
      '.lhr.life',
    ],
    proxy: {
      '/api': process.env.HUSTOMORROW_API_PROXY || 'http://127.0.0.1:8000',
    },
  },
  build: {
    rolldownOptions: {
      output: {
        codeSplitting: {
          groups: [
            { name: 'react-runtime', test: /node_modules[\\/](react|react-dom|scheduler)[\\/]/ },
          ],
        },
      },
    },
  },
})
