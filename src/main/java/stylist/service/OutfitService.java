package stylist.service;

import stylist.dto.request.CambioDtoRequest;
import stylist.dto.request.CestaDtoRequest;
import stylist.dto.request.PerfilDtoRequest;
import stylist.dto.response.DisponibilidadDtoResponse;
import stylist.dto.response.OutfitDtoResponse;

import java.util.List;

public interface OutfitService {
    OutfitDtoResponse generar(PerfilDtoRequest perfil);

    OutfitDtoResponse cambiar(CambioDtoRequest cambio);

    OutfitDtoResponse completarCesta(CestaDtoRequest cesta);

    DisponibilidadDtoResponse revisar(List<Integer> ids);
}
