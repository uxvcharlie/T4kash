import { CONTACT, SITE } from "../data/site";
import { Button } from "../components/Button";
import { Eyebrow } from "../components/Ui";
import { BlockPattern, MazePattern } from "../components/Pattern";

const BASE = import.meta.env.BASE_URL;

export function CTA() {
  return (
    <section id="acceso" className="bg-paper pt-14 pb-14 grid-paper sm:pt-20 sm:pb-20 lg:pt-28 lg:pb-28">
      <div className="mx-auto max-w-[86rem] px-5 sm:px-7 lg:px-10">
        <div className="chamfer relative overflow-hidden bg-ink text-white" style={{ ["--cut" as string]: "56px" }}>
          {/* El segundo patrón del manual: codos redondeados tono sobre tono. */}
          <MazePattern
            color="#ffffff"
            opacity={0.06}
            scale={0.34}
            className="pointer-events-none absolute inset-0 h-full w-full"
          />
          <BlockPattern
            variant="tall"
            className="pointer-events-none absolute top-0 right-0 hidden h-full w-[9rem] opacity-90 lg:block"
          />

          <div className="relative grid gap-10 p-6 py-12 sm:p-12 lg:grid-cols-[1fr_auto] lg:items-center lg:gap-16 lg:p-16 lg:pr-[12rem]">
            <div>
              <Eyebrow tone="light">Demo y acceso</Eyebrow>
              <h2 className="mt-6 max-w-2xl text-[clamp(1.8rem,6vw,4.2rem)]">
                Mirá la app y <span className="text-lime">pedí acceso</span>.
              </h2>
              <p className="mt-6 max-w-xl text-lg leading-relaxed text-white/75">
                T4KASH está en evaluación y todavía no se puede descargar. Si tenés un teléfono con
                Android 7.0 o superior y querés probarla, escribinos.
              </p>

              <div className="mt-8 flex flex-col gap-3 sm:flex-row">
                <Button href={CONTACT.access} variant="lime">
                  Pedir acceso
                </Button>
                <Button href={SITE.repo} variant="ghost-light" external>
                  Ver el código
                </Button>
              </div>
            </div>

            <div id="demo" className="mx-auto w-full max-w-[15rem] scroll-mt-24 lg:mx-0">
              <div className="overflow-hidden rounded-[2rem] border-[6px] border-white/15 bg-black">
                <video
                  controls
                  preload="none"
                  playsInline
                  aria-label="Demo de la aplicación T4KASH"
                  poster={`${BASE}media/demo-poster.webp`}
                  width={520}
                  height={1160}
                  className="block h-auto w-full"
                >
                  <source src={`${BASE}media/demo.mp4`} type="video/mp4" />
                  Tu navegador no puede reproducir este video.
                </video>
              </div>
              <p className="mt-3 text-sm leading-relaxed text-white/70">
                Demo de 1:26, grabada en un emulador: por eso el mapa del final no muestra Nicaragua.
              </p>
            </div>
          </div>
        </div>
      </div>
    </section>
  );
}
