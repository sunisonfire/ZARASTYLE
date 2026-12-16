package stylist.dto.request;

import java.util.List;

public record CambioDtoRequest(PerfilDtoRequest perfil, List<Integer> ids, Integer cambiar, List<Integer> omitidos) {}
