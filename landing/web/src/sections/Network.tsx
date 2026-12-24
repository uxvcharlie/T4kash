import { NETWORK } from "../data/content";
import { Eyebrow } from "../components/Ui";
import { Reveal } from "../components/Reveal";
import { BlockPattern } from "../components/Pattern";

/** Sobre el azul de marca solo el negro pleno pasa de 4.5:1, por eso no hay texto atenuado. */
export function Network() {
  return (
    <section id="network" className="relative overflow-hidden bg-blue py-14 text-black sm:py-20 lg:pt-24 lg:pb-[11rem]">
      <BlockPattern
        variant="strip"
        className="pointer-events-none absolute inset-x-0 bottom-0 hidden h-[6rem] w-full opacity-95 lg:block"
      />

      <div className="relative mx-auto max-w-[86rem] px-5 sm:px-7 lg:px-10">
        <Eyebrow tone="black">Network</Eyebrow>
        <h2 className="mt-6 max-w-3xl text-[clamp(1.9rem,4.6vw,3.3rem)]">
          También hay una comunidad estudiantil.
        </h2>

        <ul className="mt-9 grid gap-x-8 gap-y-6 sm:grid-cols-2 lg:grid-cols-4">
          {NETWORK.map((n, i) => (
            <Reveal as="li" key={n.t} delay={i * 60}>
              <h3 className="text-lg">{n.t}</h3>
              <p className="mt-1.5 leading-relaxed">{n.d}</p>
            </Reveal>
          ))}
        </ul>
      </div>
    </section>
  );
}
