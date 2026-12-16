package stylist.service.impl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import stylist.dto.request.CestaDtoRequest;
import stylist.dto.request.PerfilDtoRequest;
import stylist.model.Prenda;
import stylist.repository.CatalogoRepository;
import stylist.mapper.PrendaMapper;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class OutfitServiceImplTest {
    private CatalogoRepository catalogo;
    private BusquedaSemantica gemini;
    private MotorFrecuencia motor;
    private OutfitServiceImpl servicio;

    @BeforeEach
    void preparar() {
        catalogo = mock(CatalogoRepository.class);
        gemini = mock(BusquedaSemantica.class);
        motor = mock(MotorFrecuencia.class);
        when(gemini.disponible()).thenReturn(false);
        servicio = new OutfitServiceImpl(catalogo, gemini, motor, new PrendaMapper());
    }

    @Test
    void completaCestaQueSoloTieneAccesoriosConSuperiorEInferior() {
        Prenda bolso = prenda(1, "Bolso", "Bolso", "Única", "Accesorio", "Negro", 20000, null);
        Prenda camisa = prenda(2, "Camisa", "Camisa", "M", "Superior", "Blanco", 50000, null);
        Prenda pantalon = prenda(3, "Pantalón", "Pantalón", "M", "Inferior", "Azul", 60000, null);
        when(catalogo.listar()).thenReturn(List.of(bolso, camisa, pantalon));

        var resultado = servicio.completarCesta(new CestaDtoRequest(perfil(200000), List.of(1)));

        assertEquals(3, resultado.piezas().size());
        assertTrue(contiene(resultado, 1));
        assertTrue(contiene(resultado, 2));
        assertTrue(contiene(resultado, 3));
    }

    @Test
    void completaCestaConSoloParteSuperior() {
        Prenda camisa = prenda(1, "Camisa", "Camisa", "M", "Superior", "Blanco", 50000, null);
        Prenda pantalon = prenda(2, "Pantalón", "Pantalón", "M", "Inferior", "Azul", 60000, null);
        when(catalogo.listar()).thenReturn(List.of(camisa, pantalon));

        var resultado = servicio.completarCesta(new CestaDtoRequest(perfil(150000), List.of(1)));

        assertEquals(2, resultado.piezas().size());
        assertTrue(contiene(resultado, 1));
        assertTrue(contiene(resultado, 2));
    }

    @Test
    void completaCestaConSoloParteInferior() {
        Prenda pantalon = prenda(1, "Pantalón", "Pantalón", "M", "Inferior", "Azul", 60000, null);
        Prenda camisa = prenda(2, "Camisa", "Camisa", "M", "Superior", "Blanco", 50000, null);
        when(catalogo.listar()).thenReturn(List.of(pantalon, camisa));

        var resultado = servicio.completarCesta(new CestaDtoRequest(perfil(150000), List.of(1)));

        assertEquals(2, resultado.piezas().size());
        assertTrue(contiene(resultado, 1));
        assertTrue(contiene(resultado, 2));
    }

    @Test
    void vestidoCompletaLaCestaSinExigirSuperiorEInferior() {
        Prenda vestido = prenda(1, "Vestido", "Vestido", "M", "Vestido", "Negro", 90000, null);
        Prenda camisa = prenda(2, "Camisa", "Camisa", "M", "Superior", "Blanco", 40000, null);
        when(catalogo.listar()).thenReturn(List.of(vestido, camisa));

        var resultado = servicio.completarCesta(new CestaDtoRequest(perfil(150000), List.of(1)));

        assertEquals(1, resultado.piezas().size());
        assertTrue(contiene(resultado, 1));
    }

    @Test
    void rechazaCestaCuandoNoHayPresupuestoParaLaPrendaFaltante() {
        Prenda camisa = prenda(1, "Camisa", "Camisa", "M", "Superior", "Blanco", 70000, null);
        Prenda pantalon = prenda(2, "Pantalón", "Pantalón", "M", "Inferior", "Azul", 70000, null);
        when(catalogo.listar()).thenReturn(List.of(camisa, pantalon));

        assertThrows(IllegalArgumentException.class,
            () -> servicio.completarCesta(new CestaDtoRequest(perfil(100000), List.of(1))));
    }

    @Test
    void priorizaLaTallaExactaYAdmiteUnaTallaMenorEnPrendaOversize() {
        Prenda oversize = prenda(1, "Camisa amplia", "Camisa", "S", "Superior", "Blanco", 50000, "corte oversize");
        Prenda exacta = prenda(2, "Camisa regular", "Camisa", "M", "Superior", "Negro", 50000, "corte regular");
        Prenda pantalon = prenda(3, "Pantalón", "Pantalón", "M", "Inferior", "Azul", 50000, null);
        when(catalogo.listar()).thenReturn(List.of(oversize, exacta, pantalon));

        var resultado = servicio.generar(perfil(200000));

        assertTrue(contiene(resultado, 2), "Debe priorizar la talla exacta.");
        assertFalse(contiene(resultado, 1), "La opción oversize inferior no debe desplazar a la talla exacta.");
    }

    private PerfilDtoRequest perfil(int presupuesto) {
        return new PerfilDtoRequest("", null, "Mujer", "Regular", BigDecimal.valueOf(presupuesto),
            null, null, null, null, "M", "M", List.of(), null, 0, "COP");
    }

    private Prenda prenda(int id, String nombre, String categoria, String talla, String tipo,
                          String color, int precio, String atributos) {
        return new Prenda(id, "SKU-" + id, nombre, "Mujer", categoria, color, talla, "EU",
            "Algodón", null, null, null, null, null, null, null,
            BigDecimal.valueOf(precio), "COP", 5, tipo, null, atributos);
    }

    private boolean contiene(stylist.dto.response.OutfitDtoResponse resultado, int id) {
        return resultado.piezas().stream().anyMatch(pieza -> pieza.prenda().id() == id);
    }
}
