package stylist.controller;

import org.springframework.web.bind.annotation.*;
import stylist.dto.request.CambioDtoRequest;
import stylist.dto.request.CestaDtoRequest;
import stylist.dto.request.PerfilDtoRequest;
import stylist.dto.request.SeleccionDtoRequest;
import stylist.dto.response.DisponibilidadDtoResponse;
import stylist.dto.response.OutfitDtoResponse;
import stylist.service.OutfitService;

@RestController
@RequestMapping("/api")
public class OutfitController {
    private final OutfitService outfits;

    public OutfitController(OutfitService outfits) {
        this.outfits = outfits;
    }

    @PostMapping("/conjuntos")
    public OutfitDtoResponse generar(@RequestBody PerfilDtoRequest perfil) {
        return outfits.generar(perfil);
    }

    @PostMapping("/cesta/completar")
    public OutfitDtoResponse completarCesta(@RequestBody CestaDtoRequest cesta) {
        return outfits.completarCesta(cesta);
    }

    @PostMapping("/cambios")
    public OutfitDtoResponse cambio(@RequestBody CambioDtoRequest cambio) {
        return outfits.cambiar(cambio);
    }

    @PostMapping("/disponibilidad")
    public DisponibilidadDtoResponse disponibilidad(@RequestBody SeleccionDtoRequest seleccion) {
        return outfits.revisar(seleccion.ids());
    }
}
