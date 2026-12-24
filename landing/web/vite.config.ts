import { fileURLToPath } from "node:url";
import { defineConfig, type Plugin } from "vite";
import react from "@vitejs/plugin-react";
import tailwindcss from "@tailwindcss/vite";
import { SITE } from "./src/data/site.ts";

/**
 * Lleva las direcciones de `src/data/site.ts` a lo que no pasa por React: los
 * marcadores `{{url}}` y `{{repo}}` de los HTML, `robots.txt` y `sitemap.xml`.
 */
function siteUrls(): Plugin {
  return {
    name: "t4kash-site-urls",
    transformIndexHtml: {
      order: "pre",
      handler: (html) => html.replaceAll("{{url}}", SITE.url).replaceAll("{{repo}}", SITE.repo),
    },
    generateBundle() {
      this.emitFile({
        type: "asset",
        fileName: "robots.txt",
        source: `User-agent: *\nAllow: /\n\nSitemap: ${SITE.url}sitemap.xml\n`,
      });
      // Privacidad y términos no entran mientras sean borradores: llevan `noindex`.
      this.emitFile({
        type: "asset",
        fileName: "sitemap.xml",
        source: [
          '<?xml version="1.0" encoding="UTF-8"?>',
          '<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">',
          `  <url><loc>${SITE.url}</loc></url>`,
          "</urlset>",
          "",
        ].join("\n"),
      });
    },
  };
}

const page = (file: string) => fileURLToPath(new URL(file, import.meta.url));

// La salida va a la raiz del repositorio porque GitHub Pages sirve `main` desde ahi.
// `emptyOutDir` queda en false para no borrar ni `web/` ni `.git/`; el script
// `prebuild` se encarga de limpiar el bundle anterior.
export default defineConfig({
  base: "./",
  plugins: [siteUrls(), react(), tailwindcss()],
  build: {
    outDir: "../",
    emptyOutDir: false,
    assetsDir: "assets",
    cssMinify: "lightningcss",
    rolldownOptions: {
      input: {
        index: page("index.html"),
        privacidad: page("privacidad.html"),
        terminos: page("terminos.html"),
      },
    },
  },
});
