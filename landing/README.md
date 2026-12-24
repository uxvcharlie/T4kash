# Landing de T4KASH

Página pública de T4KASH: <https://uxvcharlie.github.io/t4kash-landing/>

Construida con **React + TypeScript + Tailwind CSS** sobre Vite. El código fuente
vive en `web/` y el resultado del build queda al lado, en esta misma carpeta.

## Dónde vive y dónde se publica

Acá vive **el código** de la página, para que el sitio y la aplicación que muestra
viajen juntos en el mismo repositorio.

Lo que sirve GitHub Pages es un repositorio aparte:

| | |
|---|---|
| Repositorio publicado | <https://github.com/uxvcharlie/t4kash-landing> |
| Sitio en vivo | <https://uxvcharlie.github.io/t4kash-landing/> |

El resultado del build (los HTML, `assets/`, `media/`, `robots.txt` y `sitemap.xml`)
**no se versiona acá**: está en el `.gitignore` de la raíz y en `landing/.gitignore`.
Si se guardara, cada compilación dejaría una copia nueva de los archivos con hash y
del video de 2,8 MB, y el repositorio crecería sin necesidad. Para actualizar el sitio
en vivo se compila y se copia al repositorio publicado:

```bash
# desde la raíz de T4kash, con el otro repositorio clonado al lado
cd landing/web && npm run build && cd ../..
rsync -a --exclude node_modules --exclude .git --exclude /.gitignore landing/ ../t4kash-landing/
cd ../t4kash-landing && git add -A && git commit -m "..." && git push
```

`--exclude /.gitignore` es necesario: `landing/.gitignore` ignora `privacidad.html` y
`terminos.html`, y si se copiara, esas dos páginas nunca llegarían al sitio publicado.

## Estructura

```
landing/
  web/
    index.html, privacidad.html, terminos.html   Una entrada de Vite por página
    src/
      components/ Button, Logo, Pattern, Reveal, Ui
      sections/   Una por sección de la portada
      pages/      Plantilla de privacidad y términos
      layouts/    Navbar y Footer
      data/       Todo el texto, la lista de capturas y las direcciones (site.ts)
      hooks/      useReveal (scroll-reveal con IntersectionObserver)
      assets/     Capturas de la app y logotipo, en WebP
    public/media/ Video demo, imagen Open Graph, iconos
```

Al compilar aparecen además los HTML, `assets/`, `media/`, `robots.txt` y `sitemap.xml`
dentro de `landing/`. No se versionan; son el material que se copia al repositorio
publicado.

## Si la URL, el repositorio o el correo cambian

Se cambian en un solo lugar: `landing/web/src/data/site.ts`. Al compilar,
`vite.config.ts` lleva esos valores a los HTML (marcadores `{{url}}` y `{{repo}}`) y
genera `robots.txt` y `sitemap.xml`. Aparte quedan los enlaces de este README y del
README principal.

## Trabajar en local

```bash
cd landing/web
npm install
npm run dev      # http://localhost:5173
```

## Publicar

```bash
cd landing/web
npm run build    # limpia ../assets y escribe el bundle en landing/
```

El build deja todo en `landing/`, sin versionar.
Para que llegue al sitio en vivo hay que copiarlo al repositorio publicado, como
se explica más arriba.

## Sistema visual

Los colores salen de [`docs/MANUAL_DE_MARCA.md`](../docs/MANUAL_DE_MARCA.md); los patrones,
del *Manual de Identidad Visual de T4KASH*.

| Elemento | Origen |
|---|---|
| `#191919`, `#B9FF66`, `#5749FD`, `#0A74FF`, `#F7F8FC`, `#5E6070` | `docs/MANUAL_DE_MARCA.md`, sección 2 |
| Tinta sobre menta; blanco sobre índigo y sobre tinta | `docs/MANUAL_DE_MARCA.md`, sección 3 |
| Negro pleno sobre azul (4.96:1); atenuado baja de 4.5:1 | Medido |
| Textura de cuadrícula | Página «Patrones y texturas» |
| Patrón modular (cuartos de círculo, cápsulas, triángulos) | Página «Patrones y texturas» |
| Codos redondeados tono sobre tono | Página «Contrastes» |
| Esquina achaflanada de los paneles | Recurso recurrente del manual |
| Logotipo e isotipo | Extraídos del PDF del manual |

