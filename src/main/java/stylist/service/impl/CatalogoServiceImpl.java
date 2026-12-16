package stylist.service.impl;

import org.springframework.stereotype.Service;
import stylist.dto.response.PrendaDtoResponse;
import stylist.integration.GeminiClient;
import stylist.mapper.PrendaMapper;
import stylist.repository.CatalogoRepository;
import stylist.repository.OpinionRepository;
import stylist.service.CatalogoService;

import java.util.List;

@Service
public class CatalogoServiceImpl implements CatalogoService {
    private final CatalogoRepository catalogo;
    private final OpinionRepository opiniones;
    private final PrendaMapper mapper;
    private final GeminiClient gemini;

    public CatalogoServiceImpl(CatalogoRepository catalogo, OpinionRepository opiniones, PrendaMapper mapper, GeminiClient gemini) {
        this.catalogo = catalogo;
        this.opiniones = opiniones;
        this.mapper = mapper;
        this.gemini = gemini;
    }

    @Override
    public List<PrendaDtoResponse> listar() {
        return catalogo.listar().stream().map(mapper::aDto).toList();
    }

    @Override
    public void registrarOpinion(Boolean util) {
        if (util == null) throw new IllegalArgumentException("Indica una valoración.");
        opiniones.guardar(util);
    }

    @Override
    public boolean geminiConfigurado() {
        return gemini.configurado();
    }
}
