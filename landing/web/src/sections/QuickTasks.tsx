import { useState } from "react";
import { QUICK_FACTS, QUICK_RADIUS } from "../data/content";
import { Eyebrow } from "../components/Ui";
import { Reveal } from "../components/Reveal";

const CENTER = 200;
const PX_PER_KM = 36; // 5 km ocupan 180 de los 200 px que hay del centro al borde
const RINGS = [1, 2, 3, 4, 5];

/** Explica la regla del radio con sus límites reales. No imita la pantalla del mapa. */
function RadiusDial() {
  const [km, setKm] = useState<number>(QUICK_RADIUS.initial);
  const label = `${km.toFixed(2)} km`;

  return (
    <div className="flex h-full flex-col justify-center border-t border-white/12 p-6 pb-16 sm:p-12 sm:pb-16 lg:border-t-0 lg:border-l">
      <svg viewBox="0 0 400 400" aria-hidden="true" className="mx-auto w-full max-w-[15rem] sm:max-w-[20rem]">
        {RINGS.map((ring) => (
          <circle
            key={ring}
            cx={CENTER}
            cy={CENTER}
            r={ring * PX_PER_KM}
            fill="none"
            stroke="#fff"
            strokeOpacity={0.22}
            strokeDasharray="3 7"
            strokeWidth={1.5}
          />
        ))}
        <circle
          cx={CENTER}
          cy={CENTER}
          r={PX_PER_KM}
          fill="var(--color-lime)"
          fillOpacity={0.22}
          stroke="var(--color-lime)"
          strokeWidth={3}
          vectorEffect="non-scaling-stroke"
          className="origin-center transition-transform duration-200 ease-[var(--ease-out-soft)]"
          style={{ transform: `scale(${km})` }}
        />
        <circle cx={CENTER} cy={CENTER} r={7} fill="var(--color-lime)" />
      </svg>

      <div className="mx-auto mt-6 w-full max-w-sm">
        <div className="flex items-baseline justify-between gap-4">
          <label htmlFor="radio-busqueda">Radio de búsqueda</label>
          <output htmlFor="radio-busqueda" className="font-display text-xl text-lime tabular-nums">
            {label}
          </output>
        </div>
        <input
          id="radio-busqueda"
          type="range"
          min={QUICK_RADIUS.min}
          max={QUICK_RADIUS.max}
          step={QUICK_RADIUS.step}
          value={km}
          aria-valuetext={label}
          onChange={(e) => setKm(Number(e.target.value))}
          className="h-11 w-full cursor-pointer accent-lime"
        />
        <p className="text-sm leading-relaxed text-white/65">
          Es una ilustración: movelo para ver el rango que permite la app, de 250 metros a 5
          kilómetros alrededor tuyo.
        </p>
      </div>
    </div>
  );
}

export function QuickTasks() {
  return (
    <section id="tareas-rapidas" className="bg-paper py-14 grid-paper sm:py-20 lg:py-28">
      <div className="mx-auto max-w-[86rem] px-5 sm:px-7 lg:px-10">
        <div className="chamfer relative overflow-hidden bg-ink text-white" style={{ ["--cut" as string]: "56px" }}>
          <div className="grid lg:grid-cols-[1.1fr_1fr]">
            <div className="p-6 pt-12 sm:p-12 lg:p-14">
              <Eyebrow tone="light">Tareas rápidas</Eyebrow>
              <h2 className="mt-6 text-[clamp(1.9rem,5vw,3.4rem)]">
                Algo urgente, <span className="text-lime">cerca de vos</span>.
              </h2>
              <p className="mt-6 max-w-lg text-lg leading-relaxed text-white/70">
                Son trabajos cortos y presenciales. Activás el radar, ves qué hay alrededor y tomás
                la tarea en el momento.
              </p>

              <dl className="mt-8 grid grid-cols-2 gap-px overflow-hidden rounded-2xl bg-white/12">
                {QUICK_FACTS.map((f, i) => (
                  <Reveal key={f.k} delay={i * 70} className="bg-ink">
                    <div className="h-full p-4 sm:p-6">
                      <dt className="font-display text-base text-lime">{f.k}</dt>
                      <dd className="mt-2 text-sm leading-relaxed text-white/70">{f.v}</dd>
                    </div>
                  </Reveal>
                ))}
              </dl>
            </div>

            <RadiusDial />
          </div>
        </div>
      </div>
    </section>
  );
}
