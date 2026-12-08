# TurboExam

Aplicación de escritorio para organizar los exámenes y prepararlos con ayuda de un modelo de lenguaje que se ejecuta en el propio ordenador. Es mi proyecto de fin de grado del ciclo de Desarrollo de Aplicaciones Multiplataforma.

## Qué hace

- Registrar asignaturas y fechas de examen, con un calendario y una cuenta atrás.
- Editar, borrar o añadir exámenes pulsando sobre un día del calendario.
- Avisar cuando un examen está cerca (al arrancar y con una franja en la parte superior). Los días de antelación se pueden cambiar en Ajustes.
- Añadir PDF a cada asignatura y extraer su texto. Si el PDF es una imagen escaneada, se aplica OCR.
- Generar resúmenes y tests de opción múltiple con un modelo local de Ollama, eligiendo el modelo desde la propia aplicación.
- Hacer los tests, corregirlos y guardar la nota.
- Consultar los resultados con estadísticas y una gráfica, filtrando por asignatura.
- Cambiar entre modo claro y oscuro.

## Tecnologías

- Java 21 y JavaFX 21 para la interfaz.
- Maven para compilar y gestionar las dependencias.
- MySQL con JDBC para guardar los datos.
- Apache PDFBox para leer los PDF y Tess4J (Tesseract) para el OCR.
- Ollama (modelo llama3.2) para la parte de inteligencia artificial, usando su API HTTP.
- Gson para leer las respuestas en JSON.
- jpackage para generar el ejecutable.

## Requisitos

- JDK 21 y Maven, solo si se quiere compilar el código.
- MySQL en marcha. La base de datos y las tablas se crean solas al arrancar.
- Ollama con un modelo instalado: `ollama pull llama3.2`.
- Para el OCR en Windows, Microsoft Visual C++ Redistributable 2015-2022 (x64).

## Cómo ejecutarlo

Desde la carpeta del proyecto:

    mvn javafx:run

La primera vez, si MySQL pide contraseña, se abre la ventana de Ajustes para escribirla. La configuración se guarda en `C:\Users\<usuario>\.turboexam\config.properties`. La contraseña queda ahí en texto plano, dentro de la carpeta del usuario.

Las variables de entorno de la versión anterior (`TURBOEXAM_DB_*`, `OLLAMA_MODEL`, `OLLAMA_URL`) se siguen aceptando como valores por defecto.

## OCR

Para usarlo hay que ir a Ajustes, apartado OCR, y pulsar "Descargar datos de idioma" (hace falta Internet, solo la primera vez). Después, si un PDF no tiene texto, la aplicación lo lee con OCR automáticamente, hasta un máximo de 80 páginas. Es más lento que leer un PDF normal y el resultado depende de la calidad del escaneo.

## Generar el ejecutable

El script `crear-instalador.bat` compila el proyecto y crea el ejecutable con jpackage en la carpeta `dist`.

- Con WiX Toolset 3.x instalado se genera un instalador `.exe`.
- Sin WiX, el script crea una versión portable en `dist\TurboExam`, con `TurboExam.exe` dentro. Es la que he usado para la entrega.

El ejecutable incluye Java, pero MySQL y Ollama hay que instalarlos aparte.

## Estructura del código

- `config`: configuración guardada en un archivo.
- `model`: clases de datos (asignaturas, exámenes, documentos, preguntas, resultados).
- `db`: conexión a MySQL y consultas.
- `service`: lectura de PDF, OCR y comunicación con Ollama.
- `ui`: pantallas y formularios de JavaFX.
- `resources`: hoja de estilos, icono y script SQL.

Las tareas largas (leer un PDF, hacer OCR, llamar a la IA) se ejecutan en hilos aparte para que la interfaz no se quede bloqueada.

## Limitaciones

- Los resúmenes y las preguntas los genera un modelo pequeño que funciona en local, así que puede equivocarse. Hay que tomarlos como material de práctica.
- No hay usuarios ni contraseña de acceso a la aplicación, ni sincronización entre equipos.
- El OCR y el script de instalación de requisitos no los he podido probar en tantos equipos como el resto de la aplicación.
