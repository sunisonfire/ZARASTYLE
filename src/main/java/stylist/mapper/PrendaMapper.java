package stylist.mapper;

import org.springframework.stereotype.Component;
import stylist.dto.response.PrendaDtoResponse;
import stylist.model.Prenda;

@Component
public class PrendaMapper {
    public PrendaDtoResponse aDto(Prenda prenda) {
        return new PrendaDtoResponse(
            prenda.id(), prenda.sku(), prenda.nombre(), prenda.seccion(), prenda.categoria(), prenda.color(),
            prenda.talla(), prenda.sistema(), prenda.material(), prenda.pecho(), prenda.cintura(),
            prenda.cadera(), prenda.largo(), prenda.entrepierna(), prenda.ancho(), prenda.fondo(),
            prenda.precio(), prenda.moneda(), prenda.stock(), prenda.imagenUrl()
        );
    }
}
