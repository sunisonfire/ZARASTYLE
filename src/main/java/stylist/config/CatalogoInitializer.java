package stylist.config;

import org.apache.commons.csv.CSVFormat;
import org.apache.commons.csv.CSVRecord;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import stylist.model.Prenda;
import stylist.repository.CatalogoRepository;

import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;

@Component
public class CatalogoInitializer implements ApplicationRunner {
    private final CatalogoRepository catalogo;

    public CatalogoInitializer(CatalogoRepository catalogo) {
        this.catalogo = catalogo;
    }

    @Override
    @Transactional(rollbackFor = IOException.class)
    public void run(ApplicationArguments args) throws IOException {
        if (!catalogo.estaVacio()) return;

        var prendas = new ArrayList<Prenda>();
        var csv = new ClassPathResource("catalogo.csv");
        try (var reader = new InputStreamReader(csv.getInputStream(), StandardCharsets.UTF_8);
             var rows = CSVFormat.DEFAULT.builder().setHeader().setSkipHeaderRecord(true).get().parse(reader)) {
            for (CSVRecord row : rows) {
                prendas.add(new Prenda(
                    entero(row, "id_producto"), row.get("sku"), row.get("nombre_producto"), row.get("seccion"),
                    row.get("categoria"), row.get("color"), row.get("talla"), row.get("sistema_talla"),
                    row.get("material"), entero(row, "pecho_cm"), entero(row, "cintura_cm"),
                    entero(row, "cadera_cm"), entero(row, "largo_cm"), entero(row, "entrepierna_cm"),
                    entero(row, "ancho_cm"), entero(row, "fondo_cm"), new BigDecimal(row.get("precio")),
                    row.get("moneda"), entero(row, "existencias"), null, null, null
                ));
            }
        }
        catalogo.importar(prendas);
    }

    private Integer entero(CSVRecord row, String campo) {
        String valor = row.get(campo).strip();
        return valor.isEmpty() ? null : Integer.valueOf(valor);
    }
}
