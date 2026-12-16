package stylist.service;

import stylist.dto.response.PrendaDtoResponse;

import java.util.List;

public interface CatalogoService {
    List<PrendaDtoResponse> listar();

    void registrarOpinion(Boolean util);

    boolean geminiConfigurado();
}
