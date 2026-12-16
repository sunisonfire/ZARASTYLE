package stylist.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import stylist.dto.response.ProductoImagenDtoResponse;
import stylist.service.ProductoImagenService;

import java.util.List;

@RestController
@RequestMapping("/api/admin/productos/{productId}/imagenes")
public class ProductoImagenAdminController {
    private final ProductoImagenService imagenes;

    public ProductoImagenAdminController(ProductoImagenService imagenes) {
        this.imagenes = imagenes;
    }

    @GetMapping
    public List<ProductoImagenDtoResponse> listar(@PathVariable Long productId) {
        return imagenes.listar(productId);
    }

    @PostMapping(consumes = "multipart/form-data")
    public ResponseEntity<ProductoImagenDtoResponse> subir(
            @PathVariable Long productId,
            @RequestPart("file") MultipartFile file,
            @RequestParam(defaultValue = "false") boolean principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(imagenes.guardar(productId, file, principal));
    }
}