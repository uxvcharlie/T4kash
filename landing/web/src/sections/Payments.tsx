import { useState } from "react";
import { FEE, PAYMENT_STATES } from "../data/content";
import { Eyebrow } from "../components/Ui";
import { Reveal } from "../components/Reveal";

const AMOUNT = { min: 100, max: 5000, step: 50, initial: 1000 };

const cordobas = new Intl.NumberFormat("en-US", {
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});
const money = (value: number) => `C$ ${cordobas.format(value)}`;

/** El mismo reparto que aplica `PaymentService` en el backend. */
function FeeCalculator() {
  const [agreed, setAgreed] = useState(AMOUNT.initial);
  const clientFee = (agreed * FEE.clientPercent) / 100;
  const studentFee = (agreed * FEE.studentPercent) / 100;

  return (
    <div className="chamfer h-full bg-lime p-6 text-ink sm:p-8">
      <h3 className="text-xl">Calculá con tu monto</h3>

      <div className="mt-5 flex items-baseline justify-between gap-4">
        <label htmlFor="monto-acordado">Precio acordado</label>
        <output htmlFor="monto-acordado" className="font-display text-xl tabular-nums">
          {money(agreed)}
        </output>
      </div>
      <input
        id="monto-acordado"
        type="range"
        min={AMOUNT.min}
        max={AMOUNT.max}
        step={AMOUNT.step}
        value={agreed}
        aria-valuetext={money(agreed)}
        onChange={(e) => setAgreed(Number(e.target.value))}
        className="h-11 w-full cursor-pointer accent-violet"
      />

      <dl className="mt-3 space-y-2.5">
        <div className="flex items-baseline justify-between gap-4 border-t border-ink/20 pt-2.5">
          <dt>Tarifa del contratante ({FEE.clientPercent}&nbsp;%)</dt>
          <dd className="shrink-0 tabular-nums">+ {money(clientFee)}</dd>
        </div>
        <div className="flex items-baseline justify-between gap-4 font-semibold">
          <dt>El contratante paga</dt>
          <dd className="shrink-0 tabular-nums">{money(agreed + clientFee)}</dd>
        </div>
        <div className="flex items-baseline justify-between gap-4 border-t border-ink/20 pt-2.5">
          <dt>Tarifa del estudiante ({FEE.studentPercent}&nbsp;%)</dt>
          <dd className="shrink-0 tabular-nums">− {money(studentFee)}</dd>
        </div>
        <div className="flex flex-wrap items-baseline justify-between gap-x-4 font-semibold">
          <dt>El estudiante recibe</dt>
          <dd className="shrink-0 font-display text-2xl tabular-nums">{money(agreed - studentFee)}</dd>
        </div>
      </dl>
    </div>
  );
}

export function Payments() {
  return (
    <section id="pagos" className="bg-paper py-14 grid-paper sm:py-20 lg:py-28">
      <div className="mx-auto max-w-[86rem] px-5 sm:px-7 lg:px-10">
        <div className="max-w-3xl">
          <Eyebrow>Comisión y pago protegido</Eyebrow>
          <h2 className="mt-6 text-[clamp(1.9rem,5.6vw,3.9rem)]">
            Sabés cuánto se paga y cuánto se recibe.
          </h2>
          <p className="mt-6 max-w-2xl text-lg leading-relaxed text-muted">
            T4KASH cobra una tarifa a cada parte y la muestra antes de pagar. El dinero no va
            directo al estudiante: queda retenido hasta que se aprueba la entrega.
          </p>
        </div>

        <div className="mt-10 grid gap-5 sm:mt-14 lg:grid-cols-2">
          <Reveal>
            <FeeCalculator />
          </Reveal>

          <Reveal delay={120}>
            <div className="h-full rounded-3xl bg-ink p-6 text-white sm:p-8">
              <h3 className="text-xl">Por dónde pasa el dinero</h3>
              <ol className="mt-6">
                {PAYMENT_STATES.map((state, i) => (
                  <li key={state.t} className="relative flex gap-4 pb-6 last:pb-0">
                    {i < PAYMENT_STATES.length - 1 && (
                      <span className="absolute top-9 bottom-1 left-[0.95rem] w-0.5 bg-white/25" aria-hidden="true" />
                    )}
                    <span
                      className="grid h-8 w-8 shrink-0 place-items-center rounded-full bg-lime font-display text-sm text-ink"
                      aria-hidden="true"
                    >
                      {i + 1}
                    </span>
                    <div>
                      <p className="pt-1 font-semibold">{state.t}</p>
                      <p className="mt-1 leading-relaxed text-white/75">{state.d}</p>
                    </div>
                  </li>
                ))}
              </ol>
              <p className="mt-6 border-t border-white/15 pt-5 leading-relaxed text-white/75">
                <strong className="font-semibold text-white">¿Hubo un problema?</strong> Mientras los
                fondos están retenidos, cualquiera de las dos partes puede abrir una disputa. El pago
                se congela hasta que un administrador decide si se libera o se reembolsa.
              </p>
            </div>
          </Reveal>
        </div>

        <p className="mt-6 max-w-3xl leading-relaxed text-muted">
          En los trabajos presenciales también se puede acordar el pago en efectivo. Ahí no hay
          tarifa ni fondos retenidos: el contratante aprueba la entrega y el estudiante confirma que
          recibió el dinero.
        </p>
      </div>
    </section>
  );
}
