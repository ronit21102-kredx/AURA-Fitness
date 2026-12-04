package com.aurafitness;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest @ActiveProfiles("postgres-test")
@EnabledIfEnvironmentVariable(named="PG_TEST_URL",matches=".+")
class PostgresMigrationTests {
    @Autowired JdbcTemplate db;
    @Test void migratesAllPhasesOnPostgres() {
        assertThat(db.queryForObject("SELECT MAX(installed_rank) FROM flyway_schema_history WHERE success = true",Integer.class)).isEqualTo(6);
        assertThat(db.queryForObject("SELECT COUNT(*) FROM information_schema.tables WHERE table_name IN ('accounts','coaching_relationships','workout_logs','meal_logs','body_measurements')",Integer.class)).isEqualTo(5);
    }
}
