package stylist.dto.request;

import java.math.BigDecimal;
import java.util.List;

public record ProductoAdminDtoRequest(
    String nombre,
    String seccion,
    String categoria,
    String tipoPrenda,
    String material,
    String corte,
    String patron,
    String estilo,
    String descripcion,
    Boolean activo,
    List<ColorwayDto> colores,
    List<String> etiquetas
) {
    public record ColorwayDto(
        String color,
        String familiaColor,
        String hexadecimal,
        String temperatura,
        String patron,
        String descripcion,
        Boolean activo,
        List<VarianteDto> variantes
    ) {}

    public record VarianteDto(
        String sku,
        String talla,
        String sistemaTalla,
        BigDecimal precio,
        String moneda,
        Integer stock,
        Boolean activo,
        MedidasDto medidas
    ) {}

    public record MedidasDto(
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