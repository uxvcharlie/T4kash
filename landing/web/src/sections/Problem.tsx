import { PROBLEM_SIDES } from "../data/content";
import { Eyebrow } from "../components/Ui";
import { Reveal } from "../components/Reveal";

const TONES = {
  lime: { panel: "bg-lime text-ink", rule: "border-ink/20", num: "text-ink/75" },
  violet: { panel: "bg-violet text-white", rule: "border-white/30", num: "text-white" },
} as const;

export function Problem() {
  return (
    <section id="problema" className="bg-paper py-14 grid-paper sm:py-20 lg:py-28">
      <div className="mx-auto max-w-[86rem] px-5 sm:px-7 lg:px-10">
        <div className="max-w-3xl">
          <Eyebrow>El problema</Eyebrow>
          <h2 className="mt-6 text-[clamp(1.9rem,5.6vw,3.9rem)]">
            Tu tiempo vale más que un horario rígido.
          </h2>
          <p className="mt-6 max-w-2xl text-lg leading-relaxed text-muted">
            Un empleo formal casi nunca se acomoda a la universidad. Del otro lado, quien necesita
            resolver algo puntual termina buscándolo por canales informales y sin respaldo.
          </p>
        </div>

        <div className="mt-10 grid gap-5 sm:mt-14 lg:grid-cols-2">
          {PROBLEM_SIDES.map((side, i) => {
            const tone = TONES[side.tone];
            return (
              <Reveal key={side.key} delay={i * 120}>
                <div className={`chamfer h-full p-6 sm:p-10 ${tone.panel}`}>
                  <p className="font-display text-[0.72rem] tracking-[0.18em]">
                    {side.label}
                  </p>
                  <ul className="mt-6 space-y-5">
                    {side.items.map((item, n) => (
                      <li
                        key={item.t}
                        className={`border-t pt-5 ${tone.rule} first:border-t-0 first:pt-0`}
                      >
                        <div className="flex items-baseline gap-4">
                          <span className={`shrink-0 font-display text-sm ${tone.num}`}>
                            {String(n + 1).padStart(2, "0")}
                          </span>
                          <div>
                            <h3 className="text-xl sm:text-2xl">{item.t}</h3>
                            <p className="mt-2 leading-relaxed">{item.d}</p>
                          </div>
                        </div>
                      </li>
                    ))}
                  </ul>
                </div>
              </Reveal>
            );
          })}
        </div>
      </div>
    </section>
  );
}
