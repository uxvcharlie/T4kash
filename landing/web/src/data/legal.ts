/**
 * Borradores de privacidad y términos. Describen lo que hace el código hoy
 * (backend y app Android); si una regla cambia allá, hay que cambiarla acá.
 * Lo que solo puede decidir el dueño o un abogado va en `pending` y se muestra
 * como pendiente: no se rellena con supuestos.
 */

export type LegalSection = {
  title: string;
  paragraphs?: readonly string[];
  items?: readonly string[];
  pending?: readonly string[];
};

export type LegalDoc = {
  title: string;
  intro: string;
  sections: readonly LegalSection[];
};

const PRIVACY: LegalDoc = {
  title: "Privacidad",
  intro:
    "Qué datos usa la app de T4KASH durante la etapa de prueba, para qué los usa y con qué servicios los comparte.",
  sections: [
    {
      title: "Quién responde por tus datos",
      paragraphs: ["T4KASH es un proyecto del equipo Thinking Out Loud, en Nicaragua."],
      pending: [
        "Nombre legal y dirección de quien responde por los datos.",
        "Correo definitivo para consultas de privacidad.",
        "Ley aplicable y autoridad ante la que se puede reclamar.",
      ],
    },
    {
      title: "Tu cuenta",
      items: [
        "Al registrarte pedimos nombre, apellido, correo y contraseña. Si tenés perfil estudiantil, también tu universidad y tu carrera; el número de carnet es opcional.",
        "La contraseña no se guarda: se guarda un hash BCrypt que no permite recuperarla.",
        "Usamos tu correo para enviarte los códigos de registro, de acceso y de recuperación de contraseña.",
        "Por cada sesión y cada intento de acceso guardamos la dirección IP, el tipo de dispositivo o navegador y la fecha. Sirve para limitar intentos y detectar accesos ajenos. La sesión dura 7 días.",
        "Si subís un comprobante para verificar que estudiás, lo ven vos y los administradores.",
      ],
    },
    {
      title: "Lo que otras personas ven",
      items: [
        "Tu perfil muestra nombre, @usuario, universidad, carrera, fecha de registro, cantidad de publicaciones y de trabajos completados, promedio de calificaciones y últimas reseñas. Se puede consultar sin iniciar sesión.",
        "Las oportunidades publicadas también se pueden consultar sin iniciar sesión, junto con el nombre y el @usuario de quien las publicó.",
        "Lo que publicás en Network lo ve la audiencia que elegís. Si lo borrás deja de mostrarse, pero el registro se conserva marcado como eliminado.",
      ],
    },
    {
      title: "Ubicación",
      items: [
        "La app pide permiso de ubicación para mostrarte tareas cercanas y para marcar en el mapa dónde se hace un trabajo. Podés negarlo y usar el resto de la app.",
        "Cuando buscás tareas rápidas, tu ubicación se envía al servidor para calcular distancias. No se guarda en tu cuenta.",
        "Cuando publicás un trabajo presencial o híbrido, sí se guardan las coordenadas y la dirección de referencia. Solo las ven completas vos y el estudiante asignado; el resto recibe una zona aproximada de unos 550 metros, sin dirección.",
        "El mapa se descarga de OpenFreeMap, que recibe tu dirección IP y la zona del mapa que estás viendo.",
      ],
    },
    {
      title: "Archivos",
      items: [
        "Podés adjuntar PDF, imágenes, texto, Word o ZIP de hasta 10 MB. Se guardan en un espacio privado de Supabase y se descargan a través de nuestro servidor, que revisa quién los pide.",
        "Los archivos de una oportunidad los puede ver cualquier persona con sesión mientras está publicada. Después, solo quien la publicó, quienes se postularon, el estudiante asignado y los administradores.",
        "Los archivos de una entrega solo los ven las dos partes del trabajo.",
      ],
    },
    {
      title: "Mensajes",
      paragraphs: [
        "Los mensajes del chat se guardan en nuestra base de datos con la fecha de envío y de lectura. La app se los muestra a las dos partes del trabajo. No tienen cifrado de extremo a extremo.",
      ],
    },
    {
      title: "Verificación de identidad",
      items: [
        "Es obligatoria para que te asignen un trabajo, para asignarlo o tomarlo, y para usar la Wallet.",
        "La hace Didit, un proveedor externo, en su propia página: procesa tu documento, una prueba de vida y la comparación de tu rostro. Le enviamos un identificador interno, no tu nombre ni tu correo.",
        "Nosotros guardamos el estado, las fechas, el número de sesión y una huella irreversible del documento, que sirve para detectar si se usa en dos cuentas. No guardamos las fotos, los videos ni el número del documento.",
      ],
      pending: ["Enlace a la política de Didit y plazo durante el que conserva las imágenes."],
    },
    {
      title: "Pagos",
      items: [
        "Los pagos con tarjeta pasan por Pagadito en modo Sandbox: es un entorno de pruebas y no mueve dinero real. No uses una tarjeta real.",
        "A Pagadito le enviamos el monto, una referencia y el título del trabajo. Los datos de la tarjeta se escriben en su página; T4KASH no los recibe.",
        "Guardamos los montos, las tarifas, el estado de cada pago, los movimientos y las disputas.",
        "Para retirar tu saldo guardamos tu banco, el tipo y el número de cuenta, y el nombre del titular. El número se guarda cifrado. Vos ves solo los últimos cuatro dígitos; el número completo lo ve la persona de administración mientras hace la transferencia.",
      ],
    },
    {
      title: "Servicios que usamos",
      items: [
        "Render: aloja el servidor de la app.",
        "Supabase: base de datos y archivos.",
        "Brevo: envío de los códigos por correo.",
        "Didit: verificación de identidad.",
        "Pagadito: pagos de prueba.",
        "Firebase Cloud Messaging, de Google: avisos en teléfonos Android. Recibe el identificador del dispositivo y el texto del aviso.",
        "OpenFreeMap: mapas.",
      ],
      pending: ["Países donde cada servicio guarda los datos y contratos con cada uno."],
    },
    {
      title: "Esta página web",
      paragraphs: [
        "No tiene formularios, cookies propias ni herramientas de analítica. Está alojada en GitHub Pages y carga las tipografías desde Google Fonts, así que esos dos servicios reciben tu dirección IP.",
      ],
    },
    {
      title: "Conservar, corregir o borrar tus datos",
      paragraphs: [
        "En la app Android podés eliminar tu cuenta desde Perfil, en Ajustes, si no tenés trabajos en curso, pagos sin resolver ni saldo. Se borran tu nombre, tu correo, tu usuario, tu verificación de identidad, tus archivos personales y los datos de tu cuenta bancaria.",
        "Se conservan sin tu nombre los pagos, los retiros y los trabajos terminados, con sus mensajes y calificaciones, porque también son parte del registro de la otra persona.",
        "La app todavía no tiene una opción para descargar tus datos. Desde un iPhone tampoco se puede eliminar la cuenta. En esos casos, pedilo por correo.",
      ],
      pending: [
        "Cuánto tiempo se conserva cada tipo de dato.",
        "Procedimiento y plazo de respuesta para corregir o borrar datos.",
        "Edad mínima y tratamiento de datos de menores.",
      ],
    },
  ],
};

