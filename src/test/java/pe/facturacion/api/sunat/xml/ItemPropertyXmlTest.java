package pe.facturacion.api.sunat.xml;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import pe.facturacion.api.modules.certificate.CertificateService;
import pe.facturacion.api.modules.tax.TaxRateService;
import pe.facturacion.api.modules.tenant.domain.Tenant;
import pe.facturacion.api.shared.api.ApiException;
import pe.facturacion.api.shared.json.PhpJson;
import pe.facturacion.api.sunat.builder.InvoiceModelBuilder;
import pe.facturacion.api.sunat.builder.ItemPropertyRules;
import pe.facturacion.api.sunat.model.SaleModels.Invoice;
import pe.facturacion.api.sunat.sign.XmlSigner;

/**
 * Propiedades del ítem (catálogo 55) en boleta y factura: transporte terrestre de pasajeros (RS 114-2019/SUNAT).
 * Se parte de la boleta básica del oráculo de Greenter y se le agregan los datos de un pasajero.
 */
class ItemPropertyXmlTest {

    private static final String BOLETA_BASICA = "20000000001-03-B001-1";
    private static final String NAME_CODE_ATTRS =
            "listName=\"Propiedad del item\" listAgencyName=\"PE:SUNAT\" listURI=\"urn:pe:gob:sunat:cpe:see:gem:catalogos:catalogo55\"";

    private static Map<String, Object> baseInput;
    private static CertificateService.Material material;

    @BeforeAll
    @SuppressWarnings("unchecked")
    static void load() throws Exception {
        try (InputStream in = ItemPropertyXmlTest.class.getResourceAsStream("/fixtures/oracle/fact_bol.json")) {
            List<Map<String, Object>> cases = (List<Map<String, Object>>) PhpJson.decode(new String(in.readAllBytes(), StandardCharsets.UTF_8));
            baseInput = cases.stream().filter(c -> BOLETA_BASICA.equals(c.get("document_name"))).findFirst()
                    .map(c -> (Map<String, Object>) c.get("builder_input")).orElseThrow();
        }
        try (InputStream in = ItemPropertyXmlTest.class.getResourceAsStream("/fixtures/certs/cert-con-clave.pem")) {
            material = new CertificateService().parse(new String(in.readAllBytes(), StandardCharsets.US_ASCII));
        }
    }

    private static Tenant tenant() {
        Tenant t = new Tenant();
        t.setRuc("20000000001");
        t.setRazonSocial("EMPRESA DEMO S.A.C.");
        t.setNombreComercial("EMPRESA DEMO");
        t.setDireccion("AV. DEMO 123");
        t.setUbigeo("150101");
        t.setDepartamento("LIMA");
        t.setProvincia("LIMA");
        t.setDistrito("LIMA");
        t.setTaxRegime("general");
        return t;
    }

    private static Map<String, Object> attr(String codigo, String valor, String fecha, String hora) {
        Map<String, Object> a = new LinkedHashMap<>();
        a.put("codigo", codigo);
        if (valor != null) {
            a.put("valor", valor);
        }
        if (fecha != null) {
            a.put("fecha_inicio", fecha);
        }
        if (hora != null) {
            a.put("hora_inicio", hora);
        }
        return a;
    }

    /** Los 11 datos que SUNAT define para un pasaje de bus: Huánuco → Tingo María, asiento 12. */
    private static List<Map<String, Object>> pasaje() {
        List<Map<String, Object>> l = new ArrayList<>();
        l.add(attr("3050", "12", null, null));
        l.add(attr("3051", "MAN-0001", null, null));
        l.add(attr("3052", "45678912", null, null));
        l.add(attr("3053", "1", null, null));
        l.add(attr("3054", "JUAN PEREZ QUISPE", null, null));
        l.add(attr("3055", "100901", null, null));
        l.add(attr("3056", "TERMINAL TERRESTRE TINGO MARIA", null, null));
        l.add(attr("3057", "100101", null, null));
        l.add(attr("3058", "TERMINAL TERRESTRE HUANUCO", null, null));
        l.add(attr("3059", null, "2026-12-15", null));
        l.add(attr("3060", null, null, "08:00:00"));
        return l;
    }

    @SuppressWarnings("unchecked")
    private static String xmlConPasaje(List<Map<String, Object>> atributos) {
        Map<String, Object> input = new LinkedHashMap<>(baseInput);
        List<Map<String, Object>> items = new ArrayList<>();
        for (Map<String, Object> it : (List<Map<String, Object>>) baseInput.get("items")) {
            items.add(new LinkedHashMap<>(it));
        }
        if (atributos != null) {
            items.get(0).put("atributos", atributos);
        }
        input.put("items", items);
        Invoice invoice = new InvoiceModelBuilder(tenant(), new TaxRateService()).build(input);
        return InvoiceXmlBuilder.build(invoice);
    }

    private static String firmado(String unsigned) {
        return XmlSigner.sign(unsigned, material.certificate(), material.privateKey()).xml();
    }

    @Test
    void sinAtributosElXmlNoCambia() {
        String xml = xmlConPasaje(null);
        assertThat(xml).doesNotContain("AdditionalItemProperty").doesNotContain("UsabilityPeriod");
    }

