-- Los catalogos que ve la gente estaban sin tildes ni enes (Tutoria, Diseno, Ingenieria).
--
-- Cada fila se corrige por id y solo si conserva el texto original: lo que alguien haya
-- editado a mano queda como esta. El NOT EXISTS evita chocar con las restricciones de
-- unicidad si ya habian agregado aparte la version bien escrita.

UPDATE universidades actual
SET nombre_universidad = cambio.corregido
FROM (VALUES
    (2, 'Universidad Nacional Autonoma de Nicaragua, Managua', 'Universidad Nacional Autónoma de Nicaragua, Managua'),
    (3, 'Universidad Nacional de Ingenieria', 'Universidad Nacional de Ingeniería'),
    (4, 'Universidad Nacional Autonoma de Nicaragua, Leon', 'Universidad Nacional Autónoma de Nicaragua, León'),
    (5, 'Universidad Catolica Redemptoris Mater', 'Universidad Católica Redemptoris Mater')
) AS cambio (id, original, corregido)
WHERE actual.id_universidad = cambio.id
  AND actual.nombre_universidad = cambio.original;

UPDATE carreras actual
SET nombre_carrera = cambio.corregido
FROM (VALUES
    (1, 'Odontologia', 'Odontología'),
    (3, 'Psicologia', 'Psicología'),
    (4, 'Nutricion', 'Nutrición'),
    (6, 'Diseno y Comunicacion Visual', 'Diseño y Comunicación Visual'),
    (7, 'Comunicacion y Relaciones Publicas', 'Comunicación y Relaciones Públicas'),
    (8, 'Administracion de Empresas', 'Administración de Empresas'),
    (10, 'Economia Empresarial', 'Economía Empresarial'),
    (13, 'Ingenieria Civil', 'Ingeniería Civil'),
    (14, 'Ingenieria Industrial', 'Ingeniería Industrial'),
    (15, 'Ingenieria en Sistemas de Informacion', 'Ingeniería en Sistemas de Información'),
    (19, 'Biologia', 'Biología'),
    (20, 'Matematica', 'Matemática'),
    (21, 'Quimica Ambiental', 'Química Ambiental'),
    (22, 'Quimica Farmaceutica', 'Química Farmacéutica'),
    (23, 'Diseno Grafico y Multimedia', 'Diseño Gráfico y Multimedia'),
    (24, 'Informatica Educativa', 'Informática Educativa'),
    (25, 'Administracion de Empresas', 'Administración de Empresas'),
    (26, 'Contaduria Publica y Finanzas', 'Contaduría Pública y Finanzas'),
    (27, 'Economia', 'Economía'),
    (29, 'Psicologia', 'Psicología'),
    (31, 'Enfermeria', 'Enfermería'),
    (32, 'Ingenieria en Sistemas', 'Ingeniería en Sistemas'),
    (34, 'Ingenieria Agricola', 'Ingeniería Agrícola'),
    (35, 'Ingenieria Civil', 'Ingeniería Civil'),
    (36, 'Ingenieria en Computacion', 'Ingeniería en Computación'),
    (37, 'Ingenieria Electrica', 'Ingeniería Eléctrica'),
    (38, 'Ingenieria Electronica', 'Ingeniería Electrónica'),
    (39, 'Ingenieria Industrial', 'Ingeniería Industrial'),
    (40, 'Ingenieria Mecanica', 'Ingeniería Mecánica'),
    (41, 'Ingenieria Quimica', 'Ingeniería Química'),
    (42, 'Ingenieria de Sistemas', 'Ingeniería de Sistemas'),
    (44, 'Bioanalisis Clinico', 'Bioanálisis Clínico'),
    (45, 'Odontologia', 'Odontología'),
    (46, 'Ciencias de la Enfermeria', 'Ciencias de la Enfermería'),
    (47, 'Psicologia', 'Psicología'),
    (50, 'Ingenieria en Agroecologia Tropical', 'Ingeniería en Agroecología Tropical'),
    (51, 'Ingenieria Agropecuaria', 'Ingeniería Agropecuaria'),
    (52, 'Ingenieria en Agronegocios', 'Ingeniería en Agronegocios'),
    (54, 'Administracion y Politicas Publicas', 'Administración y Políticas Públicas'),
    (55, 'Ingenieria en Sistemas de Informacion', 'Ingeniería en Sistemas de Información'),
    (56, 'Administracion de Empresas', 'Administración de Empresas'),
    (57, 'Contaduria Publica y Finanzas', 'Contaduría Pública y Finanzas'),
    (59, 'Economia', 'Economía'),
    (60, 'Gestion de Empresas Turisticas', 'Gestión de Empresas Turísticas'),
    (62, 'Odontologia', 'Odontología'),
    (65, 'Pedagogia', 'Pedagogía'),
    (66, 'Psicologia', 'Psicología'),
    (67, 'Administracion de Empresas', 'Administración de Empresas'),
    (68, 'Arte Digital y Animacion', 'Arte Digital y Animación'),
    (70, 'Ingenieria Industrial', 'Ingeniería Industrial')
) AS cambio (id, original, corregido)
WHERE actual.id_carrera = cambio.id
  AND actual.nombre_carrera = cambio.original
  AND NOT EXISTS (
      SELECT 1 FROM carreras otra
      WHERE otra.nombre_carrera = cambio.corregido
        AND otra.id_universidad = actual.id_universidad
  );

