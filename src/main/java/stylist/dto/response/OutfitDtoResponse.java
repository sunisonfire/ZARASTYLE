package stylist.dto.response;

import java.math.BigDecimal;
import java.util.List;

public record OutfitDtoResponse(List<PiezaDtoResponse> piezas, BigDecimal total, String descripcion, String modo, BigDecimal limite) {}
