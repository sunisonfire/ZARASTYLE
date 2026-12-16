package stylist.service.impl;

import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import stylist.dto.request.CambioDtoRequest;
import stylist.dto.request.CestaDtoRequest;
import stylist.dto.request.PerfilDtoRequest;
import stylist.dto.response.DisponibilidadDtoResponse;
import stylist.dto.response.OutfitDtoResponse;
import stylist.dto.response.PiezaDtoResponse;
import stylist.mapper.PrendaMapper;
import stylist.model.Prenda;
import stylist.repository.CatalogoRepository;
import stylist.service.OutfitService;

@Service
public class OutfitServiceImpl implements OutfitService {
    private record Pieza(Prenda prenda, String tipo, String ajuste, String confianza, double puntuacion) {}
    private record Conjunto(List<Pieza> piezas, double puntuacion) {}
    private record Filtros(String texto, String estilo, BigDecimal limite, String moneda, Set<String> excluir, Set<String> categorias) {}

    private static final Set<String> NEUTROS = Set.of("negro", "blanco", "crema", "crudo", "marfil", "gris",
        "gris grafito", "arena", "chocolate", "azul marino");
    private static final Pattern PRESUPUESTO = Pattern.compile("(?:maximo(?: de)?|presupuesto(?: de)?|menos de|hasta|por debajo de|no mas de)\\s*([0-9]+(?:[.,][0-9]{3})*(?:[.,][0-9]{1,2})?)\\s*(€|euros?|cop|pesos?|\\$)?|([0-9]+(?:[.,][0-9]{3})*(?:[.,][0-9]{1,2})?)\\s*(€|euros?|cop|pesos?|\\$)");
    private static final Map<String, List<String>> ESTILOS = Map.of(
        "Trabajo", List.of("blazer", "camisa", "popelin", "sastre", "chino", "midi", "pinzas", "recto"),
        "Fin de semana", List.of("vaquero", "algodon", "camiseta", "polo", "denim", "punto", "mochila", "cazadora"),
        "Evento", List.of("saten", "vestido", "blazer", "drapeado", "midi", "blusa", "lino", "bolso"),
        "Viaje", List.of("mochila", "amplia", "algodon", "cazadora", "sudadera", "recto", "bandolera")
    );
    private final CatalogoRepository catalogo;
    private final BusquedaSemantica gemini;
    private final MotorFrecuencia motorFrecuencia;
    private final PrendaMapper mapper;

    public OutfitServiceImpl(CatalogoRepository catalogo, BusquedaSemantica gemini,
                             MotorFrecuencia motorFrecuencia, PrendaMapper mapper) {
        this.catalogo = catalogo;
        this.gemini = gemini;
        this.motorFrecuencia = motorFrecuencia;
        this.mapper = mapper;
    }