UPDATE categorias_tarea actual
SET nombre_categoria = cambio.corregido
FROM (VALUES
    (1, 'Tutoria', 'Tutoría'),
    (3, 'Diseno', 'Diseño'),
    (5, 'Redaccion y traduccion', 'Redacción y traducción'),
    (6, 'Fotografia y video', 'Fotografía y video'),
    (8, 'Soporte tecnologico', 'Soporte tecnológico'),
    (9, 'Investigacion', 'Investigación'),
    (16, 'Ventas y atencion al cliente', 'Ventas y atención al cliente'),
    (17, 'Datos y analitica', 'Datos y analítica'),
    (18, 'Musica y audio', 'Música y audio'),
    (21, 'Arquitectura y construccion', 'Arquitectura y construcción'),
    (23, 'Gastronomia', 'Gastronomía'),
    (24, 'Deportes y actividad fisica', 'Deportes y actividad física')
) AS cambio (id, original, corregido)
WHERE actual.id_categoria = cambio.id
  AND actual.nombre_categoria = cambio.original
  AND NOT EXISTS (
      SELECT 1 FROM categorias_tarea otra
      WHERE otra.nombre_categoria = cambio.corregido
  );

UPDATE categorias_tarea actual
SET descripcion = cambio.corregido
FROM (VALUES
    (1, 'Apoyo academico por horas o sesiones.', 'Apoyo académico por horas o sesiones.'),
    (2, 'Aplicaciones, sitios web, scripts y soporte tecnico.', 'Aplicaciones, sitios web, scripts y soporte técnico.'),
    (3, 'Diseno grafico, UI, presentaciones y piezas digitales.', 'Diseño gráfico, UI, presentaciones y piezas digitales.'),
    (4, 'Apoyo logistico, voluntariado y actividades universitarias.', 'Apoyo logístico, voluntariado y actividades universitarias.'),
    (5, 'Correccion, redaccion academica y traduccion de contenidos.', 'Corrección, redacción académica y traducción de contenidos.'),
    (6, 'Cobertura de eventos, fotografia y edicion de imagen o video.', 'Cobertura de eventos, fotografía y edición de imagen o video.'),
    (7, 'Contenido para redes, campanas y comunicacion digital.', 'Contenido para redes, campañas y comunicación digital.'),
    (8, 'Instalacion, mantenimiento y ayuda con equipos o software.', 'Instalación, mantenimiento y ayuda con equipos o software.'),
    (9, 'Busqueda de fuentes, levantamiento de datos y apoyo academico.', 'Búsqueda de fuentes, levantamiento de datos y apoyo académico.'),
    (10, 'Organizacion de documentos, digitacion y apoyo operativo.', 'Organización de documentos, digitación y apoyo operativo.'),
    (11, 'Clases, practica conversacional y revision de textos.', 'Clases, práctica conversacional y revisión de textos.'),
    (12, 'Registro de gastos, presupuestos y apoyo contable basico.', 'Registro de gastos, presupuestos y apoyo contable básico.'),
    (13, 'Paseos, cuidado temporal, alimentacion y apoyo con mascotas.', 'Paseos, cuidado temporal, alimentación y apoyo con mascotas.'),
    (14, 'Limpieza, organizacion, reparaciones y mantenimiento basico.', 'Limpieza, organización, reparaciones y mantenimiento básico.'),
    (17, 'Digitacion, limpieza, visualizacion y analisis de datos.', 'Digitación, limpieza, visualización y análisis de datos.'),
    (18, 'Grabacion, locucion, mezcla, edicion y apoyo musical.', 'Grabación, locución, mezcla, edición y apoyo musical.'),
    (19, 'Acompanamiento, actividad fisica y orientacion de bienestar no clinica.', 'Acompañamiento, actividad física y orientación de bienestar no clínica.'),
    (20, 'Organizacion documental e investigacion juridica bajo supervision.', 'Organización documental e investigación jurídica bajo supervisión.'),
    (22, 'Reciclaje, educacion ambiental y apoyo en proyectos sostenibles.', 'Reciclaje, educación ambiental y apoyo en proyectos sostenibles.'),
    (23, 'Preparacion de alimentos, reposteria y apoyo en servicios de comida.', 'Preparación de alimentos, repostería y apoyo en servicios de comida.')
) AS cambio (id, original, corregido)
WHERE actual.id_categoria = cambio.id
  AND actual.descripcion = cambio.original;

