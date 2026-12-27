package pe.facturacion.catalogo.aplicacion;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import pe.facturacion.catalogo.dominio.AfectacionIgv;
import pe.facturacion.catalogo.dominio.Categoria;
import pe.facturacion.catalogo.dominio.DatosProducto;
import pe.facturacion.catalogo.dominio.Producto;
import pe.facturacion.catalogo.dominio.UnidadMedida;
import pe.facturacion.catalogo.infra.CategoriaRepository;
import pe.facturacion.catalogo.infra.ProductoRepository;
import pe.facturacion.common.dominio.CodigoSunat;
import pe.facturacion.common.error.ExcepcionDeDominio;
import pe.facturacion.common.error.ReglaNegocioException;
import pe.facturacion.common.seguridad.ContextoUsuario;

import java.math.BigDecimal;
import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Importación de productos desde CSV en dos pasos:
 * <ol>
 *   <li>{@link #validar}: informe por fila, sin guardar nada.</li>
 *   <li>{@link #importar}: vuelve a validar y, si no hay errores, guarda todo en una transacción.
 *       Con un solo error no se importa nada.</li>
 * </ol>
 * Las categorías que no existen se crean. Un código que ya existe se actualiza solo si se pide.
 */
@Service
public class ImportacionProductos {

    public static final List<String> COLUMNAS = List.of(
            "codigo", "descripcion", "categoria", "unidad", "afectacion", "controla_stock", "stock_minimo");
    static final int MAX_FILAS = 5000;

    public record ErrorFila(int fila, String mensaje) {}

    public record Resultado(int filas, int nuevos, int existentes, List<String> categoriasNuevas,
                            List<ErrorFila> errores, int importados) {}

    private record Fila(int numero, DatosProducto datos, String categoria) {}

    private final ProductoRepository productos;
    private final CategoriaRepository categorias;
    private final ContextoUsuario contexto;
    private final PoliticaCatalogo politica;

    public ImportacionProductos(ProductoRepository productos, CategoriaRepository categorias,
                                ContextoUsuario contexto, PoliticaCatalogo politica) {
        this.productos = productos;
        this.categorias = categorias;
        this.contexto = contexto;
        this.politica = politica;
    }

    @Transactional(readOnly = true)
    public Resultado validar(byte[] csv) {
        editar();
        return analizar(csv).resultado(0);
    }

    /** @param actualizarExistentes si es false, las filas con un código existente se omiten */
    @Transactional
    public Resultado importar(byte[] csv, boolean actualizarExistentes) {
        editar();
        Analisis a = analizar(csv);
        if (!a.errores.isEmpty()) return a.resultado(0);

        Map<String, Categoria> porNombre = new HashMap<>(a.categoriasExistentes);
        for (String nombre : a.categoriasNuevas) {
            porNombre.put(clave(nombre), categorias.save(Categoria.crear(nombre, null)));
        }
        int importados = 0;
        for (Fila f : a.filas) {
            Categoria c = f.categoria == null ? null : porNombre.get(clave(f.categoria));
            Producto existente = a.existentes.get(f.datos.codigo());
            if (existente == null) {
                productos.save(Producto.crear(f.datos, c));
                importados++;
            } else if (actualizarExistentes) {
                existente.actualizar(f.datos, c);
                importados++;
            }
        }
        return a.resultado(importados);
    }

    private final class Analisis {
        int total;
        final List<Fila> filas = new ArrayList<>();
        final List<ErrorFila> errores = new ArrayList<>();
        final Set<String> categoriasNuevas = new LinkedHashSet<>();
        Map<String, Categoria> categoriasExistentes = Map.of();
        Map<String, Producto> existentes = Map.of();

        Resultado resultado(int importados) {
            int existe = (int) filas.stream().filter(f -> existentes.containsKey(f.datos.codigo())).count();
            return new Resultado(total, filas.size() - existe, existe, List.copyOf(categoriasNuevas), List.copyOf(errores), importados);
        }
    }

    private Analisis analizar(byte[] csv) {
        List<List<String>> filas = LectorCsv.leer(csv);
        if (filas.isEmpty()) throw new ReglaNegocioException("El archivo está vacío");
        Map<String, Integer> columna = columnas(filas.get(0));
        if (filas.size() - 1 > MAX_FILAS) {
            throw new ReglaNegocioException("El archivo tiene más de " + MAX_FILAS + " productos");
        }

        Analisis a = new Analisis();
        a.total = filas.size() - 1;
        a.categoriasExistentes = categorias.findAll().stream()
                .collect(Collectors.toMap(c -> clave(c.getNombre()), Function.identity(), (x, y) -> x));
        Set<String> vistos = new HashSet<>();
        for (int i = 1; i < filas.size(); i++) {
            int numero = i + 1; // como lo numera Excel, con la cabecera en la fila 1
            List<String> f = filas.get(i);
            try {
                DatosProducto datos = datos(f, columna);
                if (!vistos.add(datos.codigo())) throw new ReglaNegocioException("El código " + datos.codigo() + " está repetido en el archivo");
                String categoria = valor(f, columna, "categoria");
                if (categoria != null && !a.categoriasExistentes.containsKey(clave(categoria))) {
                    if (categoria.length() > 100) throw new ReglaNegocioException("El nombre de la categoría tiene como máximo 100 caracteres");
                    if (a.categoriasNuevas.stream().noneMatch(n -> clave(n).equals(clave(categoria)))) a.categoriasNuevas.add(categoria);
                }
                a.filas.add(new Fila(numero, datos, categoria));
            } catch (ExcepcionDeDominio e) {
                a.errores.add(new ErrorFila(numero, e.getMessage()));
            }
        }
        a.existentes = vistos.isEmpty() ? Map.of() : productos.findByCodigoIn(vistos).stream()
                .collect(Collectors.toMap(Producto::getCodigo, Function.identity()));
        return a;
    }

    private static Map<String, Integer> columnas(List<String> cabecera) {
        Map<String, Integer> m = new LinkedHashMap<>();
        for (int i = 0; i < cabecera.size(); i++) m.put(clave(cabecera.get(i)).replace(' ', '_'), i);
        List<String> faltan = COLUMNAS.stream().filter(c -> !m.containsKey(c)).toList();
        if (!faltan.isEmpty()) {
            throw new ReglaNegocioException("Faltan columnas en la cabecera: " + String.join(", ", faltan)
                    + ". Descarga la plantilla para ver el formato.");
        }
        return m;
    }

    private static DatosProducto datos(List<String> f, Map<String, Integer> col) {
        UnidadMedida unidad = catalogo(UnidadMedida.class, valor(f, col, "unidad"), UnidadMedida.UNIDAD, "unidad");
        return new DatosProducto(
                valor(f, col, "codigo"),
                valor(f, col, "descripcion"),
                unidad,
                catalogo(AfectacionIgv.class, valor(f, col, "afectacion"), AfectacionIgv.GRAVADO, "afectación"),
                siNo(valor(f, col, "controla_stock")),
                numero(valor(f, col, "stock_minimo"), "stock mínimo", false),
                null);
    }

    private static String valor(List<String> f, Map<String, Integer> col, String nombre) {
        int i = col.get(nombre);
        return i < f.size() && !f.get(i).isBlank() ? f.get(i).trim() : null;
    }

    /** Acepta el código SUNAT (NIU, 10) o el nombre (Unidad, Gravado), sin importar tildes ni mayúsculas. */
    private static <E extends Enum<E> & CodigoSunat> E catalogo(Class<E> tipo, String v, E porDefecto, String campo) {
        if (v == null) return porDefecto;
        return Arrays.stream(tipo.getEnumConstants())
                .filter(e -> e.codigo().equalsIgnoreCase(v) || clave(e.descripcion()).equals(clave(v))
                        || e.name().equalsIgnoreCase(v))
                .findFirst()
                .orElseThrow(() -> new ReglaNegocioException("La " + campo + " «" + v + "» no es válida"));
    }

    private static BigDecimal numero(String v, String campo, boolean obligatorio) {
        if (v == null) {
            if (obligatorio) throw new ReglaNegocioException("Falta el " + campo);
            return null;
        }
        String n = v.replace(" ", "");
        // 1.234,50 o 1,234.50 o 12,50
        if (n.contains(",") && n.contains(".")) n = n.lastIndexOf(',') > n.lastIndexOf('.')
                ? n.replace(".", "").replace(',', '.') : n.replace(",", "");
        else n = n.replace(',', '.');
        try {
            return new BigDecimal(n);
        } catch (NumberFormatException e) {
            throw new ReglaNegocioException("El " + campo + " «" + v + "» no es un número");
        }
    }

    private static boolean siNo(String v) {
        if (v == null) return true;
        return switch (clave(v)) {
            case "si", "s", "1", "true", "verdadero", "x" -> true;
            case "no", "n", "0", "false", "falso" -> false;
            default -> throw new ReglaNegocioException("controla_stock debe ser «sí» o «no»");
        };
    }

    /** Minúsculas y sin tildes, para comparar nombres. */
    private static String clave(String s) {
        return Normalizer.normalize(s.trim(), Normalizer.Form.NFD).replaceAll("\\p{M}", "").toLowerCase(Locale.ROOT);
    }

    private void editar() {
        contexto.empresaId();
        politica.comprobarEdicion(contexto.usuario());
    }
}
