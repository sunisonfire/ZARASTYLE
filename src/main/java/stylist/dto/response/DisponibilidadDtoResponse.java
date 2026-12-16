package stylist.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record DisponibilidadDtoResponse(List<PrendaDtoResponse> prendas, BigDecimal total, boolean disponible) {}
