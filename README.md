# ZaraStylis

Asistente académico de recomendaciones de moda. El proyecto utiliza Java 17, Spring Boot, JDBC, PostgreSQL con pgvector y una interfaz HTML, CSS y JavaScript servida desde Spring Boot.

El catálogo de demostración se importa desde `catalogo.csv` cuando la tabla heredada `inventario` está vacía y funciona como respaldo inicial. En cuanto existe al menos un producto en el catálogo administrado, las recomendaciones y la vista de catálogo utilizan exclusivamente ese catálogo normalizado para no mezclar existencias simuladas con productos reales. La interfaz comienza en una cesta de compra del propio prototipo: permite añadir hasta cuatro productos del catálogo y solicitar prendas complementarias sin reemplazar las que ya se eligieron. La cesta vive en memoria durante la sesión del navegador; todavía no está conectada a la cesta privada de Zara ni a una extensión del navegador. El catálogo normalizado cuenta con API CRUD protegida y un panel administrativo integrado. Las fotografías subidas desde el panel se almacenan en el sistema de archivos local, fuera de Git. El prototipo no está conectado al inventario real de Zara ni gestiona pagos.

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
| `ADMIN_USERNAME` | `admin` |
| `ADMIN_PASSWORD` | Sin valor predeterminado; debe configurarse |
| `STYLIST_UPLOAD_DIR` | `.stylist/uploads` |

En el primer arranque Spring ejecuta `schema.sql`; después `CatalogoInitializer` importa el CSV si `inventario` está vacío. El script usa `CREATE TABLE IF NOT EXISTS`, por lo que no elimina tablas existentes. Esta preparación de esquema no importa automáticamente los datos que estuvieran guardados en una antigua instalación H2 o MySQL: esa migración debe hacerse aparte antes de retirar la base anterior.

## Administración del catálogo

Abre [http://localhost:3000/admin.html](http://localhost:3000/admin.html). El panel utiliza HTTP Basic con rol `ADMIN`; configura las credenciales antes de iniciar Spring Boot:

**PowerShell**
```powershell
$env:ADMIN_USERNAME="admin"
$env:ADMIN_PASSWORD="una-clave-larga-y-unica"
mvn spring-boot:run
```

**Linux / macOS**
```bash
export ADMIN_USERNAME=admin
export ADMIN_PASSWORD='una-clave-larga-y-unica'
mvn spring-boot:run
```

Si `ADMIN_PASSWORD` está vacío, no se crea ninguna cuenta administrativa y las rutas `/api/admin/**` permanecen inaccesibles. No uses la contraseña de demostración de PostgreSQL como contraseña de administrador.

Rutas principales:
- `POST /api/cesta/completar`: recibir los IDs de la cesta y un perfil de preferencias; conserva los productos elegidos y propone prendas principales o accesorios faltantes dentro del presupuesto y stock.
- `GET /api/admin/productos`: listar productos.
- `GET /api/admin/productos/{id}`: consultar ficha completa.
- `POST /api/admin/productos`: crear producto con colores, variantes, medidas y etiquetas.
- `PUT /api/admin/productos/{id}`: reemplazar la ficha y sus variaciones.
- `DELETE /api/admin/productos/{id}`: eliminar el producto.
- `POST /api/admin/productos/{id}/imagenes`: subir una imagen PNG/JPEG (máximo 8 MB).
- `GET /api/admin/productos/{id}/imagenes`: listar fotografías.
- `GET /media/{id}`: servir una fotografía guardada localmente.
- `DELETE /api/admin/imagenes/{id}`: eliminar una fotografía.

El panel permite registrar múltiples colores y, dentro de cada color, múltiples tallas con SKU, precio, moneda, stock y medidas; también permite editar esas combinaciones. La clasificación para outfits distingue parte superior (camisas, blusas y camisetas), parte inferior (pantalones, jeans, faldas y shorts), accesorios (chaquetas, abrigos, bolsos y complementos) y vestidos como prenda única. Los outfits combinan parte superior e inferior e incluyen un accesorio cuando hay uno compatible dentro del presupuesto; pueden incorporar un segundo complemento si mejora la combinación. La búsqueda filtra por moneda COP o EUR para no comparar importes de monedas distintas. Las imágenes se guardan bajo `.stylist/uploads` (o `STYLIST_UPLOAD_DIR`), esa carpeta está excluida de Git y la fotografía principal se muestra en el catálogo y en las recomendaciones. Haz copias de seguridad de esa carpeta junto con la base de datos. En producción, sirve el panel exclusivamente mediante HTTPS.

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

Cuando Gemini está disponible, las puntuaciones se combinan dando un 70 % a la similitud semántica y un 30 % a la similitud por términos. Los productos heredados usan la tabla `embedding`; el catálogo normalizado genera un embedding por variación de color y lo guarda en `product_embeddings`, compartiendo esa señal semántica entre sus tallas. Si una ficha todavía no tiene vector, conserva la puntuación léxica. Si Gemini no está configurado o falla temporalmente, la recomendación puede continuar con el motor léxico y las reglas Java.

Los filtros duros —stock, presupuesto, sección, material y medidas— se aplican antes de ordenar las coincidencias. Gemini no determina el stock ni inventa atributos de las fichas.

## Esquema de datos en evolución

El esquema conserva temporalmente `inventario`, `embedding` y `opinion` para que el recomendador actual siga funcionando mientras se incorpora el catálogo normalizado:

- `products`: información general de cada prenda.
- `product_colorways`: colores y patrones disponibles.
- `product_variants`: SKU, talla, precio y stock por variante.
- `variant_measurements`: medidas de la prenda por talla.
- `product_images`: rutas de fotografías asociadas al producto.
- `product_embeddings`: vectores semánticos de las variaciones de color.
- `app_user` y `user_profile`: cuentas, credenciales cifradas y preferencias personales persistentes.

Las tablas nuevas del catálogo están conectadas a la API de administración. Las cuentas de cliente también están implementadas: el registro almacena contraseñas con BCrypt, el inicio de sesión utiliza una sesión del servidor y cada cliente puede guardar su perfil en `user_profile`. El perfil admite medidas corporales, tallas habituales diferenciadas para la parte superior y la inferior, tipo de cuerpo, tono y subtono de piel, estación de colorimetría, colores preferidos y evitados, estilos, prendas que evita, ajuste y presupuesto con su moneda.

Rutas de cuenta:
- `POST /api/auth/registro`: crear una cuenta.
- `POST /api/auth/login`: iniciar sesión.
- `GET /api/auth/me`: consultar la sesión actual.
- `POST /api/auth/logout`: cerrar sesión.
- `GET /api/perfil`: recuperar el perfil del usuario autenticado.
- `PUT /api/perfil`: guardar o actualizar el perfil del usuario autenticado.

La interfaz permite consultar el clima actual como señal opcional para las recomendaciones. Solo se solicita la ubicación cuando la persona pulsa `Usar clima de mi ubicación`; las coordenadas se consultan con el servicio público Open-Meteo y no se guardan en el perfil ni en la base de datos. La ubicación requiere permiso del navegador y un contexto seguro (HTTPS o localhost).

## Alcance y seguridad

Este repositorio es un prototipo académico. No utiliza el catálogo real, el stock ni los sistemas internos de Zara. Los datos corporales y de colorimetría son opcionales y no deben utilizarse como restricciones absolutas. No se deben subir claves API, contraseñas ni fotografías privadas al repositorio.
