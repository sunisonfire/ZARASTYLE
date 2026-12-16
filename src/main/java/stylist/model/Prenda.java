package stylist.model;

import java.math.BigDecimal;

public record Prenda(int id, String sku, String nombre, String seccion, String categoria, String color,
              String talla, String sistema, String material, Integer pecho, Integer cintura,
              Integer cadera, Integer largo, Integer entrepierna, Integer ancho, Integer fondo,
              BigDecimal precio, String moneda, int stock, String tipoPrenda, String imagenUrl, String atributos) {
    public String tipo() {
        if (tipoPrenda != null && !tipoPrenda.isBlank()) return tipoPrenda;
        return switch (categoria) {
            case "Pantalones y vaqueros", "Faldas" -> "Inferior";
            case "Vestidos" -> "Vestido";
            case "Chaquetas y abrigos" -> "Abrigo";
            case "Bolsos y mochilas" -> "Bolso";
            default -> "Superior";
        };
    }

    public String descripcion() {
        String base = String.join(" · ", nombre, categoria, color, material, seccion);
        return atributos == null || atributos.isBlank() ? base : base + " · " + atributos;
    }
}
