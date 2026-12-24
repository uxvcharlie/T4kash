import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import "./index.css";
import type { LegalSlug } from "./data/legal";
import { LegalPage } from "./pages/LegalPage";

// Cada HTML (privacidad.html, terminos.html) dice qué documento muestra en `data-doc`.
const root = document.getElementById("root")!;

createRoot(root).render(
  <StrictMode>
    <LegalPage slug={root.dataset.doc as LegalSlug} />
  </StrictMode>,
);
