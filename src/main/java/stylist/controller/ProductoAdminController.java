package stylist.controller;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import stylist.dto.request.ProductoAdminDtoRequest;
import stylist.dto.response.ProductoAdminDtoResponse;
import stylist.service.ProductoAdminService;

import java.util.List;

@RestController
@RequestMapping("/api/admin/productos")
public class ProductoAdminController {
    private final ProductoAdminService productos;

    public ProductoAdminController(ProductoAdminService productos) {
        this.productos = productos;
    }

    @GetMapping
    public List<ProductoAdminDtoResponse> listar() {
        return productos.listar();
    }

    @GetMapping("/{id}")
    public ProductoAdminDtoResponse buscar(@PathVariable Long id) {
        return productos.buscar(id);
    }

    @PostMapping
    public ResponseEntity<ProductoAdminDtoResponse> crear(@RequestBody ProductoAdminDtoRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(productos.crear(request));
    }

    @PutMapping("/{id}")
    public ProductoAdminDtoResponse actualizar(
            @PathVariable Long id, @RequestBody ProductoAdminDtoRequest request) {
        return productos.actualizar(id, request);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> eliminar(@PathVariable Long id) {
        productos.eliminar(id);
        return ResponseEntity.noContent().build();
    }
}