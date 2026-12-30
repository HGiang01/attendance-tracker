import { resolve } from "node:path"
import tailwindcss from "@tailwindcss/vite"
import react from "@vitejs/plugin-react"
import { defineConfig } from "vite"

// https://vite.dev/config/
export default defineConfig({
  optimizeDeps: {
    include: ["recharts"],
  },
  server: {
    host: true,
    port: 5173,
    strictPort: true,
    // Links created by the Ports panel in VS Code.
    allowedHosts: [".devtunnels.ms"],
    // Phones and tunnels reach the backend through this server.
    proxy: {
      "/api": {
        target: "http://localhost:8080",
        // The backend accepts this origin, not the changing tunnel address.
        headers: { origin: "http://localhost:5173" },
      },
    },
  },
  plugins: [react(), tailwindcss()],
  resolve: {
    dedupe: ["react", "react-dom"],
    alias: {
      "@": resolve(import.meta.dirname, "./src"),
    },
  },
  envDir: resolve(import.meta.dirname, ".."),
})
