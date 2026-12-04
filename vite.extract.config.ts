import { defineConfig } from "vite";

// Builds the extraction script that Android injects into remote pages.
export default defineConfig({
  build: {
    lib: { entry: "src/extract.ts", name: "LetturaExtract", formats: ["iife"], fileName: () => "extract.js" },
    outDir: "src-tauri/gen/android/app/src/main/assets",
    emptyOutDir: false,
    // The link domains (tldts) are only for the reader view: keep its Public Suffix data out of the injected script.
    rollupOptions: { treeshake: { moduleSideEffects: (id) => !id.includes("tldts") } },
  },
});
