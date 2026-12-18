-- ---------------------------------------------------------------------------
-- Setzt das Anwendungsschema zurück (KEINE Flyway-Migration!)
--
-- Löscht ALLE Tabellen im Anwendungsschema – einschließlich
-- flyway_schema_history. Beim nächsten Start des Backends führt Flyway die
-- Migrationen V1 bis V4 erneut aus und legt das Schema leer neu an.
--
-- Das Schema selbst bleibt bestehen. Nur so bleiben die Default-Privilegien
-- (ALTER DEFAULT PRIVILEGES ... GRANT ... TO aks_app) erhalten, ohne die die
-- Laufzeitrolle nach dem Neuanlegen keine Rechte auf die Tabellen hätte.
--
-- Ausführen als Schema-Eigentümer (aks_migrator) oder als Superuser.
-- Die Laufzeitrolle aks_app darf keine Tabellen löschen.
--
-- Details und Aufruf: siehe scripts/README.md
-- ---------------------------------------------------------------------------

-- Die App setzt das Schema über die JDBC-URL; psql braucht es im search_path.
\if :{?schema}
\else
\set schema app
\endif
SET search_path TO :"schema", public;

BEGIN;

-- Alle Tabellen des Schemas löschen. CASCADE macht die Reihenfolge unabhängig
-- von den Fremdschlüsseln zwischen den Tabellen.
SELECT format('DROP TABLE IF EXISTS %I.%I CASCADE', schemaname, tablename)
FROM pg_tables
WHERE schemaname = :'schema'
ORDER BY tablename
\gexec

COMMIT;

-- Kontrolle: hier darf keine Zeile mehr stehen.
SELECT tablename
FROM pg_tables
WHERE schemaname = :'schema'
ORDER BY tablename;