UPDATE habilidades actual
SET nombre_habilidad = cambio.corregido
FROM (VALUES
    (19, 'Diseno UI/UX', 'Diseño UI/UX'),
    (20, 'Redaccion academica', 'Redacción académica'),
    (22, 'Traduccion ingles-espanol', 'Traducción inglés-español'),
    (23, 'Ingles', 'Inglés'),
    (24, 'Fotografia', 'Fotografía'),
    (25, 'Edicion de video', 'Edición de video'),
    (26, 'Gestion de redes sociales', 'Gestión de redes sociales'),
    (28, 'Atencion al cliente', 'Atención al cliente'),
    (30, 'Gestion administrativa', 'Gestión administrativa'),
    (31, 'Analisis de datos', 'Análisis de datos'),
    (32, 'Estadistica', 'Estadística'),
    (33, 'Tutoria academica', 'Tutoría académica'),
    (34, 'Organizacion de eventos', 'Organización de eventos'),
    (36, 'Gestion de proyectos', 'Gestión de proyectos'),
    (38, 'Dibujo tecnico', 'Dibujo técnico'),
    (39, 'Soporte tecnico', 'Soporte técnico')
) AS cambio (id, original, corregido)
WHERE actual.id_habilidad = cambio.id
  AND actual.nombre_habilidad = cambio.original
  AND NOT EXISTS (
      SELECT 1 FROM habilidades otra
      WHERE otra.nombre_habilidad = cambio.corregido
  );

