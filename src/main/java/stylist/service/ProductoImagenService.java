package stylist.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;
import stylist.dto.response.ProductoImagenDtoResponse;
import stylist.repository.ProductoAdminRepository;
import stylist.repository.ProductoImagenRepository;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;
import java.util.Iterator;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.UUID;

@Service
public class ProductoImagenService {
    private static final long MAX_BYTES = 8L * 1024 * 1024;
    private final Path uploadRoot;
    private final ProductoAdminRepository productos;
    private final ProductoImagenRepository imagenes;

    public ProductoImagenService(
            @Value("${stylist.upload-dir:.stylist/uploads}") String uploadDir,
            ProductoAdminRepository productos,
            ProductoImagenRepository imagenes) {
        this.uploadRoot = Path.of(uploadDir).toAbsolutePath().normalize();
        this.productos = productos;
        this.imagenes = imagenes;
    }

    public List<ProductoImagenDtoResponse> listar(Long productId) {
        productos.buscar(productId);
        return imagenes.listar(productId);
    }

    public ProductoImagenDtoResponse guardar(Long productId, MultipartFile file, boolean principal) {
        productos.buscar(productId);
        validar(file);

        String contentType = file.getContentType();
        String extension = "image/png".equals(contentType) ? ".png" : ".jpg";
        String relativePath = productId + "/" + UUID.randomUUID() + extension;
        Path destination = uploadRoot.resolve(relativePath).normalize();
        if (!destination.startsWith(uploadRoot)) throw new IllegalArgumentException("Ruta de archivo no válida.");

        try {
            Files.createDirectories(destination.getParent());
            file.transferTo(destination);
            Long imageId;
            try {
                imageId = imagenes.guardar(productId, relativePath,
                    nombreSeguro(file.getOriginalFilename()), contentType, file.getSize(), principal);
            } catch (RuntimeException error) {
                Files.deleteIfExists(destination);
                throw error;
            }
            return imagenes.buscar(imageId)
                .map(this::aDto)
                .orElseThrow(() -> new IllegalStateException("No fue posible recuperar la imagen."));
        } catch (IOException error) {
            throw new IllegalArgumentException("No fue posible guardar la imagen en el almacenamiento local.");
        }
    }

    public StoredImage obtenerArchivo(Long imageId) {
        var image = imagenes.buscar(imageId)
            .orElseThrow(() -> new IllegalArgumentException("No existe esa imagen."));
        Path path = uploadRoot.resolve(image.storagePath()).normalize();
        if (!path.startsWith(uploadRoot) || !Files.isRegularFile(path))
            throw new IllegalArgumentException("El archivo de imagen no está disponible.");
        return new StoredImage(path, image.contentType());
    }

    public void eliminarDeProducto(Long productId) {
        for (var image : imagenes.listarGuardadas(productId)) eliminar(image.id());
    }

    public void eliminar(Long imageId) {
        var image = imagenes.buscar(imageId)
            .orElseThrow(() -> new IllegalArgumentException("No existe esa imagen."));
        imagenes.eliminar(imageId);
        try {
            Path path = uploadRoot.resolve(image.storagePath()).normalize();
            if (path.startsWith(uploadRoot)) Files.deleteIfExists(path);
        } catch (IOException ignored) {
            // La referencia se elimina de la base de datos; el archivo puede limpiarse manualmente.
        }
    }

    private void validar(MultipartFile file) {
        if (file == null || file.isEmpty()) throw new IllegalArgumentException("Selecciona una imagen.");
        if (file.getSize() > MAX_BYTES) throw new IllegalArgumentException("La imagen no puede superar 8 MB.");
        String type = file.getContentType();
        if (!"image/png".equals(type) && !"image/jpeg".equals(type))
            throw new IllegalArgumentException("Solo se permiten imágenes PNG o JPEG.");

        try (var input = file.getInputStream(); ImageInputStream imageInput = ImageIO.createImageInputStream(input)) {
            if (imageInput == null) throw new IllegalArgumentException("El archivo de imagen no es válido.");
            Iterator<ImageReader> readers = ImageIO.getImageReaders(imageInput);
            if (!readers.hasNext()) throw new IllegalArgumentException("El archivo no contiene una imagen válida.");

            ImageReader reader = readers.next();
            try {
                reader.setInput(imageInput, true, true);
                String format = reader.getFormatName().toLowerCase();
                boolean formatMatches = "image/png".equals(type) ? format.equals("png")
                    : format.equals("jpeg") || format.equals("jpg");
                long pixels = (long) reader.getWidth(0) * reader.getHeight(0);
                if (!formatMatches) throw new IllegalArgumentException("El contenido no coincide con el formato declarado.");
                if (pixels > 30_000_000L)
                    throw new IllegalArgumentException("La imagen no puede superar los 30 megapíxeles.");
            } finally {
                reader.dispose();
            }
        } catch (IOException error) {
            throw new IllegalArgumentException("No fue posible leer el archivo de imagen.");
        }
    }

    private String nombreSeguro(String name) {
        if (name == null || name.isBlank()) return "imagen";
        String baseName = name.replace("\\", "/");
        baseName = baseName.substring(baseName.lastIndexOf('/') + 1);
        String clean = baseName.replaceAll("[^a-zA-Z0-9._-]", "_");
        return clean.length() > 255 ? clean.substring(clean.length() - 255) : clean;
    }

    private ProductoImagenDtoResponse aDto(ProductoImagenRepository.ImagenGuardada image) {
        return new ProductoImagenDtoResponse(image.id(), "/media/" + image.id(), image.originalName(),
            image.contentType(), image.size(), image.primary());
    }

    public record StoredImage(Path path, String contentType) {}
}