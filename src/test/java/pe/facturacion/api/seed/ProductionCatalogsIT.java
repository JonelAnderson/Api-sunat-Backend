package pe.facturacion.api.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.TransactionTemplate;
import pe.facturacion.api.config.AppProperties;
import pe.facturacion.api.modules.plan.domain.PlanRepository;
import pe.facturacion.api.modules.tenant.domain.TenantRepository;
import pe.facturacion.api.support.IntegrationTest;

/** Con {@code APP_SEED=false} (producción) el catálogo N.° 25 se carga si falta y, si ya está, no se toca. */
class ProductionCatalogsIT extends IntegrationTest {

    @Autowired
    JdbcTemplate jdbc;
    @Autowired
    TransactionTemplate tx;
    @Autowired
    PlanRepository plans;
    @Autowired
    TenantRepository tenants;

    @Test
    void sinSeedCargaElCatalogoDeProductosSiEstaVacioYNoPisaElQueYaTiene() throws Exception {
        AppProperties production = mock(AppProperties.class);
        when(production.seed()).thenReturn(false);
        DatabaseSeeder seeder = new DatabaseSeeder(production, jdbc, tx, plans, tenants);

        jdbc.update("DELETE FROM unspsc_codes");
        jdbc.update("DELETE FROM unspsc_taxonomy");
        seeder.run(null);
        assertThat(count("unspsc_codes")).isEqualTo(52840);
        assertThat(count("unspsc_taxonomy")).isGreaterThan(4000);
        assertThat(description()).isEqualTo("Agua");

        jdbc.update("UPDATE unspsc_codes SET descripcion = 'Cambiada' WHERE codigo = '50202301'");
        seeder.run(null);
        assertThat(count("unspsc_codes")).isEqualTo(52840);
        assertThat(description()).isEqualTo("Cambiada");
        jdbc.update("UPDATE unspsc_codes SET descripcion = 'Agua' WHERE codigo = '50202301'");
    }

    private Integer count(String table) {
        return jdbc.queryForObject("SELECT count(*) FROM " + table, Integer.class);
    }

    private String description() {
        return jdbc.queryForObject("SELECT descripcion FROM unspsc_codes WHERE codigo = '50202301'", String.class);
    }
}
