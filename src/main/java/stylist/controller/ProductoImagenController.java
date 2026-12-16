package stylist.controller;

import org.springframework.core.io.FileSystemResource;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import stylist.service.ProductoImagenService;

@RestController
public class ProductoImagenController {
    private final ProductoImagenService imagenes;

    public ProductoImagenController(ProductoImagenService imagenes) {
        this.imagenes = imagenes;
    }

    @GetMapping("/media/{imageId}")
    public ResponseEntity<FileSystemResource> imagen(@PathVariable Long imageId) {
        var stored = imagenes.obtenerArchivo(imageId);
        return ResponseEntity.ok()
            .contentType(MediaType.parseMediaType(stored.contentType()))
            .body(new FileSystemResource(stored.path()));
    }

    @DeleteMapping("/api/admin/imagenes/{imageId}")
    public ResponseEntity<Void> eliminar(@PathVariable Long imageId) {
        imagenes.eliminar(imageId);
        return ResponseEntity.noContent().build();
    }
}