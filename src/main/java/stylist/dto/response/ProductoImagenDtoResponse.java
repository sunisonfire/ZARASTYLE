package stylist.dto.response;

public record ProductoImagenDtoResponse(
    Long id,
    String url,
    String nombreOriginal,
    String tipoContenido,
    long bytes,
    boolean principal
) {}