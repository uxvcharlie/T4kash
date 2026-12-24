import { EMPLOYER_FEATURES, STUDENT_FEATURES } from "../data/content";
import { Eyebrow, Phone } from "../components/Ui";
import { Reveal } from "../components/Reveal";
import { BlockPattern } from "../components/Pattern";
import shotPublicar from "../assets/shots/publicar.webp";
import shotTrabajos from "../assets/shots/trabajos.webp";

const SIDES = [
  {
    id: "estudiantes",
    label: "Para estudiantes",
    title: "Convertí tu tiempo libre en trabajo pagado.",
    items: STUDENT_FEATURES,
    shot: shotTrabajos,
    alt: "Lista de trabajos asignados en T4KASH, con su avance y monto",
  },
  {
    id: "contratantes",
    label: "Para contratantes",
    title: "Resolvé algo puntual con la persona adecuada.",
    items: EMPLOYER_FEATURES,
    shot: shotPublicar,
    alt: "Formulario para publicar una oportunidad en T4KASH",
  },
] as const;

export function Audiences() {
  return (
    <section className="relative overflow-hidden bg-violet py-14 text-white sm:py-20 lg:py-28">
      <BlockPattern
        variant="tall"
        className="pointer-events-none absolute top-0 left-0 hidden h-full w-[8rem] opacity-95 xl:block"
      />

      <div className="relative mx-auto grid max-w-[86rem] gap-14 px-5 sm:px-7 lg:grid-cols-2 lg:gap-16 lg:px-10 xl:pl-[11rem]">
        {SIDES.map((side) => (
          <div key={side.id} id={side.id} className="scroll-mt-24">
            <Eyebrow tone="light">{side.label}</Eyebrow>
            <h2 className="mt-6 text-[clamp(1.8rem,3.4vw,2.7rem)]">{side.title}</h2>

            <div className="mt-8 grid gap-8 sm:grid-cols-[1fr_11rem] sm:items-start">
              <ul className="space-y-5">
                {side.items.map((item, i) => (
                  <Reveal as="li" key={item.t} delay={i * 60} className="border-t border-white/30 pt-4">
                    <h3 className="text-base">{item.t}</h3>
                    <p className="mt-1.5 leading-relaxed">{item.d}</p>
                  </Reveal>
                ))}
              </ul>
              {/* En el teléfono estas pantallas ya están en el carrusel de «La app». */}
              <Phone src={side.shot} alt={side.alt} className="hidden sm:block" />
            </div>
          </div>
        ))}

        <p className="leading-relaxed lg:col-span-2">
          T4KASH no garantiza ingresos ni una cantidad de oportunidades: lo que hay depende de lo que
          se publique.
        </p>
      </div>
    </section>
  );
}
