-- ---------------------------------------------------------------------------
-- Manuelles UI-Test-Szenario (KEINE Flyway-Migration!)
--
-- Liegt bewusst unter scripts/ und nicht unter src/main/resources/db/migration,
-- damit Flyway es niemals automatisch anwendet (spring.flyway.locations listet
-- nur db/migration/common und db/migration/postgresql).
--
-- Inhalt:
--   Plattform-Admin -> platformadmin@berckemeyer.de (ohne Tenant)
--   Tenant  MandantA -> admin@mandanta.de        (TENANT_ADMIN)
--   Tenant  MandantB -> admin@mandantb.de        (TENANT_ADMIN)
--   Tenant  MandantC -> admin@mandantc.de        (TENANT_ADMIN)
--   user@beratera-b    ist MEMBER in MandantA und MandantB
--   user@beraterc      ist MEMBER in MandantC
--   user@beratera-b-c  ist MEMBER in MandantA, MandantB und MandantC
--
-- Ein Betrieb wird über die Kombination aus Name und Ort identifiziert
-- (uq_tenant_name_location). Das Script adressiert seine Zeilen deshalb
-- immer über beide Spalten, damit gleichnamige Betriebe unberührt bleiben.
--
-- Passwort jedes Mandanten-Kontos: die eigene (klein geschriebene) E-Mail + "&99",
-- z. B. admin@mandanta.de&99. Die Hashes sind fertige BCrypt-Hashes.
--
-- Passwort des Plattform-Admins: lwqerp3ua4qerdwq24adsf (identisch mit
-- PLATFORM_ADMIN_PASSWORD in .envrc und superAdminPassword in bruno/.env).
-- Er wird hier mit angelegt, weil reset-database.sql alle Tabellen löscht und
-- PlatformAdminBootstrap nur beim Start mit gesetzten PLATFORM_ADMIN_*-Variablen
-- provisioniert.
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

-- RLS: als Plattform-Admin sind tenant und tenantuser vollständig sichtbar.
SELECT set_config('app.platform_admin', 'true', TRUE);

-- Vorherigen Lauf entfernen. field/action/todo prüfen ausschließlich
-- app.tenant_id, deshalb wird der Tenant-Kontext je Tenant gesetzt.
DO $$
DECLARE
    scenario RECORD;
BEGIN
    FOR scenario IN
        SELECT id FROM tenant
        WHERE (name, location) IN (
            ('MandantA', '19067 Leezen'),
            ('MandantB', '46509 Xanten'),
            ('MandantC', '43459 Timbuktu'))
    LOOP
        PERFORM set_config('app.tenant_id', scenario.id::text, TRUE);
        DELETE FROM action WHERE tenant_id = scenario.id;
        DELETE FROM field WHERE tenant_id = scenario.id;
        DELETE FROM todo WHERE tenant_id = scenario.id;
    END LOOP;
    PERFORM set_config('app.tenant_id', '', TRUE);
END
$$;

DELETE FROM tenantuser
WHERE tenant_id IN (SELECT id FROM tenant WHERE (name, location) IN (
            ('MandantA', '19067 Leezen'),
            ('MandantB', '46509 Xanten'),
            ('MandantC', '43459 Timbuktu')))
   OR user_id IN (SELECT id FROM "user" WHERE email IN (
        'platformadmin@berckemeyer.de',
        'admin@mandanta.de', 'admin@mandantb.de', 'admin@mandantc.de',
        'user@beratera-b', 'user@beraterc', 'user@beratera-b-c'));

-- refresh_token hängt per ON DELETE CASCADE an "user".
DELETE FROM "user" WHERE email IN (
    'platformadmin@berckemeyer.de',
    'admin@mandanta.de', 'admin@mandantb.de', 'admin@mandantc.de',
    'user@beratera-b', 'user@beraterc', 'user@beratera-b-c');

DELETE FROM tenant
WHERE (name, location) IN (
    ('MandantA', '19067 Leezen'),
    ('MandantB', '46509 Xanten'),
    ('MandantC', '43459 Timbuktu'));

-- Sicherheitsnetz, falls die Rollen nicht per Migration angelegt wurden.
INSERT INTO "role" (name) VALUES ('TENANT_ADMIN'), ('MEMBER')
ON CONFLICT (name) DO NOTHING;