**Tipografías.** El manual usa **Cosmic Octo** para títulos y **Codec Pro / Futura**
para texto. Las dos son comerciales y su licencia no cubre redistribución como
webfont, así que la página usa **Rubik 900** y **Outfit** como sustitutas medidas
contra las originales. Los stacks ya piden primero las de marca y `src/index.css`
tiene los `@font-face` listos y comentados: en cuanto existan los `.woff2` con
licencia web, se descomentan y no hay que tocar nada más.

## De dónde sale cada dato

Nada de la página está inventado. Los números y las afirmaciones salen del código
de este mismo repositorio o de las capturas reales de la aplicación.

| Dato en la página | Origen |
|---|---|
| 24 categorías | `V1__linea_base.sql`, tabla `categorias_tarea` |
| Tareas rápidas: 24 h, tope de C$ 1,000 y radio de 0.25 a 5 km | `TaskService.java` |
| Tareas rápidas sin postulación y en efectivo; hasta dos trabajos a la vez | `ApplicationService.java` |
| Identidad verificada para asignar un trabajo y usar la Wallet | `ApplicationService.java` y `PaymentController.java` |
| Ubicación aproximada para quien no participa | `TaskLocationPolicy.java` |
| Disputas mientras los fondos están retenidos | `PaymentDisputeService.java` |
| Comisión: 10 % al cliente + 5 % al estudiante | `PaymentService.java` y `application.properties` |
| 0 % de comisión en efectivo | `cash ? BigDecimal.ZERO : ...` en `PaymentService` |
| Moneda NIO | `V1__linea_base.sql` (migración Flyway) |
| «Pago protegido» | Es el nombre que usa la propia app |
| Calificación mutua de 1 a 5 | `CalificacionService` y tabla `calificaciones` |
| Android 7.0+ | `minSdk 24` en `mobile/app/build.gradle.kts` |
| Pagadito en entorno de pruebas | Integración en Sandbox, declarada como tal |
| Notificaciones push sin activar | Android todavía no tiene `google-services.json` |
| Capturas y video | Aplicación funcionando, sin retoques de interfaz |
| Privacidad y términos | Código del backend y de Android; lo que falta decidir va como «Pendiente» |

Dos capturas se editaron **solo para quitar datos personales**, sin cambiar nada
de la interfaz: en la pantalla de acceso se vació el campo de correo, y del perfil
se recortó el bloque «Cuenta», que mostraba un correo real y el nombre de una
universidad.

No se usan capturas de la Wallet ni del mapa de tareas rápidas. La primera muestra una
tarifa vieja (1 %) y la segunda, la ubicación del emulador en Mountain View. En su lugar
hay una calculadora de la tarifa y una ilustración del radio, hechas en código. Cuando
haya capturas nuevas se pueden sumar en `src/data/screens.ts`.

## Lo que la página no dice

- No promete ingresos ni cantidad de oportunidades.
- No presenta Pagadito como dinero real.
- No presenta las notificaciones push como terminadas.
- No nombra universidades ni sugiere convenios con ninguna.
- No inventa usuarios, montos procesados, testimonios ni clientes.
- No menciona habilidades, portafolio, conexiones ni bloqueo de cuentas: hay tablas en la
  base, pero la app no los ofrece.

## Pendientes del dueño

- **Correo de contacto.** `site.ts` usa un Gmail personal. Conviene uno del proyecto antes
  de difundir la página.
- **Privacidad y términos.** Son borradores con `noindex`. Hay que completar lo marcado como
  «Pendiente», pasar una revisión legal y entonces quitar el aviso y el `noindex`.
- **Tipografías.** Falta decidir entre las del manual y las actuales, y resolver la licencia.
- **Video.** `demo.mp4` muestra el mapa en Mountain View; la página lo aclara, pero conviene
  regrabarlo.
