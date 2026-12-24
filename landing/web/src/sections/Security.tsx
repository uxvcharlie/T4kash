import { TRUST, TRUST_NOTE } from "../data/content";
import { Eyebrow } from "../components/Ui";
import { Reveal } from "../components/Reveal";
import { BlockPattern } from "../components/Pattern";

export function Security() {
  return (
    <section id="seguridad" className="relative overflow-hidden bg-ink py-14 text-white sm:py-20 lg:py-28">
      <div className="pointer-events-none absolute inset-0 grid-paper grid-paper-dark" />
      <BlockPattern
        variant="tall"
        className="pointer-events-none absolute top-0 right-0 hidden h-full w-[9rem] opacity-95 xl:block"
      />

      <div className="relative mx-auto max-w-[86rem] px-5 sm:px-7 lg:px-10 xl:pr-[12rem]">
        <div className="max-w-3xl">
          <Eyebrow tone="light">Confianza y seguridad</Eyebrow>
          <h2 className="mt-6 text-[clamp(1.9rem,5.6vw,3.9rem)]">
            Construido para que <span className="text-lime">puedas confiar</span>.
          </h2>
          <p className="mt-6 max-w-2xl text-lg leading-relaxed text-white/70">
            Nadie puede prometer que nunca va a pasar nada. Esto es lo que la app ya hace para bajar
            el riesgo, y lo que todavía falta.
          </p>
        </div>

        <ul className="mt-10 grid sm:mt-14 gap-px overflow-hidden rounded-3xl border border-white/12 bg-white/12 sm:grid-cols-2 lg:grid-cols-3">
          {TRUST.map((t, i) => (
            <Reveal as="li" key={t.t} delay={i * 55} className="bg-ink">
              <div className="h-full p-5 sm:p-7">
                <span className="hidden h-2 w-9 rounded-full bg-lime sm:block" aria-hidden="true" />
                <h3 className="text-lg sm:mt-4">{t.t}</h3>
                <p className="mt-2.5 leading-relaxed text-white/70">{t.d}</p>
              </div>
            </Reveal>
          ))}
        </ul>

        <Reveal delay={120}>
          <p className="mt-8 max-w-3xl rounded-2xl border-2 border-white/15 px-5 py-5 leading-relaxed text-white/70">
            {TRUST_NOTE}
          </p>
        </Reveal>
      </div>
    </section>
  );
}
