package pe.facturacion.api.sunat.builder;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import pe.facturacion.api.shared.api.ApiException;
import pe.facturacion.api.sunat.model.SaleModels.ItemProperty;

/**
 * Propiedades del ítem de factura y boleta ({@code cac:AdditionalItemProperty}, catálogo 55 del Anexo 8).
 *
 * <p>Hoy se admiten los códigos del <b>transporte terrestre de pasajeros</b> (3050-3060), cuya estructura define el
 * Anexo de la RS 114-2019/SUNAT («Información adicional - transporte terrestre de pasajeros», ítem, condicional,
 * en factura y en boleta de venta electrónica). Cada fila del anexo es una propiedad con su {@code NameCode}:
 * <ul>
 *   <li>3050 número de asiento, 3051 información del manifiesto de pasajeros (valor);</li>
 *   <li>3052 número de documento y 3053 tipo de documento del pasajero (catálogo 06), 3054 nombres y apellidos;</li>
 *   <li>3055/3056 destino y 3057/3058 origen: ubigeo (catálogo 13, 6 dígitos) y dirección detallada;</li>
 *   <li>3059 fecha de inicio programado ({@code UsabilityPeriod/StartDate}, {@code yyyy-mm-dd}) y
 *       3060 hora ({@code UsabilityPeriod/StartTime}, {@code hh:mm:ss}).</li>
 * </ul>
 *
 * <p>Entrada de la API (por ítem): {@code atributos: [{codigo, nombre?, valor?, fecha_inicio?, hora_inicio?}]}.
 * Es opcional: sin ella el XML no cambia. Es una clase pura (sin acceso a datos).
 */
public final class ItemPropertyRules {

    /** Código → nombre del catálogo 55 (se usa si el cliente no manda {@code nombre}). */
    private static final Map<String, String> NAMES = new LinkedHashMap<>();

    /** Tipos de documento de identidad (catálogo 06). */
    private static final Set<String> DOC_TYPES = Set.of("0", "1", "4", "6", "7", "A", "B", "C", "D", "E", "F", "G");

    private static final Pattern UBIGEO = Pattern.compile("\\d{6}");

    static {
        NAMES.put("3050", "Transporte Terrestre - Número de asiento");
        NAMES.put("3051", "Transporte Terrestre - Información de manifiesto de pasajeros");
        NAMES.put("3052", "Transporte Terrestre - Número de documento de identidad del pasajero");
        NAMES.put("3053", "Transporte Terrestre - Tipo de documento de identidad del pasajero");
        NAMES.put("3054", "Transporte Terrestre - Nombres y apellidos del pasajero");
        NAMES.put("3055", "Transporte Terrestre - Ciudad o lugar de destino - Ubigeo");
        NAMES.put("3056", "Transporte Terrestre - Ciudad o lugar de destino - Dirección detallada");
        NAMES.put("3057", "Transporte Terrestre - Ciudad o lugar de origen - Ubigeo");
        NAMES.put("3058", "Transporte Terrestre - Ciudad o lugar de origen - Dirección detallada");
        NAMES.put("3059", "Transporte Terrestre - Fecha de inicio programado");
        NAMES.put("3060", "Transporte Terrestre - Hora de inicio programado");
    }

    private ItemPropertyRules() {
    }

    /** ¿El código es del catálogo 55 que esta clase conoce? */
    public static boolean isSupported(String code) {
        return NAMES.containsKey(code);
    }

    public static String defaultName(String code) {
        return NAMES.get(code);
    }

    /**
     * Valida las propiedades de un ítem y falla con 422 y la ruta del campo ({@code items.N.atributos.M.campo}), como el
     * resto de validaciones de contenido de la API. Si no hay propiedades no hace nada.
     *
     * @param itemIndex posición del ítem (para el nombre del campo)
     * @param atributos lista de mapas tal como llega del JSON o de la base
     */
    public static void validate(int itemIndex, Object atributos) {
        if (!(atributos instanceof List<?> list) || list.isEmpty()) {
            return;
        }
        Map<String, List<String>> errors = new LinkedHashMap<>();
        for (int m = 0; m < list.size(); m++) {
            if (!(list.get(m) instanceof Map<?, ?> a)) {
                continue;
            }
            String code = str(a.get("codigo"));
            String base = "items." + itemIndex + ".atributos." + m + ".";
            if (code == null || !NAMES.containsKey(code)) {
                add(errors, base + "codigo", "Código de propiedad no admitido (catálogo 55: 3050 a 3060).");
                continue;
            }
            String valor = str(a.get("valor"));
            switch (code) {
                case "3059" -> {
                    if (str(a.get("fecha_inicio")) == null) {
                        add(errors, base + "fecha_inicio", "Obligatoria para la fecha de inicio programado (yyyy-mm-dd).");
                    }
                }
                case "3060" -> {
                    if (str(a.get("hora_inicio")) == null) {
                        add(errors, base + "hora_inicio", "Obligatoria para la hora de inicio programado (hh:mm:ss).");
                    }
                }
                case "3053" -> {
                    if (valor == null || !DOC_TYPES.contains(valor)) {
                        add(errors, base + "valor", "Tipo de documento de identidad del pasajero inválido (catálogo 06: 0, 1, 4, 6, 7, A, B, C, D, E, F, G).");
                    }
                }
                case "3055", "3057" -> {
                    if (valor == null || !UBIGEO.matcher(valor).matches()) {
                        add(errors, base + "valor", "El ubigeo debe tener 6 dígitos (catálogo 13).");
                    }
                }
                default -> {
                    if (valor == null) {
                        add(errors, base + "valor", "El valor es obligatorio para el código " + code + ".");
                    }
                }
            }
        }
        if (!errors.isEmpty()) {
            throw ApiException.of(422, "Error de validación", errors);
        }
    }

    /**
     * Convierte las propiedades guardadas o recibidas al modelo del XML. Devuelve {@code null} si no hay ninguna, para que
     * el generador no escriba nada.
     */
    public static List<ItemProperty> toModel(Object atributos) {
        if (!(atributos instanceof List<?> list) || list.isEmpty()) {
            return null;
        }
        List<ItemProperty> out = new ArrayList<>();
        for (Object o : list) {
            if (!(o instanceof Map<?, ?> a)) {
                continue;
            }
            String code = str(a.get("codigo"));
            if (code == null) {
                continue;
            }
            String name = str(a.get("nombre"));
            out.add(new ItemProperty(code, name != null ? name : defaultName(code), str(a.get("valor")),
                    str(a.get("fecha_inicio")), str(a.get("hora_inicio"))));
        }
        return out.isEmpty() ? null : out;
    }

    private static String str(Object v) {
        if (v == null) {
            return null;
        }
        String s = v.toString().trim();
        return s.isEmpty() ? null : s;
    }

    private static void add(Map<String, List<String>> errors, String field, String message) {
        errors.computeIfAbsent(field, k -> new ArrayList<>()).add(message);
    }
}
