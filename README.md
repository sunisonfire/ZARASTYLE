# ZaraStylis

Asistente académico de recomendaciones de moda. El proyecto utiliza Java 17, Spring Boot, JDBC, PostgreSQL con pgvector y una interfaz HTML, CSS y JavaScript servida desde Spring Boot.

El catálogo de demostración se importa desde `catalogo.csv` cuando la tabla heredada `inventario` está vacía. La interfaz actual conserva el flujo de recomendaciones existente. Las imágenes de esa interfaz siguen siendo ilustrativas; la carga de fotografías propias desde el panel administrativo está prevista para una siguiente fase. El prototipo no está conectado al inventario real de Zara ni gestiona pagos.

## Requisitos

- JDK 17 o posterior.
- Docker Desktop con Docker Compose.
- Maven (o el wrapper Maven del entorno de desarrollo).
- Una clave de Gemini es opcional para activar embeddings y explicaciones generadas.

## Iniciar PostgreSQL y pgvector

Desde la raíz del repositorio:

```bash
docker compose up -d --wait
```

El servicio crea la base `stylist`, el usuario `stylist` y expone PostgreSQL en `127.0.0.1:5433`. Los datos persisten en el volumen Docker `postgres-data`.

La imagen `pgvector/pgvector:pg16` incluye la extensión pgvector. El archivo `src/main/resources/schema.sql` activa la extensión y crea las tablas del catálogo heredado, embeddings, cuentas, perfiles, productos, variaciones, tallas, medidas, imágenes y etiquetas.

## Ejecutar Spring Boot

Abre el proyecto como Maven en IntelliJ, selecciona un JDK 17 o posterior y ejecuta `stylist.StylistApplication`.

También puedes usar:

```bash
mvn spring-boot:run
```

Abre [http://localhost:3000](http://localhost:3000).

La conexión predeterminada está definida en `application.properties`. Puedes cambiarla con estas variables de entorno:

| Variable | Valor predeterminado |
| --- | --- |
| `DB_URL` | `jdbc:postgresql://127.0.0.1:5433/stylist` |
| `DB_USER` | `stylist` |
| `DB_PASSWORD` | `stylist-demo` |
| `PORT` | `3000` |

En el primer arranque Spring ejecuta `schema.sql`; después `CatalogoInitializer` importa el CSV si `inventario` está vacío. El script usa `CREATE TABLE IF NOT EXISTS`, por lo que no elimina tablas existentes. Esta preparación de esquema no importa automáticamente los datos que estuvieran guardados en una antigua instalación H2 o MySQL: esa migración debe hacerse aparte antes de retirar la base anterior.

## Configurar Gemini

Define `GEMINI_API_KEY` en las variables de entorno del proceso que ejecuta Spring Boot. Opcionalmente puedes configurar:

| Variable | Valor predeterminado |
| --- | --- |
| `GEMINI_EMBEDDING_MODEL` | `gemini-embedding-001` |
| `GEMINI_CHAT_MODEL` | `gemini-3.5-flash-lite` |

El modelo de embeddings debe admitir las tareas de recuperación utilizadas por el cliente y generar vectores de 768 dimensiones. Sin una clave válida, el motor de términos y las reglas del catálogo siguen disponibles; no se generan embeddings ni explicaciones con Gemini.

## Arquitectura

| Paquete | Responsabilidad |
| --- | --- |
| `controller` | Endpoints HTTP. |
| `dto/request`, `dto/response` | Datos de entrada y salida de la API. |
| `service`, `service/impl` | Reglas de catálogo, búsqueda y recomendación. |
| `repository` | Consultas PostgreSQL mediante JDBC. |
| `model` | Modelos de prendas y embeddings. |
| `mapper` | Conversión del modelo a DTO. |
| `integration` | Cliente REST de Gemini. |
| `config`, `exception` | Inicialización y manejo de errores. |
| `src/main/resources/static` | Interfaz web actual. |

## Búsqueda híbrida

La recomendación combina dos mecanismos independientes:

1. **Búsqueda semántica:** Gemini genera embeddings para las descripciones de las prendas y para la consulta. Se almacenan en columnas `vector(768)` y PostgreSQL calcula similitud coseno con el operador `<=>`.
2. **Búsqueda por términos:** el motor inspirado en el ejercicio de clase normaliza el texto, elimina stopwords, construye el vocabulario de la consulta y del catálogo, cuenta frecuencias y compara vectores mediante coseno.

Cuando Gemini está disponible, las puntuaciones se combinan dando un 70 % a la similitud semántica y un 30 % a la similitud por términos. Si Gemini no está configurado o falla temporalmente, la recomendación puede continuar con el motor léxico y las reglas Java.

Los filtros duros —stock, presupuesto, sección, material y medidas— se aplican antes de ordenar las coincidencias. Gemini no determina el stock ni inventa atributos de las fichas.

## Esquema de datos en evolución

El esquema conserva temporalmente `inventario`, `embedding` y `opinion` para que el recomendador actual siga funcionando mientras se incorpora el catálogo normalizado:

- `products`: información general de cada prenda.
- `product_colorways`: colores y patrones disponibles.
- `product_variants`: SKU, talla, precio y stock por variante.
- `variant_measurements`: medidas de la prenda por talla.
- `product_images`: rutas de fotografías asociadas al producto.
- `product_embeddings`: vectores semánticos de las variaciones de color.
- `app_user` y `user_profile`: estructura inicial para cuentas y perfiles.

Las tablas nuevas son la base del panel de administración y la persistencia de perfiles, pero esos flujos todavía no están conectados a la interfaz. La carga local de imágenes y la autenticación se implementarán en fases posteriores.

## Alcance y seguridad

Este repositorio es un prototipo académico. No utiliza el catálogo real, el stock ni los sistemas internos de Zara. Los datos corporales y de colorimetría son opcionales y no deben utilizarse como restricciones absolutas. No se deben subir claves API, contraseñas ni fotografías privadas al repositorio.
