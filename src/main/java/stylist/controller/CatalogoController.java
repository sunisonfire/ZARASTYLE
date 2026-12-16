package stylist.controller;

import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import stylist.dto.request.OpinionDtoRequest;
import stylist.dto.response.PrendaDtoResponse;
import stylist.service.CatalogoService;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class CatalogoController {
    private final CatalogoService catalogo;

    public CatalogoController(CatalogoService catalogo) {
        this.catalogo = catalogo;
    }

    @GetMapping("/catalogo")
    public List<PrendaDtoResponse> catalogo() {
        return catalogo.listar();
    }

    @GetMapping("/estado")
    public Map<String, Boolean> estado() {
        return Map.of("geminiConfigurado", catalogo.geminiConfigurado());
    }

    @PostMapping("/opiniones")
    public ResponseEntity<Void> opinion(@RequestBody OpinionDtoRequest opinion) {
        catalogo.registrarOpinion(opinion.util());
        return ResponseEntity.noContent().build();
    }
}
