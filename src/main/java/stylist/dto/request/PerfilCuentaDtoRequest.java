package stylist.dto.request;

import java.math.BigDecimal;
import java.util.List;

public record PerfilCuentaDtoRequest(
    BigDecimal estatura,
    BigDecimal pecho,
    BigDecimal cintura,
    BigDecimal cadera,
    String tallaSuperior,
    String tallaInferior,
    String sistemaTalla,
    String tonoPiel,
    String tipoCuerpo,
    String subtono,
    String colorimetria,
    List<String> coloresPreferidos,
    List<String> coloresEvitados,
    List<String> estilosPreferidos,
    List<String> prendasEvitadas,
    BigDecimal presupuestoMinimo,
    BigDecimal presupuestoMaximo,
    String monedaPresupuesto,
    String ajuste,
    String notas
) {}
