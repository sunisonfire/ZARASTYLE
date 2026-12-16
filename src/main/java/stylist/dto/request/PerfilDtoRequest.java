package stylist.dto.request;

import java.math.BigDecimal;
import java.util.List;

public record PerfilDtoRequest(String solicitud, String ocasion, String seccion, String ajuste, BigDecimal presupuesto,
              Integer pecho, Integer cintura, Integer cadera, Integer estatura,
              String tallaSuperior, String tallaInferior, List<String> excluir, String material, int variante, String moneda) {}
