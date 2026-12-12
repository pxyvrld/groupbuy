package pl.groupbuy;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

class FlywayMigrationIT extends IntegrationTest {

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void createsPostgisExtension() {
        List<String> extensions = jdbc.queryForList("SELECT extname FROM pg_extension", String.class);

        assertThat(extensions).contains("postgis");
    }

    @Test
    void createsAllTables() {
        List<String> tables = jdbc.queryForList(
                "SELECT table_name FROM information_schema.tables WHERE table_schema = 'public'", String.class);

        assertThat(tables).contains("users", "campaigns", "price_tiers", "participations", "images");
    }

    @Test
    void campaignsReferToUploadedImagesInsteadOfUrls() {
        List<String> columns = jdbc.queryForList(
                "SELECT column_name FROM information_schema.columns WHERE table_name = 'campaigns'", String.class);
        List<String> constraints = jdbc.queryForList(
                "SELECT conname FROM pg_constraint WHERE conrelid = 'campaigns'::regclass", String.class);

        assertThat(columns).contains("image_id").doesNotContain("image_url");
        assertThat(constraints).contains("fk_campaigns_image", "uk_campaigns_image_id");
    }

    @Test
    void storesPickupLocationAsGeographyPointWgs84() {
        Map<String, Object> column = jdbc.queryForMap(
                "SELECT type, srid FROM geography_columns "
                        + "WHERE f_table_name = 'campaigns' AND f_geography_column = 'pickup_location'");

        assertThat(column).containsEntry("type", "Point").containsEntry("srid", 4326);
    }

    @Test
    void createsGistIndexOnPickupLocation() {
        String definition = jdbc.queryForObject(
                "SELECT indexdef FROM pg_indexes WHERE tablename = 'campaigns' "
                        + "AND indexname = 'idx_campaigns_pickup_location_gist'",
                String.class);

        assertThat(definition).containsIgnoringCase("USING gist (pickup_location)");
    }

    @Test
    void createsRemainingIndexes() {
        List<String> indexes = jdbc.queryForList(
                "SELECT indexname FROM pg_indexes WHERE schemaname = 'public'", String.class);

        assertThat(indexes).contains(
                "idx_campaigns_status_deadline",
                "idx_campaigns_organizer_id",
                "idx_participations_user_id",
                "uk_users_email",
                "uk_price_tiers_campaign_min_participants",
                "uk_participations_campaign_user");
    }
}
