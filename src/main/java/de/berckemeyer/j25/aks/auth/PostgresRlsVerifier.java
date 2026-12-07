package de.berckemeyer.j25.aks.auth;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Map;

import javax.sql.DataSource;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class PostgresRlsVerifier implements ApplicationRunner {
    private static final String ROLE_CHECK = """
            WITH RECURSIVE role_tree(role_oid) AS (
                SELECT oid FROM pg_roles WHERE rolname = current_user
                UNION
                SELECT membership.roleid
                FROM pg_auth_members membership
                JOIN role_tree inherited ON membership.member = inherited.role_oid
            )
            SELECT role.rolsuper AS is_superuser,
                   role.rolbypassrls AS bypasses_rls,
                   current_user <> session_user AS role_switched,
                   EXISTS (
                       SELECT 1 FROM pg_namespace
                       WHERE nspname = ? AND nspowner = role.oid
                   ) AS owns_schema,
                   EXISTS (
                       SELECT 1 FROM pg_class
                       JOIN pg_namespace ON pg_namespace.oid = pg_class.relnamespace
                       WHERE pg_namespace.nspname = ?
                         AND pg_class.relkind IN ('r', 'p')
                         AND pg_class.relowner = role.oid
                   ) AS owns_table,
                   EXISTS (
                       SELECT 1 FROM role_tree
                       JOIN pg_roles migration_role ON migration_role.oid = role_tree.role_oid
                       WHERE migration_role.rolname = ?
                   ) AS has_migration_role,
                   (
                       SELECT count(*)
                       FROM pg_class
                       JOIN pg_namespace ON pg_namespace.oid = pg_class.relnamespace
                       WHERE pg_namespace.nspname = ?
                         AND pg_class.relname IN ('tenant', 'tenantuser', 'field', 'action', 'todo')
                         AND pg_class.relrowsecurity
                         AND pg_class.relforcerowsecurity
                   ) AS secured_table_count,
                   (
                       SELECT count(*)
                       FROM pg_policies
                       WHERE schemaname = ?
                         AND tablename IN ('tenant', 'tenantuser', 'field', 'action', 'todo')
                   ) AS policy_count
            FROM pg_roles role
            WHERE role.rolname = current_user
            """;

    private final DataSource dataSource;
    private final JdbcTemplate jdbcTemplate;
    private final String schema;
    private final String migrationRole;

    public PostgresRlsVerifier(
            DataSource dataSource,
            JdbcTemplate jdbcTemplate,
            @Value("${spring.jpa.properties.hibernate.default_schema}") String schema,
            @Value("${spring.flyway.user}") String migrationRole) {
        this.dataSource = dataSource;
        this.jdbcTemplate = jdbcTemplate;
        this.schema = schema;
        this.migrationRole = migrationRole;
    }

    @Override
    public void run(ApplicationArguments args) throws SQLException {
        try (Connection connection = dataSource.getConnection()) {
            if (!"PostgreSQL".equals(connection.getMetaData().getDatabaseProductName())) {
                return;
            }
        }

        Map<String, Object> status = jdbcTemplate.queryForMap(
                ROLE_CHECK,
                schema,
                schema,
                migrationRole,
                schema,
                schema);
        if (Boolean.TRUE.equals(status.get("is_superuser"))
                || Boolean.TRUE.equals(status.get("bypasses_rls"))
                || Boolean.TRUE.equals(status.get("role_switched"))
                || Boolean.TRUE.equals(status.get("owns_schema"))
                || Boolean.TRUE.equals(status.get("owns_table"))
                || Boolean.TRUE.equals(status.get("has_migration_role"))
                || number(status, "secured_table_count") != 5
                || number(status, "policy_count") != 5) {
            throw new IllegalStateException(
                    "PostgreSQL RLS is not safely configured for runtime role; use a non-owner, "
                            + "non-superuser role without BYPASSRLS or migration-role membership, "
                            + "and ensure all five tenant policies are enabled and forced");
        }
    }

    private static long number(Map<String, Object> values, String key) {
        return ((Number) values.get(key)).longValue();
    }
}