    private static String normal(String text) {
        return text == null ? "" : Normalizer.normalize(text.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
            .replaceAll("\\p{M}+", "").strip();
    }

    private Filtros filtros(PerfilDtoRequest p, List<Prenda> prendas) {
        validarPerfil(p);
        String texto = p.solicitud() == null ? "" : p.solicitud().strip();
        String estilo = normal(texto);
        String moneda = p.moneda() == null || p.moneda().isBlank() ? "COP" : p.moneda().toUpperCase(Locale.ROOT);
        if (!Set.of("COP", "EUR").contains(moneda))
            throw new IllegalArgumentException("La moneda debe ser COP o EUR.");
        BigDecimal limite = p.presupuesto() == null
            ? (moneda.equals("COP") ? new BigDecimal("500000") : new BigDecimal("150"))
            : p.presupuesto();
        var matcher = PRESUPUESTO.matcher(estilo);
        while (matcher.find()) {
            String cantidad = matcher.group(1) == null ? matcher.group(3) : matcher.group(1);
            String unidad = matcher.group(2) == null ? matcher.group(4) : matcher.group(2);
            boolean coincideMoneda = unidad == null || moneda.equals("EUR")
                && (unidad.equals("€") || unidad.toLowerCase(Locale.ROOT).startsWith("euro"))
                || moneda.equals("COP") && (unidad.equals("$") || unidad.equalsIgnoreCase("COP")
                    || unidad.toLowerCase(Locale.ROOT).startsWith("peso"));
            if (!coincideMoneda) continue;
            String normalizada;
            if (moneda.equals("COP")) {
                normalizada = cantidad.replaceAll("[.,]", "");
            } else if (cantidad.matches("[0-9]{1,3}(?:\\.[0-9]{3})+(?:,[0-9]{1,2})?")) {
                normalizada = cantidad.replace(".", "").replace(',', '.');
            } else {
                normalizada = cantidad.replace(',', '.');
            }
            BigDecimal otro = new BigDecimal(normalizada);
            limite = limite.min(otro);
        }
        Set<String> excluidos = p.excluir() == null ? new HashSet<>() :
            p.excluir().stream().map(OutfitServiceImpl::normal).collect(Collectors.toCollection(HashSet::new));
        Set<String> categorias = new HashSet<>();
        for (String parte : estilo.split("[,.!]")) {
            var negativas = Pattern.compile("\\b(?:sin|evita(?:r)?|excluye|no quiero)\\s+([^.;,!]+)").matcher(parte);
            while (negativas.find()) {
                String tramo = negativas.group(1);
                for (Prenda prenda : prendas) {
                    String color = normal(prenda.color());
                    String patron = color.endsWith("o")
                        ? Pattern.quote(color.substring(0, color.length() - 1)) + "[oa]s?"
                        : Pattern.quote(color) + "(?:es|s)?";
                    if (Pattern.compile("\\b" + patron + "\\b").matcher(tramo).find()) excluidos.add(color);
                }
                Map.of("vestido", "vestido", "falda", "falda", "pantalon", "pantalon",
                       "vaquero", "vaquero", "abrigo", "abrigo", "chaqueta", "chaqueta",
                       "bolso", "bolso", "mochila", "mochila", "accesorio", "accesorio").forEach((k, v) -> {
                    if (Pattern.compile("\\b" + k + "(?:es|s)?\\b").matcher(tramo).find()) categorias.add(v);
                });
            }
        }
        String frase = estilo.replaceAll("\\b(?:sin|evita(?:r)?|excluye|no quiero)\\s+[^.;,!]+", "");
        return new Filtros(texto, frase, limite, moneda, excluidos, categorias);
    }

    private void validarPerfil(PerfilDtoRequest p) {
        String moneda = p == null || p.moneda() == null ? "COP" : p.moneda().toUpperCase(Locale.ROOT);
        BigDecimal maximo = moneda.equals("COP") ? BigDecimal.valueOf(5_000_000) : BigDecimal.valueOf(5_000);
        if (p == null || p.solicitud() != null && p.solicitud().length() > 1500 ||
            p.presupuesto() != null && (p.presupuesto().signum() <= 0 || p.presupuesto().compareTo(maximo) > 0) ||
            p.tallaSuperior() != null && p.tallaSuperior().length() > 20 ||
            p.tallaInferior() != null && p.tallaInferior().length() > 20) {
            throw new IllegalArgumentException("Revisa el presupuesto y la longitud de la solicitud.");
        }
        for (Integer medida : Arrays.asList(p.pecho(), p.cintura(), p.cadera(), p.estatura())) {
            if (medida != null && (medida < 30 || medida > 250))
                throw new IllegalArgumentException("Introduce medidas en centímetros entre 30 y 250.");
        }
    }

    @Override
    public OutfitDtoResponse generar(PerfilDtoRequest perfil) {
        var prendas = catalogo.listar();
        var filtros = filtros(perfil, prendas);
        var elegibles = elegibles(perfil, filtros, prendas);
        var cercania = buscar(perfil, filtros, elegibles);
        var piezas = ordenar(perfil, filtros, elegibles, cercania);
        var conjuntos = new ArrayList<Conjunto>();
        var superiores = grupo(piezas, "Superior");
        var inferiores = grupo(piezas, "Inferior");
        for (Pieza superior : superiores)
            for (Pieza inferior : inferiores)
                agregar(conjuntos, List.of(superior, inferior), piezas, filtros.limite());
        for (Pieza vestido : grupo(piezas, "Vestido"))
            agregar(conjuntos, List.of(vestido), piezas, filtros.limite());
        conjuntos.sort(Comparator.comparingDouble(Conjunto::puntuacion).reversed());
        if (conjuntos.isEmpty()) {
            return new OutfitDtoResponse(List.of(), BigDecimal.ZERO,
                "No encontramos una combinación con esas condiciones. Prueba otro presupuesto, sección o medidas.",
                modo(cercania), filtros.limite());
        }
        int opciones = Math.min(12, conjuntos.size());
        return respuesta(conjuntos.get(Math.floorMod(perfil.variante(), opciones)).piezas(), filtros, cercania);
    }

    private List<Prenda> elegibles(PerfilDtoRequest p, Filtros f, List<Prenda> prendas) {
        return prendas.stream().filter(a -> cumple(a, p, f)).toList();
    }

    private boolean cumple(Prenda a, PerfilDtoRequest p, Filtros f) {
        return a.stock() > 0 && a.moneda().equalsIgnoreCase(f.moneda())
            && a.precio().compareTo(f.limite()) <= 0
            && !f.excluir().contains(normal(a.color())) && !coincideCategoriaExcluida(a, f.categorias())
            && (normal(p.material()).isEmpty() || normal(a.material()).contains(normal(p.material())))
            && (normal(p.seccion()).isEmpty() || a.seccion().equalsIgnoreCase(p.seccion()) || a.seccion().equals("Unisex"))
            && (a.pecho() == null || p.pecho() == null || a.pecho() >= p.pecho())
            && (a.cintura() == null || p.cintura() == null || a.cintura() >= p.cintura())
            && (a.cadera() == null || p.cadera() == null || a.cadera() >= p.cadera());
    }

    private boolean coincideCategoriaExcluida(Prenda prenda, Set<String> excluidas) {
        if (excluidas.isEmpty()) return false;
        String categoria = normal(prenda.categoria());
        String nombre = normal(prenda.nombre());
        String tipo = normal(prenda.tipo());
        return excluidas.stream().anyMatch(termino ->
            termino.equals("accesorio") && tipo.equals("accesorio") ||
            categoria.contains(termino) || nombre.contains(termino));
    }

    private Map<Integer, Double> buscar(PerfilDtoRequest p, Filtros f, List<Prenda> elegibles) {
        if (f.estilo().isBlank() && normal(p.ocasion()).isBlank()) return Map.of();
        String consulta = f.estilo() + " " + normal(p.ocasion());
        Map<Integer, Double> semanticas = gemini.buscar(consulta, elegibles);
        Map<Integer, Double> terminos = motorFrecuencia.buscar(consulta, elegibles);
        var combinadas = new HashMap<Integer, Double>();
        for (Prenda prenda : elegibles) {
            double lexical = terminos.getOrDefault(prenda.id(), 0d);
            if (semanticas.isEmpty() || !semanticas.containsKey(prenda.id())) {
                // Si una ficha aún no tiene vector, conserva su puntuación léxica.
                combinadas.put(prenda.id(), lexical);
            } else {
                double semantic = Math.max(0, Math.min(1, semanticas.get(prenda.id())));
                combinadas.put(prenda.id(), semantic * 0.70 + lexical * 0.30);
            }
        }
        return combinadas;
    }

    private List<Pieza> ordenar(PerfilDtoRequest p, Filtros f, List<Prenda> elegibles, Map<Integer, Double> cercania) {
        var etiquetas = ESTILOS.getOrDefault(p.ocasion() == null ? "" : p.ocasion(), List.of());
        return elegibles.stream().map(a -> {
            String texto = normal(a.descripcion());
            double puntos = cercania.getOrDefault(a.id(), 0d) * 12
                + etiquetas.stream().filter(texto::contains).count() * 1.7
                - a.precio().doubleValue() / 90;
            if (f.estilo().contains("vestido")) puntos += a.tipo().equals("Vestido") ? 8 : 0;
            puntos += puntuacionTalla(a, p);
            return estimar(a, p, puntos);
        }).sorted(Comparator.comparingDouble(Pieza::puntuacion).reversed().thenComparingInt(x -> x.prenda().id()))
            .toList();
    }

    private boolean coincideTalla(String tallaPrenda, String tallaUsuario) {
        return tallaUsuario != null && !tallaUsuario.isBlank() && tallaPrenda.equalsIgnoreCase(tallaUsuario);
    }

    private double puntuacionTalla(Prenda prenda, PerfilDtoRequest perfil) {
        String tallaUsuario = switch (prenda.tipo()) {
            case "Superior" -> perfil.tallaSuperior();
            case "Inferior" -> perfil.tallaInferior();
            case "Vestido" -> perfil.tallaSuperior() != null ? perfil.tallaSuperior() : perfil.tallaInferior();
            default -> null;
        };
        if (tallaUsuario == null || tallaUsuario.isBlank() || prenda.talla() == null) return 0;
        if (coincideTalla(prenda.talla(), tallaUsuario)) return 2.0;

        // Una prenda oversize puede admitir una talla inferior a la habitual.
        String atributos = normal(prenda.atributos());
        boolean oversize = atributos.contains("oversize") || atributos.contains("over size")
            || atributos.contains("corte amplio") || atributos.contains("fit amplio");
        if (oversize && tallaAnterior(prenda.talla(), tallaUsuario)) return 1.0;
        return 0;
    }

    private boolean tallaAnterior(String tallaPrenda, String tallaUsuario) {
        List<String> tallas = List.of("XXS", "XS", "S", "M", "L", "XL", "XXL", "XXXL");
        String prenda = normal(tallaPrenda).toUpperCase(Locale.ROOT).replace(" ", "");
        String usuario = normal(tallaUsuario).toUpperCase(Locale.ROOT).replace(" ", "");
        int indicePrenda = tallas.indexOf(prenda);
        int indiceUsuario = tallas.indexOf(usuario);
        return indicePrenda >= 0 && indiceUsuario >= 0 && indicePrenda == indiceUsuario - 1;
    }

    private Pieza estimar(Prenda a, PerfilDtoRequest p, double puntos) {
        String categoria = normal(a.categoria());
        if (a.tipo().equals("Accesorio") && List.of("bolso", "mochila", "cinturon", "gorra",
            "sombrero", "zapato", "calzado", "sandalia", "bota", "bufanda", "guante",
            "joya", "collar", "arete", "reloj").stream().anyMatch(categoria::contains))
            return new Pieza(a, a.tipo(), "Talla única o según SKU", "No aplica", puntos);
        var holguras = new ArrayList<Integer>();
        comparar(holguras, a.pecho(), p.pecho());
        comparar(holguras, a.cintura(), p.cintura());
        comparar(holguras, a.cadera(), p.cadera());
        if (p.estatura() != null && a.entrepierna() != null) {
            puntos -= Math.abs(a.entrepierna() - p.estatura() * 0.45) * 0.035;
        }
        if (holguras.isEmpty()) return new Pieza(a, a.tipo(), "Añade tus medidas para estimar el ajuste.", "Sin estimar", puntos);
        int objetivo = switch (normal(p.ajuste())) {
            case "ajustado" -> 3;
            case "holgado" -> 12;
            default -> 6;
        };
        double diferencia = holguras.stream().mapToInt(h -> Math.abs(h - objetivo)).average().orElse(0);
        puntos -= diferencia * .48;
        String mensaje = holguras.stream().min(Integer::compareTo).orElse(0) <= 1
            ? "Holgura reducida. Revisa las medidas." : "Ajuste estimado con tus medidas.";
        int esperadas = switch (a.tipo()) { case "Vestido" -> 3; case "Inferior" -> 2; default -> 1; };
        return new Pieza(a, a.tipo(), mensaje, diferencia <= 4 && holguras.size() >= esperadas ? "Media" : "Baja", puntos);
    }

    private void comparar(List<Integer> holguras, Integer prenda, Integer cuerpo) {
        if (prenda != null && cuerpo != null) holguras.add(prenda - cuerpo);
    }

    private List<Pieza> grupo(List<Pieza> piezas, String tipo) {
        return piezas.stream().filter(p -> p.tipo().equals(tipo)).toList();
    }

    private void agregar(List<Conjunto> conjuntos, List<Pieza> base, List<Pieza> candidatas, BigDecimal limite) {
        if (total(base).compareTo(limite) > 0) return;
        var opciones = new ArrayList<>(base);
        Conjunto mejor = new Conjunto(List.copyOf(opciones), puntuar(opciones));
        int accesoriosEnBase = (int) base.stream().filter(pieza -> pieza.tipo().equals("Accesorio")).count();
        int accesoriosRestantes = Math.max(0, Math.min(2 - accesoriosEnBase, 4 - base.size()));
        var accesorios = grupo(candidatas, "Accesorio").stream().limit(30).toList();
        if (accesoriosRestantes >= 1) {
            for (int i = 0; i < accesorios.size(); i++) {
                var uno = new ArrayList<>(base);
                uno.add(accesorios.get(i));
                if (total(uno).compareTo(limite) <= 0) {
                    double puntos = puntuar(uno) + .55;
                    if (mejor.piezas().size() == base.size() || puntos > mejor.puntuacion())
                        mejor = new Conjunto(List.copyOf(uno), puntos);
                }
                if (accesoriosRestantes < 2) continue;
                for (int j = i + 1; j < accesorios.size(); j++) {
                    var dos = new ArrayList<>(base);
                    dos.add(accesorios.get(i));
                    dos.add(accesorios.get(j));
                    if (total(dos).compareTo(limite) > 0) continue;
                    double puntos = puntuar(dos) + 1.1;
                    if (puntos > mejor.puntuacion()) mejor = new Conjunto(List.copyOf(dos), puntos);
                }
            }
        }
        conjuntos.add(mejor);
    }

    private double puntuar(List<Pieza> piezas) {
        double puntos = piezas.stream().mapToDouble(Pieza::puntuacion).average().orElse(0);
        double paleta = 0;
        int pares = 0;
        for (int i = 0; i < piezas.size(); i++) {
            for (int j = i + 1; j < piezas.size(); j++) {
                String a = normal(piezas.get(i).prenda().color());
                String b = normal(piezas.get(j).prenda().color());
                paleta += a.equals(b) ? .8 : NEUTROS.contains(a) || NEUTROS.contains(b) ? 1.4 : -.7;
                pares++;
            }
        }
        return puntos + (pares == 0 ? 0 : paleta / pares);
    }

    @Override
    public OutfitDtoResponse completarCesta(CestaDtoRequest cesta) {
        if (cesta == null || cesta.ids() == null || cesta.ids().isEmpty()
                || cesta.ids().size() > 4 || cesta.ids().stream().anyMatch(Objects::isNull)
                || new HashSet<>(cesta.ids()).size() != cesta.ids().size()) {
            throw new IllegalArgumentException("La cesta debe contener entre una y cuatro prendas diferentes.");
        }

        var prendas = catalogo.listar();
        var filtros = filtros(cesta.perfil(), prendas);
        var seleccionadas = cesta.ids().stream()
            .map(id -> prendas.stream().filter(prenda -> prenda.id() == id).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Una prenda de la cesta ya no está en el catálogo.")))
            .toList();

        if (seleccionadas.stream().anyMatch(prenda -> prenda.stock() <= 0)) {
            throw new IllegalArgumentException("Una prenda de la cesta está agotada. Actualiza la selección.");
        }
        if (seleccionadas.stream().anyMatch(prenda -> !prenda.moneda().equalsIgnoreCase(filtros.moneda()))) {
            throw new IllegalArgumentException("Las prendas de la cesta deben usar la misma moneda del presupuesto.");
        }

        var base = seleccionadas.stream()
            .map(prenda -> new Pieza(prenda, prenda.tipo(), "Elegida en tu cesta", "No aplica", 0))
            .collect(Collectors.toCollection(ArrayList::new));
        if (total(base).compareTo(filtros.limite()) > 0) {
            throw new IllegalArgumentException("El total de tu cesta ya supera el presupuesto indicado.");
        }

        var elegibles = elegibles(cesta.perfil(), filtros, prendas).stream()
            .filter(prenda -> !cesta.ids().contains(prenda.id()))
            .toList();
        var cercania = buscar(cesta.perfil(), filtros, elegibles);
        var ordenadas = ordenar(cesta.perfil(), filtros, elegibles, cercania);

        boolean tieneVestido = base.stream().anyMatch(pieza -> pieza.tipo().equals("Vestido"));
        boolean tieneSuperior = base.stream().anyMatch(pieza -> pieza.tipo().equals("Superior"));
        boolean tieneInferior = base.stream().anyMatch(pieza -> pieza.tipo().equals("Inferior"));
        int piezasPrincipalesFaltantes = tieneVestido ? 0
            : (tieneSuperior ? 0 : 1) + (tieneInferior ? 0 : 1);
        if (base.size() + piezasPrincipalesFaltantes > 4) {
            throw new IllegalArgumentException("Tu cesta ya tiene demasiadas prendas para añadir las piezas principales que faltan. Retira una y vuelve a intentarlo.");
        }

        if (!tieneVestido && !tieneSuperior && !tieneInferior) {
            List<Pieza> mejorPar = null;
            double mejorPuntuacion = Double.NEGATIVE_INFINITY;
            for (Pieza superior : grupo(ordenadas, "Superior")) {
                for (Pieza inferior : grupo(ordenadas, "Inferior")) {
                    var propuesta = new ArrayList<>(base);
                    propuesta.add(superior);
                    propuesta.add(inferior);
                    if (total(propuesta).compareTo(filtros.limite()) > 0) continue;
                    double puntuacion = puntuar(propuesta);
                    if (puntuacion > mejorPuntuacion) {
                        mejorPuntuacion = puntuacion;
                        mejorPar = List.of(superior, inferior);
                    }
                }
            }
            if (mejorPar == null) {
                throw new IllegalArgumentException("No encontramos una combinación de prendas superiores e inferiores dentro de tu presupuesto.");
            }
            base.addAll(mejorPar);
        } else {
            if (!tieneVestido && !tieneSuperior) {
                Pieza superior = ordenadas.stream().filter(pieza -> pieza.tipo().equals("Superior"))
                    .filter(pieza -> total(base).add(pieza.prenda().precio()).compareTo(filtros.limite()) <= 0)
                    .findFirst().orElse(null);
                if (superior == null) {
                    throw new IllegalArgumentException("No encontramos una prenda superior disponible para completar tu cesta.");
                }
                base.add(superior);
            }

            if (!tieneVestido && !tieneInferior) {
                Pieza inferior = ordenadas.stream().filter(pieza -> pieza.tipo().equals("Inferior"))
                    .filter(pieza -> total(base).add(pieza.prenda().precio()).compareTo(filtros.limite()) <= 0)
                    .findFirst().orElse(null);
                if (inferior == null) {
                    throw new IllegalArgumentException("No encontramos una prenda inferior disponible para completar tu cesta.");
                }
                base.add(inferior);
            }
        }

        var conjuntos = new ArrayList<Conjunto>();
        agregar(conjuntos, base, ordenadas, filtros.limite());
        Conjunto mejor = conjuntos.stream().max(Comparator.comparingDouble(Conjunto::puntuacion))
            .orElse(new Conjunto(List.copyOf(base), puntuar(base)));
        return respuesta(mejor.piezas(), filtros, cercania);
    }

    @Override
    public OutfitDtoResponse cambiar(CambioDtoRequest cambio) {
        if (cambio == null || cambio.ids() == null || cambio.cambiar() == null ||
            cambio.ids().size() > 4 || !cambio.ids().contains(cambio.cambiar()))
            throw new IllegalArgumentException("Selecciona una pieza del conjunto.");
        var prendas = catalogo.listar();
        var filtros = filtros(cambio.perfil(), prendas);
        var elegibles = elegibles(cambio.perfil(), filtros, prendas);
        var actual = prendas.stream().filter(p -> p.id() == cambio.cambiar()).findFirst().orElseThrow(
            () -> new IllegalArgumentException("La referencia no existe."));
        var conservadas = elegibles.stream().filter(p -> cambio.ids().contains(p.id()) && p.id() != actual.id()).toList();
        if (conservadas.size() != cambio.ids().size() - 1)
            throw new IllegalArgumentException("Alguna otra pieza cambió de disponibilidad o ya no cumple tus filtros.");
        List<Integer> omitidos = cambio.omitidos() == null ? List.of() : cambio.omitidos();
        var opciones = elegibles.stream().filter(p -> p.tipo().equals(actual.tipo())
            && !cambio.ids().contains(p.id()) && !omitidos.contains(p.id())).toList();
        var cercania = buscar(cambio.perfil(), filtros, opciones);
        var base = ordenar(cambio.perfil(), filtros, conservadas, Map.of());
        Conjunto mejor = null;
        for (Pieza opcion : ordenar(cambio.perfil(), filtros, opciones, cercania)) {
            var mezcla = new ArrayList<Pieza>();
            for (Integer id : cambio.ids()) {
                mezcla.add(id.equals(actual.id()) ? opcion : base.stream().filter(x -> x.prenda().id() == id).findFirst().orElseThrow());
            }
            double puntos = puntuar(mezcla);
            if (total(mezcla).compareTo(filtros.limite()) <= 0 && (mejor == null || puntos > mejor.puntuacion())) {
                mejor = new Conjunto(List.copyOf(mezcla), puntos);
            }
        }
        if (mejor == null) throw new IllegalArgumentException("No hay otra pieza de este tipo que cumpla tus filtros y presupuesto.");
        return respuesta(mejor.piezas(), filtros, cercania);
    }

    private OutfitDtoResponse respuesta(List<Pieza> piezas, Filtros f, Map<Integer, Double> cercania) {
        String descripcion = cercania.isEmpty() ? "" : gemini.explicar(f.estilo(), piezas.stream().map(Pieza::prenda).toList());
        if (descripcion.isBlank()) {
            String colores = piezas.stream().map(x -> x.prenda().color().toLowerCase(Locale.ROOT)).distinct()
                .collect(Collectors.joining(", "));
            descripcion = "La selección combina tonos " + colores + " y respeta tus filtros de disponibilidad y presupuesto.";
        }
        var respuesta = piezas.stream().map(pieza -> new PiezaDtoResponse(
            mapper.aDto(pieza.prenda()), pieza.tipo(), pieza.ajuste(), pieza.confianza(), pieza.puntuacion()
        )).toList();
        return new OutfitDtoResponse(respuesta, total(piezas), descripcion, modo(cercania), f.limite());
    }

    private String modo(Map<Integer, Double> cercania) {
        return cercania.isEmpty() ? "Reglas del catálogo" : gemini.disponible()
            ? "Búsqueda híbrida (Gemini + términos)" : "Coincidencia por términos";
    }

    private BigDecimal total(List<Pieza> piezas) {
        return piezas.stream().map(p -> p.prenda().precio()).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    @Override
    public DisponibilidadDtoResponse revisar(List<Integer> ids) {
        if (ids == null || ids.isEmpty() || ids.size() > 4 || new HashSet<>(ids).size() != ids.size())
            throw new IllegalArgumentException("Selecciona un conjunto válido.");
        var prendas = catalogo.listar().stream().filter(p -> ids.contains(p.id())).toList();
        return new DisponibilidadDtoResponse(prendas.stream().map(mapper::aDto).toList(), prendas.stream().map(Prenda::precio).reduce(BigDecimal.ZERO, BigDecimal::add),
            ids.size() == prendas.size() && prendas.stream().allMatch(p -> p.stock() > 0));
    }
}