    @Test
    void laBoletaDeTransporteLlevaLosOnceDatosDelPasajero() {
        String xml = xmlConPasaje(pasaje());

        assertThat(count(xml, "<cac:AdditionalItemProperty>")).isEqualTo(11);
        // Código con los atributos de lista del anexo de SUNAT, nombre del catálogo y valor
        assertThat(xml).contains("<cbc:Name>Transporte Terrestre - Número de asiento</cbc:Name>");
        assertThat(xml).contains("<cbc:NameCode " + NAME_CODE_ATTRS + ">3050</cbc:NameCode>");
        assertThat(xml).contains("<cbc:Value>12</cbc:Value>");
        assertThat(xml).contains("<cbc:Value>JUAN PEREZ QUISPE</cbc:Value>");
        assertThat(xml).contains("<cbc:Value>100901</cbc:Value>").contains("<cbc:Value>100101</cbc:Value>");
        // Fecha y hora: dentro de UsabilityPeriod, StartDate antes que StartTime en cada propiedad
        assertThat(xml).contains("<cac:UsabilityPeriod><cbc:StartDate>2026-12-15</cbc:StartDate></cac:UsabilityPeriod>");
        assertThat(xml).contains("<cac:UsabilityPeriod><cbc:StartTime>08:00:00</cbc:StartTime></cac:UsabilityPeriod>");
        // Orden de las propiedades = orden en que llegaron
        assertThat(xml.indexOf(">3050<")).isLessThan(xml.indexOf(">3054<"));
        assertThat(xml.indexOf(">3054<")).isLessThan(xml.indexOf(">3060<"));
        // Van dentro de cac:Item, después de la clasificación del producto y antes del precio
        int item = xml.indexOf("<cac:Item>");
        int firstProp = xml.indexOf("<cac:AdditionalItemProperty>");
        int endItem = xml.indexOf("</cac:Item>");
        assertThat(firstProp).isGreaterThan(item);
        assertThat(xml.lastIndexOf("</cac:AdditionalItemProperty>")).isLessThan(endItem);
        assertThat(endItem).isLessThan(xml.indexOf("<cac:Price>"));
    }

    @Test
    void elXmlConPropiedadesValidaContraUbl21() throws Exception {
        // El esquema valida el XML firmado (la firma llena ext:ExtensionContent)
        UblXsdTest.validate(firmado(xmlConPasaje(pasaje())));
        // Y sin propiedades sigue siendo válido
        UblXsdTest.validate(firmado(xmlConPasaje(null)));
    }

    @Test
    void unNombreEnviadoPorElClienteReemplazaAlDelCatalogo() {
        Map<String, Object> a = attr("3050", "7", null, null);
        a.put("nombre", "Asiento");
        String xml = xmlConPasaje(List.of(a));
        assertThat(xml).contains("<cbc:Name>Asiento</cbc:Name>").doesNotContain("Número de asiento");
    }

    @Test
    void validacionDeContenido() {
        assertThat(rejected(List.of(attr("9999", "x", null, null)))).containsKey("items.0.atributos.0.codigo");
        assertThat(rejected(List.of(attr("3050", null, null, null)))).containsKey("items.0.atributos.0.valor");
        assertThat(rejected(List.of(attr("3059", null, null, null)))).containsKey("items.0.atributos.0.fecha_inicio");
        assertThat(rejected(List.of(attr("3060", null, null, null)))).containsKey("items.0.atributos.0.hora_inicio");
        assertThat(rejected(List.of(attr("3053", "DNI", null, null)))).containsKey("items.0.atributos.0.valor");
        assertThat(rejected(List.of(attr("3055", "10090", null, null)))).containsKey("items.0.atributos.0.valor");
        assertThat(rejected(List.of(attr("3057", "ABC123", null, null)))).containsKey("items.0.atributos.0.valor");
    }

    @Test
    void lasPropiedadesCompletasYSinPropiedadesSeAceptan() {
        ItemPropertyRules.validate(0, pasaje());
        ItemPropertyRules.validate(0, null);
        ItemPropertyRules.validate(0, List.of());
        assertThat(ItemPropertyRules.toModel(null)).isNull();
        assertThat(ItemPropertyRules.toModel(List.of())).isNull();
        assertThat(ItemPropertyRules.toModel(pasaje())).hasSize(11);
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> rejected(List<Map<String, Object>> atributos) {
        ApiException e = org.junit.jupiter.api.Assertions.assertThrows(ApiException.class, () -> ItemPropertyRules.validate(0, atributos));
        assertThat(e.getStatus()).isEqualTo(422);
        return (Map<String, Object>) e.getBody().get("errores");
    }

    private static int count(String text, String part) {
        int n = 0;
        for (int i = text.indexOf(part); i >= 0; i = text.indexOf(part, i + part.length())) {
            n++;
        }
        return n;
    }

    @Test
    void elCodigoNoAdmitidoNoLlegaAlXml() {
        assertThatThrownBy(() -> ItemPropertyRules.validate(2, List.of(attr("1234", "x", null, null))))
                .isInstanceOf(ApiException.class);
    }
}
