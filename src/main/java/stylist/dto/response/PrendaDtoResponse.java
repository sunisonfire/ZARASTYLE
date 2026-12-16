package stylist.dto.response;

import java.math.BigDecimal;

public record PrendaDtoResponse(int id, String sku, String nombre, String seccion, String categoria, String color,
              String talla, String sistema, String material, Integer pecho, Integer cintura,
              Integer cadera, Integer largo, Integer entrepierna, Integer ancho, Integer fondo,
              BigDecimal precio, String moneda, int stock, String imagenUrl) {}