UPDATE habilidades actual
SET descripcion = cambio.corregido
FROM (VALUES
    (3, 'Creacion de APIs REST.', 'Creación de APIs REST.'),
    (5, 'Diseno de interfaces y prototipado.', 'Diseño de interfaces y prototipado.'),
    (7, 'Desarrollo web con tipado estatico.', 'Desarrollo web con tipado estático.'),
    (8, 'Automatizacion, analisis de datos y desarrollo.', 'Automatización, análisis de datos y desarrollo.'),
    (9, 'Construccion de interfaces web por componentes.', 'Construcción de interfaces web por componentes.'),
    (10, 'Maquetacion y estilos para sitios web.', 'Maquetación y estilos para sitios web.'),
    (11, 'Control de versiones y colaboracion en repositorios.', 'Control de versiones y colaboración en repositorios.'),
    (12, 'Consultas y manipulacion de datos relacionales.', 'Consultas y manipulación de datos relacionales.'),
    (13, 'Hojas de calculo, formulas y reportes.', 'Hojas de cálculo, fórmulas y reportes.'),
    (15, 'Creacion rapida de contenido visual.', 'Creación rápida de contenido visual.'),
    (16, 'Edicion y composicion de imagenes.', 'Edición y composición de imágenes.'),
    (17, 'Ilustracion y diseno vectorial.', 'Ilustración y diseño vectorial.'),
    (18, 'Edicion profesional de video.', 'Edición profesional de video.'),
    (19, 'Diseno de experiencias e interfaces digitales.', 'Diseño de experiencias e interfaces digitales.'),
    (20, 'Estructuracion y revision de textos academicos.', 'Estructuración y revisión de textos académicos.'),
    (21, 'Redaccion persuasiva para medios y negocios.', 'Redacción persuasiva para medios y negocios.'),
    (22, 'Traduccion general entre ingles y espanol.', 'Traducción general entre inglés y español.'),
    (23, 'Comunicacion oral y escrita en ingles.', 'Comunicación oral y escrita en inglés.'),
    (24, 'Captura y composicion fotografica.', 'Captura y composición fotográfica.'),
    (26, 'Planificacion y administracion de contenido social.', 'Planificación y administración de contenido social.'),
    (27, 'Campanas, contenido y medicion digital.', 'Campañas, contenido y medición digital.'),
    (28, 'Comunicacion y resolucion de solicitudes de clientes.', 'Comunicación y resolución de solicitudes de clientes.'),
    (29, 'Registro, clasificacion y revision contable.', 'Registro, clasificación y revisión contable.'),
    (30, 'Organizacion documental y apoyo operativo.', 'Organización documental y apoyo operativo.'),
    (31, 'Limpieza, exploracion e interpretacion de datos.', 'Limpieza, exploración e interpretación de datos.'),
    (32, 'Analisis estadistico descriptivo e inferencial.', 'Análisis estadístico descriptivo e inferencial.'),
    (33, 'Acompanamiento en procesos de aprendizaje.', 'Acompañamiento en procesos de aprendizaje.'),
    (34, 'Planificacion y logistica de actividades.', 'Planificación y logística de actividades.'),
    (35, 'Presentacion clara de ideas ante una audiencia.', 'Presentación clara de ideas ante una audiencia.'),
    (36, 'Planificacion, seguimiento y entrega de proyectos.', 'Planificación, seguimiento y entrega de proyectos.'),
    (37, 'Dibujo tecnico y elaboracion de planos.', 'Dibujo técnico y elaboración de planos.'),
    (38, 'Representacion grafica de piezas y espacios.', 'Representación gráfica de piezas y espacios.'),
    (39, 'Diagnostico y solucion de problemas tecnologicos.', 'Diagnóstico y solución de problemas tecnológicos.'),
    (40, 'Revision, limpieza y reparacion basica de equipos.', 'Revisión, limpieza y reparación básica de equipos.')
) AS cambio (id, original, corregido)
WHERE actual.id_habilidad = cambio.id
  AND actual.descripcion = cambio.original;

UPDATE catalogo_beneficios_puntos actual
SET nombre_beneficio = cambio.corregido
FROM (VALUES
    (2, 'Destacar publicacion por 24 horas', 'Destacar publicación por 24 horas'),
    (3, 'Destacar perfil por 7 dias', 'Destacar perfil por 7 días')
) AS cambio (id, original, corregido)
WHERE actual.id_beneficio = cambio.id
  AND actual.nombre_beneficio = cambio.original;

UPDATE catalogo_beneficios_puntos actual
SET descripcion = cambio.corregido
FROM (VALUES
    (2, 'Aumenta la visibilidad de una publicacion durante 24 horas.', 'Aumenta la visibilidad de una publicación durante 24 horas.'),
    (3, 'Muestra el perfil con mayor visibilidad durante siete dias.', 'Muestra el perfil con mayor visibilidad durante siete días.')
) AS cambio (id, original, corregido)
WHERE actual.id_beneficio = cambio.id
  AND actual.descripcion = cambio.original;
