package stylist.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import stylist.dto.request.ProductoAdminDtoRequest;
import stylist.dto.response.ProductoAdminDtoResponse;
import stylist.repository.ProductoAdminRepository;

import java.util.List;

@Service
public class ProductoAdminService {
    private final ProductoAdminRepository repository;
    private final ProductoImagenService imagenes;

    public ProductoAdminService(ProductoAdminRepository repository, ProductoImagenService imagenes) {
        this.repository = repository;
        this.imagenes = imagenes;
    }

    public List<ProductoAdminDtoResponse> listar() {
        return repository.listar();
    }

    public ProductoAdminDtoResponse buscar(Long id) {
        return repository.buscar(id)
            .orElseThrow(() -> new IllegalArgumentException("No existe un producto con ese identificador."));
    }

    @Transactional
    public ProductoAdminDtoResponse crear(ProductoAdminDtoRequest request) {
        validar(request);
        return repository.buscar(repository.crear(request))
            .orElseThrow(() -> new IllegalStateException("No fue posible recuperar el producto creado."));
    }

    @Transactional
    public ProductoAdminDtoResponse actualizar(Long id, ProductoAdminDtoRequest request) {
        validar(request);
        buscar(id);
        repository.actualizar(id, request);
        return buscar(id);
    }

    @Transactional
    public void eliminar(Long id) {
        buscar(id);
        imagenes.eliminarDeProducto(id);
        repository.eliminar(id);
    }

    private void validar(ProductoAdminDtoRequest request) {
        if (request == null) throw new IllegalArgumentException("Debes enviar los datos del producto.");
        requerido(request.nombre(), "El nombre");
        requerido(request.seccion(), "La sección");
        requerido(request.categoria(), "La categoría");
        if (request.tipoPrenda() != null &&
            !java.util.Set.of("Superior", "Inferior", "Accesorio", "Vestido", "Abrigo", "Bolso").contains(request.tipoPrenda()))
            throw new IllegalArgumentException("El tipo de prenda debe ser Superior, Inferior, Accesorio o Vestido.");

        if (request.colores() == null || request.colores().isEmpty())
            throw new IllegalArgumentException("Agrega al menos una variación de color.");
        for (var color : request.colores()) {
            if (color == null) throw new IllegalArgumentException("Hay una variación de color vacía.");
                requerido(color.color(), "El nombre del color");
                if (color.hexadecimal() != null && !color.hexadecimal().matches("#[0-9A-Fa-f]{6}"))
                    throw new IllegalArgumentException("El color HEX debe tener el formato #RRGGBB.");
                if (color.variantes() == null || color.variantes().isEmpty())
                    throw new IllegalArgumentException("Cada color debe tener al menos una talla o variante.");
                for (var variant : color.variantes()) {
                    if (variant == null) throw new IllegalArgumentException("Hay una variante vacía.");
                    requerido(variant.sku(), "El SKU");
                    requerido(variant.talla(), "La talla");
                    if (variant.precio() == null || variant.precio().signum() < 0)
                        throw new IllegalArgumentException("El precio debe ser un número igual o mayor que cero.");
                    if (variant.stock() != null && variant.stock() < 0)
                        throw new IllegalArgumentException("El stock no puede ser negativo.");
                    if (variant.moneda() != null && !java.util.Set.of("COP", "EUR").contains(variant.moneda()))
                        throw new IllegalArgumentException("La moneda de la variante debe ser COP o EUR.");
                }
        }
        if (request.etiquetas() != null && request.etiquetas().stream().anyMatch(tag -> tag != null && tag.length() > 60))
            throw new IllegalArgumentException("Cada etiqueta debe tener máximo 60 caracteres.");
    }

    private void requerido(String value, String field) {
        if (value == null || value.isBlank())
            throw new IllegalArgumentException(field + " es obligatorio.");
    }
}