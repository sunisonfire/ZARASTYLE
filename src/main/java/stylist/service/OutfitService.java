package stylist.service;

import stylist.dto.request.CambioDtoRequest;
import stylist.dto.request.PerfilDtoRequest;
import stylist.dto.response.DisponibilidadDtoResponse;
import stylist.dto.response.OutfitDtoResponse;

import java.util.List;

public interface OutfitService {
    OutfitDtoResponse generar(PerfilDtoRequest perfil);

    OutfitDtoResponse cambiar(CambioDtoRequest cambio);

    DisponibilidadDtoResponse revisar(List<Integer> ids);
}
