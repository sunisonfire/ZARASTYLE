# Zara AI Stylist

Prototipo académico de un asistente de outfits. Usa Java 17+, Spring Boot, HTML, CSS, JavaScript y JDBC. Admite H2 embebida para demostraciones y MySQL 8.4 para instalaciones con servidor. El catálogo simulado contiene 120 filas del CSV proporcionado, una talla por referencia. Las fotos son ilustraciones generadas por categoría. El prototipo estima el ajuste por comparación de medidas y trabaja como invitado. La aplicación no gestiona pagos ni inventario de Zara.

## Ejecutar en IntelliJ

1. Abre la carpeta del repositorio como proyecto Maven y selecciona un JDK 17 o posterior.
2. Deja que IntelliJ descargue las dependencias la primera vez.
3. Ejecuta `stylist.StylistApplication` sin seleccionar un perfil activo.
4. Abre la aplicación en [http://localhost:3000](http://localhost:3000). Usa esa dirección para acceder al catálogo y generar outfits, porque Spring Boot sirve la página y la API.

El modo de demostración arranca H2 dentro de la aplicación, sin Docker ni un servidor de base de datos. Guarda el catálogo, las valoraciones y los embeddings en la carpeta local `.stylist/`, fuera de Git. En el primer arranque Spring crea las tablas e importa el CSV. Si ya tenías una configuración de ejecución con variables `DB_URL`, `DB_USER`, `DB_PASSWORD` o un perfil activo, retíralos de esa configuración para usar la demostración.

También puedes ejecutar `mvn spring-boot:run` si tienes Maven instalado.

## Ejecutar con MySQL

- Si usas Docker Desktop, inicia el servicio con `docker compose up -d --wait`. Si tu instalación ofrece el comando independiente, usa `docker-compose up -d --wait`.
- En IntelliJ establece `mysql` como perfil activo. Desde la terminal puedes ejecutar `mvn spring-boot:run -Dspring-boot.run.profiles=mysql`.
- El perfil usa por defecto la configuración del `compose.yaml`. Para un MySQL existente, crea una base vacía y configura `DB_URL`, `DB_USER` y `DB_PASSWORD`. Spring inicializa las tablas y carga el catálogo cuando está vacío.

## Configurar Gemini

En cualquiera de los dos modos, configura `GEMINI_API_KEY` en las variables de entorno de IntelliJ para activar embeddings y explicaciones generadas. Si falta la clave o la API falla, se aplican las reglas locales de recomendación. También puedes configurar `GEMINI_EMBEDDING_MODEL` y `GEMINI_CHAT_MODEL`. El modelo de embeddings debe admitir tareas de recuperación y vectores de 768 dimensiones.

## Arquitectura en capas

La estructura de paquetes sigue el patrón de [LogiTrack](https://github.com/dv1563927-star/LogiTrack).

| Paquete | Responsabilidad |
| --- | --- |
| `controller` | Recibe las peticiones HTTP y delega en las interfaces de servicio. |
| `dto/request`, `dto/response` | Definen los datos de entrada y salida de la API. |
| `service`, `service/impl` | Contienen los contratos de servicio y la lógica de catálogo, búsqueda y recomendación. |
| `repository` | Ejecuta las consultas y escrituras en H2 o MySQL mediante JDBC. |
| `model` | Representa las prendas y los embeddings almacenados. |
| `mapper` | Convierte prendas del modelo a respuestas de la API. |
| `integration` | Gestiona la comunicación con Gemini y las solicitudes de generación y embeddings. |
| `config`, `exception` | Inicializan el catálogo y traducen errores a respuestas HTTP. |

El flujo de una solicitud es `controller → service → repository → base de datos`. La búsqueda semántica también usa el cliente de Gemini. HTML, CSS y JavaScript se sirven desde `src/main/resources/static`.

## Cómo se produce una propuesta

- Spring Boot interpreta el presupuesto y las exclusiones habituales en español y aplica filtros de inventario, sección, composición y medidas. Los controles del formulario permiten fijar esas condiciones de manera explícita.
- Gemini vectoriza la descripción de las prendas candidatas y la solicitud de estilo. La base de datos guarda los vectores por referencia y modelo. Java compara su similitud coseno.
- Java combina una prenda superior y otra inferior, o selecciona un vestido. Según el presupuesto puede agregar un bolso o una capa exterior. La puntuación incorpora ocasión, ajuste, coincidencia semántica y colores.
- El cambio de prenda conserva las demás piezas. El botón de disponibilidad vuelve a leer precio y stock del inventario.
- A Gemini se le envían descripciones del catálogo y texto de estilo. Las medidas introducidas en los campos del formulario se procesan en Java. El perfil solo se guarda en el navegador si se activa la casilla correspondiente. Las valoraciones se registran en MySQL sin un perfil asociado.

## Guion de demostración

1. Generar un conjunto para una entrevista por menos de 100 € y excluir el negro. Revisar el total, colores y referencias.
2. Introducir pecho, cintura y cadera. Abrir la ficha de una prenda para ver las medidas del catálogo y la estimación de talla.
3. Reemplazar una pieza y verificar disponibilidad. Comprobar que las demás prendas se conservan.
4. Abrir el catálogo, desactivar «Solo disponibles» y revisar una referencia agotada.
5. Elegir un límite de 1 € y comprobar que se informa que no hay coincidencias.
