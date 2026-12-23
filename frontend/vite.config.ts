import { defineConfig } from "vitest/config";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";
import { readFileSync, readdirSync, writeFileSync } from "node:fs";
function offlineShell() {
  return {
    name: "krikbuzz-offline-shell",
    closeBundle() {
      const assets = readdirSync("dist/assets").map(
        (name) => `/assets/${name}`,
      );
      const worker = readFileSync("dist/sw.js", "utf8");
      writeFileSync(
        "dist/sw.js",
        worker.replace(
          "const PRECACHE=[];",
          `const PRECACHE=${JSON.stringify(assets)};`,
        ),
      );
    },
  };
}
export default defineConfig({
  plugins: [react(), tailwindcss(), offlineShell()],
  server: {
    proxy: {
      "/api": { target: "http://localhost:8080" },
      "/ws": { target: "ws://localhost:8080", ws: true },
    },
  },
  preview: {
    proxy: {
      "/api": { target: "http://localhost:8080" },
      "/ws": { target: "ws://localhost:8080", ws: true },
    },
  },
  test: {
    testTimeout: 15000,
    environment: "jsdom",
    setupFiles: ["./src/test-setup.ts"],
    exclude: ["e2e/**", "node_modules/**"],
  },
});