INSERT INTO tenant (name, location) VALUES
    ('MandantA', '19067 Leezen'),
    ('MandantB', '46509 Xanten'),
    ('MandantC', '43459 Timbuktu');

INSERT INTO "user" (email, user_handle, password_hash, platform_admin) VALUES
    ('platformadmin@berckemeyer.de', '8f1b6f1e-0001-4a01-8a01-000000000000', '$2y$10$2kVid67QrlQSu.QO.aZ7FeZot8vB/jCrBwmYV1EezygnUmoCuY1hu', TRUE),
    ('admin@mandanta.de',  '8f1b6f1e-0001-4a01-8a01-000000000001', '$2y$10$j7YCh8Ib8cJSBWcz6SyZnu7DnhjZT12VCJtA6o8Zgaa.sS2LzmX2C', FALSE),
    ('admin@mandantb.de',  '8f1b6f1e-0001-4a01-8a01-000000000002', '$2y$10$vX9qKQ70FX9vnM6KLOBSL.W0VWn83oUJX7DrOUFRolxyM/CtIE5FK', FALSE),
    ('admin@mandantc.de',  '8f1b6f1e-0001-4a01-8a01-000000000003', '$2y$10$wRzSoam.aG/xdRWLa8sp1eSHFOzOg8nMn8Eqgs9YxLDVoPeXn0Cq6', FALSE),
    ('user@beratera-b',    '8f1b6f1e-0001-4a01-8a01-000000000004', '$2y$10$4vh/sAU0AJ7Ss6Wjk/da5.0/TuQWno9Ph79gaLyT3U8DMWvqAmLOy', FALSE),
    ('user@beraterc',      '8f1b6f1e-0001-4a01-8a01-000000000005', '$2y$10$T0LcdJqYcP7UAGz0BIn5SO/XvWGjYPrOLyiOVznoSwNEJVzTsQqjm', FALSE),
    ('user@beratera-b-c',  '8f1b6f1e-0001-4a01-8a01-000000000006', '$2y$10$y2OBZFZ1tQyX1VogEMWlIOV6tbdIEu5V6j6Le.1rD3u7fD4Q6tdtC', FALSE);

INSERT INTO tenantuser (tenant_id, user_id, role_id)
SELECT t.id, u.id, r.id
FROM (VALUES
    ('MandantA', '19067 Leezen', 'admin@mandanta.de', 'TENANT_ADMIN'),
    ('MandantB', '46509 Xanten', 'admin@mandantb.de', 'TENANT_ADMIN'),
    ('MandantC', '43459 Timbuktu', 'admin@mandantc.de', 'TENANT_ADMIN'),
    ('MandantA', '19067 Leezen', 'user@beratera-b',   'MEMBER'),
    ('MandantB', '46509 Xanten', 'user@beratera-b',   'MEMBER'),
    ('MandantC', '43459 Timbuktu', 'user@beraterc',     'MEMBER'),
    ('MandantA', '19067 Leezen', 'user@beratera-b-c', 'MEMBER'),
    ('MandantB', '46509 Xanten', 'user@beratera-b-c', 'MEMBER'),
    ('MandantC', '43459 Timbuktu', 'user@beratera-b-c', 'MEMBER')
) AS seed(tenant_name, tenant_location, user_email, role_name)
JOIN tenant t ON t.name = seed.tenant_name AND t.location = seed.tenant_location
JOIN "user" u ON u.email = seed.user_email
JOIN "role" r ON r.name = seed.role_name;

-- Übersicht für die manuellen Tests (Tenant-IDs für die UI/Bruno notieren).
-- Bewusst noch vor dem COMMIT: der RLS-Kontext gilt nur innerhalb der Transaktion.
SELECT
    t.id AS tenant_id,
    t.name AS tenant,
    t.location,
    u.email,
    tu_role.name AS role
FROM tenant t
JOIN tenantuser tu ON tu.tenant_id = t.id
JOIN "user" u ON u.id = tu.user_id
JOIN "role" tu_role ON tu_role.id = tu.role_id
WHERE (t.name, t.location) IN (
    ('MandantA', '19067 Leezen'),
    ('MandantB', '46509 Xanten'),
    ('MandantC', '43459 Timbuktu'))
ORDER BY t.name, tu_role.name, u.email;

COMMIT;
