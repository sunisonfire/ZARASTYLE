package stylist.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record ProductoAdminDtoResponse(
    Long id,
    String nombre,
    String seccion,
    String categoria,
    String tipoPrenda,
    String material,
    String corte,
    String patron,
    String estilo,
    String descripcion,
    boolean activo,
    List<Colorway> colores,
    List<String> etiquetas
) {
    public record Colorway(
        Long id,
        String color,
        String familiaColor,
        String hexadecimal,
        String temperatura,
        String patron,
        String descripcion,
        boolean activo,
        List<Variante> variantes
    ) {}

    public record Variante(
        Long id,
        String sku,
        String talla,
        String sistemaTalla,
        BigDecimal precio,
        String moneda,
        int stock,
        boolean activo,
        Medidas medidas
    ) {}

    public record Medidas(
        BigDecimal pecho,
        BigDecimal cintura,
        BigDecimal cadera,
        BigDecimal largo,
        BigDecimal entrepierna,
        BigDecimal hombros,
        BigDecimal ancho,
        BigDecimal fondo,
        String notas
    ) {}
}