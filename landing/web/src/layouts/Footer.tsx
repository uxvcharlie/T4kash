import { CONTACT, LEGAL_LINKS, SITE } from "../data/site";
import { Wordmark } from "../components/Logo";

const COLUMNS = [
  {
    title: "Producto",
    links: [
      { label: "Cómo funciona", href: "#como-funciona" },
      { label: "Pagos", href: "#pagos" },
      { label: "Tareas rápidas", href: "#tareas-rapidas" },
      { label: "Network", href: "#network" },
    ],
  },
  {
    title: "Para vos",
    links: [
      { label: "Para estudiantes", href: "#estudiantes" },
      { label: "Para contratantes", href: "#contratantes" },
      { label: "Seguridad", href: "#seguridad" },
      { label: "Por qué T4KASH", href: "#por-que" },
    ],
  },
];

const LINK = "inline-block py-1 text-white/75 transition-colors hover:text-lime";

/** `home` antepone la portada a las anclas cuando el pie se usa desde otra página. */
export function Footer({ home = "" }: { home?: string }) {
  return (
    <footer className="relative overflow-hidden bg-ink text-white">
      <div className="pointer-events-none absolute inset-0 grid-paper grid-paper-dark" />

      <div className="relative mx-auto max-w-[86rem] px-5 py-12 sm:px-7 lg:px-10 lg:py-20">
        <div className="grid grid-cols-2 gap-x-6 gap-y-10 lg:grid-cols-[1.4fr_1fr_1fr_1fr]">
          <div className="col-span-2 lg:col-span-1">
            <Wordmark tone="white" className="h-8 w-auto" />
            <p className="mt-5 max-w-xs text-white/65">{SITE.tagline}.</p>
          </div>

          {COLUMNS.map((col) => (
            <nav key={col.title} aria-label={col.title}>
              <h2 className="font-display text-[0.72rem] tracking-[0.16em] text-white/65">{col.title}</h2>
              <ul className="mt-3 space-y-1">
                {col.links.map((l) => (
                  <li key={l.href}>
                    <a href={`${home}${l.href}`} className={LINK}>
                      {l.label}
                    </a>
                  </li>
                ))}
              </ul>
            </nav>
          ))}

          <nav aria-label="Proyecto y legal">
            <h2 className="font-display text-[0.72rem] tracking-[0.16em] text-white/65">Proyecto</h2>
            <ul className="mt-3 space-y-1">
              <li>
                <a href={SITE.repo} target="_blank" rel="noreferrer noopener" className={LINK}>
                  GitHub
                </a>
              </li>
              <li>
                <a href={CONTACT.general} className={LINK}>
                  Contacto
                </a>
              </li>
              {LEGAL_LINKS.map((l) => (
                <li key={l.href}>
                  <a href={l.href} className={LINK}>
                    {l.label}
                  </a>
                </li>
              ))}
            </ul>
          </nav>
        </div>

        <div className="mt-10 flex flex-col gap-3 border-t border-white/10 pt-7 text-sm text-white/65 sm:flex-row sm:items-center sm:justify-between lg:mt-14">
          <p>T4KASH — Thinking Out Loud. Nicaragua.</p>
          <p>Producto en desarrollo. Los pagos con tarjeta corren en entorno de pruebas.</p>
        </div>
      </div>
    </footer>
  );
}
