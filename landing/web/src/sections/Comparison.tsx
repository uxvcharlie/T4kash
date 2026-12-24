import { COMPARISON } from "../data/content";
import { Eyebrow } from "../components/Ui";

export function Comparison() {
  return (
    <section id="por-que" className="relative overflow-hidden bg-ink py-14 text-white sm:py-20 lg:py-28">
      <div className="pointer-events-none absolute inset-0 grid-paper grid-paper-dark" />

      <div className="relative mx-auto max-w-[86rem] px-5 sm:px-7 lg:px-10">
        <div className="max-w-3xl">
          <Eyebrow tone="light">Por qué T4KASH</Eyebrow>
          <h2 className="mt-6 text-[clamp(1.9rem,5.6vw,3.9rem)]">No es otro portal de empleo.</h2>
          <p className="mt-6 max-w-2xl text-lg leading-relaxed text-white/70">
            Un portal te pone en fila para una vacante. Acá una tarea concreta ya es una oportunidad.
          </p>
        </div>

        <div className="mt-10 overflow-hidden rounded-3xl border border-white/12 sm:mt-14">
          <table className="w-full table-fixed text-left">
            <thead>
              <tr className="align-bottom">
                <th scope="col" className="p-4 font-semibold text-white/70 sm:p-7">
                  Trabajo tradicional
                </th>
                <th scope="col" className="bg-lime p-4 font-semibold text-ink sm:p-7">
                  T4KASH
                </th>
              </tr>
            </thead>
            <tbody>
              {COMPARISON.map((row) => (
                <tr key={row.t4kash} className="border-t border-white/12 align-top">
                  <td className="p-4 leading-relaxed text-white/70 sm:p-7">{row.traditional}</td>
                  <td className="border-l border-white/12 p-4 leading-relaxed sm:p-7">{row.t4kash}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      </div>
    </section>
  );
}
