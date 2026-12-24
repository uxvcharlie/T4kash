/**
 * Todo el texto de la página vive acá. Cada dato concreto sale del producto
 * (código del backend y de la app, o capturas) o del manual de marca; nada
 * está inventado ni redondeado hacia arriba.
 */

/* ---------- El problema ---------- */

export const PROBLEM_SIDES = [
  {
    key: "estudiante",
    label: "Estudiante",
    tone: "lime",
    items: [
      { t: "Poco tiempo", d: "Tu horario cambia cada semestre y casi nunca encaja con una jornada fija." },
      { t: "Gastos hoy", d: "Transporte, comida y materiales no esperan a que termines la carrera." },
      { t: "Sin experiencia", d: "Te piden experiencia para darte la primera experiencia." },
    ],
  },
  {
    key: "contratante",
    label: "Contratante",
    tone: "violet",
    items: [
      { t: "Algo puntual", d: "Lo que necesitás es concreto. No da para abrir una vacante." },
      { t: "Poco tiempo", d: "Buscar, filtrar y entrevistar cuesta más que la tarea." },
      { t: "Poca confianza", d: "Sin perfil ni historial, todo queda en la palabra de alguien." },
    ],
  },
] as const;

/* ---------- El recorrido de un trabajo ---------- */

export const FLOW = [
  { who: "Contratante", t: "Publicar", d: "Describe la tarea y define el presupuesto y las fechas." },
  { who: "Estudiante", t: "Postularse", d: "Busca por categoría o en el mapa y propone su propio monto." },
  { who: "Contratante", t: "Elegir", d: "Acepta una propuesta. Las dos personas deben tener su identidad verificada." },
  { who: "Contratante", t: "Proteger el pago", d: "Paga al inicio y el monto queda retenido. Con eso confirmado, arranca el trabajo." },
  { who: "Los dos", t: "Trabajar y entregar", d: "Coordinan por chat. La entrega se aprueba o se devuelve con correcciones." },
  { who: "Los dos", t: "Cobrar y calificar", d: "Al aprobar, el pago se libera. Cada parte califica a la otra, de 1 a 5." },
] as const;

/* ---------- Pagos ---------- */

/** Porcentajes de `application.properties`: client-fee-percent y student-fee-percent. */
export const FEE = { clientPercent: 10, studentPercent: 5 } as const;

/** Estados reales de un pago protegido (`PaymentService`), con el nombre que muestra la app. */
export const PAYMENT_STATES = [
  { t: "Pendiente de pago", d: "La propuesta ya está aceptada. El estudiante todavía no empieza." },
  { t: "Fondos retenidos", d: "El pago está confirmado y queda apartado mientras se hace el trabajo." },
  { t: "Pago liberado", d: "El contratante aprobó la entrega y el monto pasa a la Wallet del estudiante." },
] as const;

/* ---------- Para quién ---------- */

export const STUDENT_FEATURES = [
  { t: "Vos proponés el monto", d: "Ves el presupuesto y las fechas antes de postularte." },
  { t: "Remoto, presencial o híbrido", d: "Tomás lo que te encaja, sin turnos ni cuota mínima." },
  { t: "Hasta dos trabajos a la vez", d: "Es el límite de la app, para que puedas cumplir con lo que tomás." },
  { t: "Reputación que se acumula", d: "Cada trabajo terminado y cada calificación quedan en tu perfil." },
] as const;

export const EMPLOYER_FEATURES = [
  { t: "Publicás en un formulario", d: "Título, descripción, categoría, modalidad, presupuesto y fechas." },
  { t: "Comparás propuestas", d: "Cada una llega con un monto y un perfil que podés revisar." },
  { t: "Todo queda en el trabajo", d: "El chat, las entregas y los archivos están en un mismo lugar." },
  { t: "Liberás al aprobar", d: "Revisás la entrega y pedís correcciones antes de que el pago le llegue al estudiante." },
] as const;

/* ---------- Tareas rápidas ---------- */

/** Límites de `TaskService`: RADIO_RAPIDO_MINIMO_KM y RADIO_RAPIDO_MAXIMO_KM. */
export const QUICK_RADIUS = { min: 0.25, max: 5, step: 0.25, initial: 1 } as const;

export const QUICK_FACTS = [
  { k: "Directo", v: "Sin postulación: la toma la primera persona que llega." },
  { k: "24 horas", v: "Si nadie la toma en ese plazo, se cierra sola." },
  { k: "Hasta C$\u00a01,000", v: "Es el presupuesto máximo de una tarea rápida." },
  { k: "En efectivo", v: "Sin tarifa de servicio. Lo confirman las dos partes." },
] as const;

/* ---------- Confianza ---------- */

export const TRUST = [
  { t: "Cuenta en dos pasos", d: "Confirmás tu correo al registrarte. Para entrar usás tu contraseña y un código temporal." },
  { t: "Identidad verificada", d: "Es obligatoria para asignar o tomar un trabajo y para usar la Wallet. La comprobación la hace Didit." },
  { t: "Dirección reservada", d: "Quien explora ve una zona aproximada. La dirección exacta es para quien publicó y quien hace el trabajo." },
  { t: "Entregas privadas", d: "Los archivos de una entrega solo los pueden abrir las dos partes del trabajo." },
  { t: "Reputación mutua", d: "Solo se califica un trabajo terminado, así que detrás de cada calificación hay un trabajo real." },
  { t: "Reportes y moderación", d: "Podés reportar una publicación. Un administrador la revisa y puede retirarla." },
] as const;

export const TRUST_NOTE =
  "Lo que falta: los pagos con tarjeta corren en el entorno de pruebas de Pagadito, así que todavía no mueven dinero real. Los avisos llegan dentro de la app; las notificaciones push aún no están activas.";

/* ---------- Network ---------- */

export const NETWORK = [
  { t: "Publicaciones", d: "Compartís un proyecto, un logro, una pregunta o un evento." },
  { t: "Comentarios", d: "La conversación sigue debajo de cada publicación." },
  { t: "Reacciones y guardados", d: "Reaccionás a lo que te interesa y guardás lo que querés retomar." },
  { t: "Perfiles", d: "Carrera, trabajos completados y calificaciones, detrás de cada @usuario." },
] as const;

/* ---------- Comparación ---------- */

export const COMPARISON = [
  { traditional: "Jornada fija que compite con tus clases", t4kash: "Decidís tarea por tarea" },
  { traditional: "Proceso de selección largo", t4kash: "Una propuesta con tu monto" },
  { traditional: "Pide experiencia previa", t4kash: "La experiencia se suma en tu perfil" },
  { traditional: "El pago llega a fin de mes", t4kash: "El pago se libera al aprobar la entrega" },
] as const;
