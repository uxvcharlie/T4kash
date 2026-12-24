import { CONTACT } from "../data/site";
import { LEGAL_DOCS, type LegalSlug } from "../data/legal";
import { Footer } from "../layouts/Footer";
import { Wordmark } from "../components/Logo";

const HOME = "./";

export function LegalPage({ slug }: { slug: LegalSlug }) {
  const doc = LEGAL_DOCS[slug];

  return (
    <>
      <a
        href="#contenido"
        className="sr-only focus:not-sr-only focus:fixed focus:top-3 focus:left-3 focus:z-[60] focus:rounded-full focus:bg-lime focus:px-5 focus:py-2 focus:font-semibold focus:text-ink"
      >
        Saltar al contenido
      </a>

      <header className="bg-ink">
        <div className="mx-auto flex h-16 max-w-[86rem] items-center justify-between gap-6 px-5 sm:px-7 lg:h-[4.5rem] lg:px-10">
          <a href={HOME} aria-label="T4KASH, inicio" className="shrink-0">
            <Wordmark tone="white" className="h-[1.35rem] w-auto lg:h-6" />
          </a>
          <a href={HOME} className="py-2 text-white underline-offset-4 hover:text-lime hover:underline">
            Volver al inicio
          </a>
        </div>
      </header>

      <main id="contenido" className="mx-auto max-w-3xl px-5 py-12 sm:px-7 sm:py-20">
        <h1 className="text-[clamp(2rem,6vw,3.4rem)]">{doc.title}</h1>

        <div role="note" className="mt-7 rounded-2xl bg-lime p-5 text-ink sm:p-6">
          <p className="font-semibold">Borrador, pendiente de revisión legal</p>
          <p className="mt-1.5 leading-relaxed">
            Este texto todavía no es un documento legal vigente. Lo que falta definir está marcado
            como «Pendiente».
          </p>
        </div>

        <p className="mt-7 text-lg leading-relaxed text-muted">{doc.intro}</p>

        {doc.sections.map((section) => (
          <section key={section.title} className="mt-11">
            <h2 className="text-[clamp(1.25rem,3.4vw,1.6rem)]">{section.title}</h2>
            {section.paragraphs?.map((text) => (
              <p key={text} className="mt-4 leading-relaxed">
                {text}
              </p>
            ))}
            {section.items && (
              <ul className="mt-4 list-disc space-y-3 pl-5 marker:text-violet">
                {section.items.map((text) => (
                  <li key={text} className="pl-1 leading-relaxed">
                    {text}
                  </li>
                ))}
              </ul>
            )}
            {section.pending && (
              <ul className="mt-5 space-y-2 rounded-2xl border-2 border-dashed border-ink/40 p-5">
                {section.pending.map((text) => (
                  <li key={text} className="leading-relaxed">
                    <strong className="font-semibold">Pendiente:</strong> {text}
                  </li>
                ))}
              </ul>
            )}
          </section>
        ))}

        <p className="mt-12 border-t border-ink/20 pt-7 leading-relaxed">
          ¿Tenés una duda sobre este borrador?{" "}
          <a
            href={slug === "privacidad" ? CONTACT.privacy : CONTACT.general}
            className="font-semibold text-violet underline underline-offset-4"
          >
            Escribinos por correo
          </a>
          .
        </p>
      </main>

      <Footer home={HOME} />
    </>
  );
}
