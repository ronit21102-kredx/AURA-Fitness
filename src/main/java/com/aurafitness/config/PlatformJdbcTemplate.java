package com.aurafitness.config;

import javax.sql.DataSource;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;

/** Bind Instant parameters as JDBC-supported timestamp values on PostgreSQL and H2. */
@Component
@Primary
public class PlatformJdbcTemplate extends JdbcTemplate {
    public PlatformJdbcTemplate(DataSource dataSource) { super(dataSource); }

    private Object[] bindable(Object[] args) {
        return Arrays.stream(args).map(arg -> arg instanceof Instant instant
                ? OffsetDateTime.ofInstant(instant, ZoneOffset.UTC) : arg).toArray();
    }

    @Override
    public int update(String sql, Object... args) { return super.update(sql, bindable(args)); }

    @Override
    public List<Map<String,Object>> queryForList(String sql, Object... args) {
        return super.queryForList(sql, bindable(args));
    }
}