const TERMS: LegalDoc = {
  title: "Términos de uso",
  intro: "Las reglas que la app de T4KASH aplica hoy, durante la etapa de prueba.",
  sections: [
    {
      title: "Qué es T4KASH",
      paragraphs: [
        "T4KASH conecta a personas que publican microtrabajos con estudiantes que quieren hacerlos. Está en evaluación, funciona en Android y todavía no tiene descarga pública. Puede fallar, cambiar o dejar de estar disponible.",
        "No garantiza ingresos, cantidad de oportunidades ni que una publicación reciba propuestas.",
      ],
      pending: [
        "Nombre legal y dirección de quien ofrece el servicio.",
        "Relación legal entre T4KASH, quien contrata y quien hace el trabajo.",
      ],
    },
    {
      title: "Tu cuenta",
      items: [
        "Tenés que confirmar tu correo para activar la cuenta. Para entrar se pide la contraseña y un código que llega a ese correo.",
        "Para postularte necesitás un perfil estudiantil activo.",
        "Las dos partes tienen que verificar su identidad con Didit antes de que se asigne un trabajo. También hace falta para usar la Wallet.",
      ],
      pending: ["Edad mínima para usar la app."],
    },
    {
      title: "Publicar y postularse",
      items: [
        "Quien publica define la descripción, la modalidad, el presupuesto y las fechas. Puede editar o cancelar la publicación mientras no tenga un estudiante asignado.",
        "Cada estudiante propone su monto. Puede postularse hasta tres veces a la misma oportunidad y tener hasta dos trabajos en proceso.",
        "Cuando se acepta una propuesta, las demás quedan rechazadas y se abre un chat entre las dos partes.",
      ],
    },
    {
      title: "Tareas rápidas",
      items: [
        "Son presenciales, se pagan en efectivo y tienen un presupuesto máximo de C$ 1,000.",
        "No llevan postulación: la primera persona que la toma queda asignada y tiene 3 horas como plazo de entrega esperado.",
        "Si nadie la toma en 24 horas, se cierra.",
      ],
    },
    {
      title: "Tarifa y pago protegido",
      items: [
        "En los pagos con Pagadito, T4KASH suma 10 % al contratante sobre el precio acordado y descuenta 5 % al estudiante. Por un trabajo de C$ 1,000.00, el contratante paga C$ 1,100.00 y el estudiante recibe C$ 950.00.",
        "Quien contrata tiene 24 horas para pagar desde que acepta una propuesta. Le avisamos antes, y si no paga, el trabajo se cancela.",
        "El pago queda retenido cuando Pagadito lo confirma y se libera cuando el contratante aprueba la entrega.",
        "Desde la app Android, el estudiante puede pedir el retiro de su saldo a una cuenta bancaria. Lo transfiere una persona de administración, no es automático. El mínimo es de C$ 100.00, o todo el saldo si es menor.",
        "Hoy Pagadito funciona en modo Sandbox: los pagos, las liberaciones, los reembolsos y los retiros son simulados y no mueven dinero real.",
      ],
      pending: [
        "Condiciones de los pagos reales: impuestos, plazos de los retiros y comprobantes.",
      ],
    },
    {
      title: "Pago en efectivo",
      paragraphs: [
        "Solo está disponible en trabajos presenciales. T4KASH no cobra tarifa, no recibe el dinero y no puede retenerlo ni devolverlo. El trabajo se cierra cuando el contratante aprueba la entrega y el estudiante confirma que recibió el pago.",
      ],
    },
    {
      title: "Entregas y disputas",
      items: [
        "El contratante puede aprobar una entrega o pedir correcciones.",
        "En los pagos protegidos, si no hace ninguna de las dos cosas ni hay una disputa abierta en 7 días, la entrega se aprueba sola y el pago se libera al estudiante. Le avisamos al menos 2 días antes.",
        "Mientras los fondos están retenidos, cualquiera de las dos partes puede abrir una disputa. El pago se congela y un administrador decide si se libera al estudiante o se reembolsa al contratante.",
        "Los pagos en efectivo no se pueden disputar dentro de la app.",
      ],
      pending: ["Plazo para resolver una disputa y forma de apelar la decisión."],
    },
    {
      title: "Contenido, calificaciones y reportes",
      items: [
        "Cada parte puede calificar a la otra una vez por trabajo terminado, de 1 a 5. El promedio y las últimas reseñas se ven en el perfil.",
        "Podés reportar una oportunidad. Un administrador revisa el reporte y puede retirar la publicación.",
      ],
      pending: [
        "Lista de trabajos y contenidos prohibidos.",
        "Causas y procedimiento para suspender una cuenta.",
      ],
    },
    {
      title: "Aspectos legales por definir",
      pending: [
        "Alcance y límites de la responsabilidad de T4KASH.",
        "Ley aplicable y forma de resolver conflictos.",
        "Cómo se avisan los cambios a estos términos y desde cuándo rigen.",
      ],
    },
  ],
};

export const LEGAL_DOCS = { privacidad: PRIVACY, terminos: TERMS } as const;
export type LegalSlug = keyof typeof LEGAL_DOCS;
