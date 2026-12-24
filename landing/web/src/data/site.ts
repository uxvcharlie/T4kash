/**
 * Único lugar donde viven las direcciones del sitio y el correo de contacto.
 * `vite.config.ts` lee este archivo al compilar para rellenar los HTML,
 * `robots.txt` y `sitemap.xml`.
 */
export const SITE = {
  name: "T4KASH",
  tagline: "Trabajá a tu ritmo, crecé a tu manera",
  /** Con barra final: las demás rutas se concatenan a esta. */
  url: "https://uxvcharlie.github.io/t4kash-landing/",
  repo: "https://github.com/uxvcharlie/T4kash",
  email: "halox262008@gmail.com",
} as const;

const mailto = (subject: string) => `mailto:${SITE.email}?subject=${encodeURIComponent(subject)}`;

export const CONTACT = {
  access: mailto("Quiero acceso a la prueba de T4KASH"),
  general: mailto("Consulta sobre T4KASH"),
  privacy: mailto("Mis datos en T4KASH"),
} as const;

export const LEGAL_LINKS = [
  { label: "Privacidad", href: "./privacidad.html" },
  { label: "Términos", href: "./terminos.html" },
] as const;

export const NAV = [
  { label: "Cómo funciona", href: "#como-funciona" },
  { label: "Pagos", href: "#pagos" },
  { label: "Estudiantes", href: "#estudiantes" },
  { label: "Contratantes", href: "#contratantes" },
  { label: "Tareas rápidas", href: "#tareas-rapidas" },
  { label: "Seguridad", href: "#seguridad" },
  { label: "La app", href: "#producto" },
] as const;
