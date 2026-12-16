package stylist.model;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.Locale;

public record Prenda(int id, String sku, String nombre, String seccion, String categoria, String color,
              String talla, String sistema, String material, Integer pecho, Integer cintura,
              Integer cadera, Integer largo, Integer entrepierna, Integer ancho, Integer fondo,
              BigDecimal precio, String moneda, int stock, String tipoPrenda, String imagenUrl, String atributos) {
    public String tipo() {
        if (tipoPrenda != null && !tipoPrenda.isBlank()) {
            return switch (tipoPrenda.toLowerCase(Locale.ROOT)) {
                case "abrigo", "bolso", "accesorio" -> "Accesorio";
                case "superior", "parte superior" -> "Superior";
                case "inferior", "parte inferior" -> "Inferior";
                case "vestido", "prenda unica" -> "Vestido";
                default -> tipoPrenda;
            };
        }
        String categoriaNormalizada = Normalizer.normalize(
            categoria == null ? "" : categoria.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
            .replaceAll("\\p{M}+", "");
        if (categoriaNormalizada.contains("pantalon") || categoriaNormalizada.contains("jean") ||
            categoriaNormalizada.contains("vaquero") || categoriaNormalizada.contains("falda") ||
            categoriaNormalizada.contains("short")) return "Inferior";
        if (categoriaNormalizada.contains("vestid")) return "Vestido";
        if (categoriaNormalizada.contains("chaquet") || categoriaNormalizada.contains("abrigo") ||
            categoriaNormalizada.contains("bolso") || categoriaNormalizada.contains("mochila") ||
            categoriaNormalizada.contains("accesorio") || categoriaNormalizada.contains("cinturon") ||
            categoriaNormalizada.contains("gorra") || categoriaNormalizada.contains("sombrero") ||
            categoriaNormalizada.contains("zapato") || categoriaNormalizada.contains("calzado") ||
            categoriaNormalizada.contains("sandalia") || categoriaNormalizada.contains("bota") ||
            categoriaNormalizada.contains("bufanda") || categoriaNormalizada.contains("guante") ||
            categoriaNormalizada.contains("joya") || categoriaNormalizada.contains("collar") ||
            categoriaNormalizada.contains("arete") || categoriaNormalizada.contains("reloj")) return "Accesorio";
        return "Superior";
    }

    public String descripcion() {
        String base = String.join(" · ", nombre, categoria, color, material, seccion);
        return atributos == null || atributos.isBlank() ? base : base + " · " + atributos;
    }
}
