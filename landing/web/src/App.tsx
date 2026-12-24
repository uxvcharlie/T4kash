import { useEffect } from "react";
import { Navbar } from "./layouts/Navbar";
import { Footer } from "./layouts/Footer";
import { Hero } from "./sections/Hero";
import { Problem } from "./sections/Problem";
import { Solution } from "./sections/Solution";
import { Payments } from "./sections/Payments";
import { Audiences } from "./sections/Audiences";
import { QuickTasks } from "./sections/QuickTasks";
import { Security } from "./sections/Security";
import { ProductShowcase } from "./sections/ProductShowcase";
import { Network } from "./sections/Network";
import { Comparison } from "./sections/Comparison";
import { CTA } from "./sections/CTA";

export default function App() {
  // Al llegar desde privacidad o términos con un ancla, el navegador la busca antes de que
  // React pinte las secciones y se queda arriba.
  useEffect(() => {
    document.getElementById(window.location.hash.slice(1))?.scrollIntoView({ behavior: "instant" });
  }, []);

  return (
    <>
      <Navbar />
      <main>
        <Hero />
        <Problem />
        <Solution />
        <Payments />
        <Audiences />
        <QuickTasks />
        <Security />
        <ProductShowcase />
        <Network />
        <Comparison />
        <CTA />
      </main>
      <Footer />
    </>
  );
}
