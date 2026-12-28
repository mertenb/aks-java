# aks

Spring-Boot-REST-API mit JWT-Authentifizierung, Tenants und PostgreSQL Row-Level Security (RLS).

## Voraussetzungen und Datenbankrollen

Datenbankname und Anwendungsschema werden über Umgebungsvariablen `POSTGRES_DB` und `POSTGRES_SCHEMA` (hier in `.envrc` über das Tool 'direnv') konfiguriert. Die Vorgabewerte sind `aks` und `app`; die SQL-Beispiele unten verwenden diese Werte. Flyway und die Anwendung verwenden absichtlich unterschiedliche Datenbankrollen:

- `aks_migrator`: Eigentümer des Schemas und der Migrationstabellen; nur für Flyway
- `aks_app`: Laufzeitrolle ohne `SUPERUSER`, `BYPASSRLS`, Eigentümerschaft an Anwendungstabellen oder Mitgliedschaft in `aks_migrator`

Diese Trennung ist erforderlich: PostgreSQL-Superuser und Rollen mit `BYPASSRLS` umgehen RLS.

### PostgreSQL initial einrichten

Für eine neue, leere Installation zuerst als PostgreSQL-Administrator mit der Wartungsdatenbank verbinden und Datenbank sowie Rollen anlegen:

```bash
psql -d postgres
```
ggf. bei peer auth:
```bash
sudo -u postgres psql -d postgres
```

```sql
CREATE ROLE aks_migrator LOGIN NOSUPERUSER NOBYPASSRLS PASSWORD 'EIGENES_MIGRATOR_PASSWORT';
CREATE ROLE aks_app LOGIN NOSUPERUSER NOBYPASSRLS PASSWORD 'EIGENES_APP_PASSWORT';
CREATE DATABASE aks;
GRANT CONNECT ON DATABASE aks TO aks_migrator, aks_app;
```

Die Beispielpasswörter durch eigene starke Passwörter ersetzen. Danach mit der neuen Datenbank verbinden und Anwendungsschema sowie Berechtigungen einrichten:

```bash
psql -d aks
```

```sql
CREATE SCHEMA app AUTHORIZATION aks_migrator;
GRANT USAGE ON SCHEMA app TO aks_app;
ALTER DEFAULT PRIVILEGES FOR ROLE aks_migrator IN SCHEMA app
  GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO aks_app;
ALTER DEFAULT PRIVILEGES FOR ROLE aks_migrator IN SCHEMA app
  GRANT USAGE, SELECT ON SEQUENCES TO aks_app;
```

Anschließend die Zugangsdaten in `.env` eintragen und die Anwendung starten. Beim ersten Start führt Flyway automatisch `V1` aus und erstellt das gemeinsame Schema einschließlich Refresh-Token-Tabelle; PostgreSQL führt außerdem `V2` für RLS aus. Die Tabellen werden nicht manuell angelegt.

Kopiere die versionierte `.envrc-example` einmalig als `.env` ins Repository-Root und ersetze die Platzhalter. `.env` ist von Git ausgeschlossen. Spring Boot lädt `.env` nicht automatisch. Für einen Terminalstart müssen die Werte zuerst exportiert werden:

```sh
cp .envrc-example .env
# .env bearbeiten und Passwörter sowie JWT_SECRET setzen
set -a
. ./.env
set +a
./mvnw spring-boot:run
```

Setze in `.env` die Passwörter der PostgreSQL-Rollen. `JWT_SECRET` muss ein Base64-kodierter Schlüssel mit mindestens 32 Bytes sein; generiere einen Wert mit `openssl rand -base64 32`. Access-Tokens werden mit HS256 signiert und laufen nach 15 Minuten ab; Refresh-Tokens laufen nach 30 Tagen ab. Nur `POST /api/auth/token` und `POST /api/auth/refresh` sind öffentlich; alle übrigen API-Endpunkte benötigen ein gültiges Bearer-JWT.

Falls noch das frühere Schema `aks` oder eine vorherige Installation im Schema `app` existiert, kann ein Datenbank-Admin die Schemas einmalig neu anlegen. **Das löscht alle Objekte und Daten in beiden Schemas:**

```bash
psql -d aks
```

Dabei als Datenbank-Admin verbinden.

```sql
DROP SCHEMA IF EXISTS aks CASCADE;
DROP SCHEMA IF EXISTS app CASCADE;
CREATE SCHEMA app AUTHORIZATION aks_migrator;
GRANT USAGE ON SCHEMA app TO aks_app;
ALTER DEFAULT PRIVILEGES FOR ROLE aks_migrator IN SCHEMA app
  GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO aks_app;
ALTER DEFAULT PRIVILEGES FOR ROLE aks_migrator IN SCHEMA app
  GRANT USAGE, SELECT ON SEQUENCES TO aks_app;
```

Das Schema darf nicht der Laufzeitrolle `aks_app` gehören.


## Plattform-Admin und Start

Beim ersten Start kann ein globaler Plattform-Admin über diese Variablen provisioniert werden:

```bash
PLATFORM_ADMIN_EMAIL=platform-admin@example.com \
PLATFORM_ADMIN_PASSWORD='mindestens-12-Zeichen' \
./mvnw spring-boot:run
```

Das Passwort wird mit BCrypt gespeichert und muss 12 oder mehr Zeichen sowie höchstens 72 UTF-8-Bytes haben. Ohne beide Variablen wird kein Plattform-Admin angelegt. Nach erfolgreicher Erst-Provisionierung die Bootstrap-Variablen wieder entfernen.

## Tabellen und Rollen

- `tenant`: Mandanten mit Name und Ort; die Kombination aus Name und Ort ist eindeutig
- `"user"`: globale Benutzerkonten mit E-Mail, BCrypt-Passworthash und Plattform-Admin-Kennzeichen
- `"role"`: globale Rollen `TENANT_ADMIN` und `MEMBER`
- `tenantuser`: Zuordnung von Benutzer, Tenant und Rolle
- `field`, `action` und `todo`: jeweils mit verpflichtendem `tenant_id`

Die Namen `user` und `role` sind in SQL gequotet, weil sie PostgreSQL-Schlüsselwörter sind.

RLS ist für `tenant`, `tenantuser`, `field`, `action` und `todo` aktiviert und erzwungen. `user` und `role` sind globale Identitäts-/Rollenstammdaten. Für normale Requests wird der Tenant ausschließlich aus dem signierten JWT übernommen und mit `set_config(..., true)` transaktionslokal an PostgreSQL übergeben. Ohne Tenant-Kontext liefert RLS keine Tenant-Daten. Actions können per zusammengesetztem Fremdschlüssel außerdem nur auf ein Field desselben Tenants verweisen. Beim Start prüft die App, dass die Laufzeitrolle kein Superuser, kein Tabellen-/Schemaeigentümer und nicht Mitglied der Migrationsrolle ist und alle fünf RLS-Policies erzwungen sind; bei falscher Konfiguration startet sie nicht.

## REST-API

### OpenAPI-Spezifikation

`./mvnw verify` startet die Anwendung temporär mit einer isolierten H2-Datenbank und exportiert die SpringDoc-Spezifikation nach `target/generated-sources/openapi.yml`.

### Bruno-Collection

Die vollständige Bruno-Collection mit allen REST-Endpunkten liegt unter [`bruno/`](./bruno/). Öffne in Bruno **Open Collection** und wähle diesen Ordner aus; importiere nicht `bruno.json` einzeln. Bruno lädt dabei auch die Environment aus `bruno/environments/local.bru`, die als Standard gesetzt ist. Für den separaten Environment-Import in Bruno 4.3.0 wähle [`local-environment.example.json`](./bruno/local-environment.example.json). Passe mindestens die Login-Daten und bei Bedarf die IDs und Namen an.

1. Rufe unter **Authentication** zuerst `POST /api/auth/token` auf. Das Post-Response-Script speichert `accessToken` und `refreshToken` nach erfolgreichem Login in der Environment.
2. Geschützte Requests setzen den Bearer-Header automatisch über das Pre-Request-Script des jeweiligen Ordners.
3. Rufe zum Erneuern unter **Authentication** `POST /api/auth/refresh` auf. Das Script speichert beide rotierten Tokens; weitere geschützte Requests verwenden anschließend den neuen Access-Token.

Die Zugangsdaten und Token sind in der Environment als Secret-Variablen markiert. Refresh-Tokens sind einmalig verwendbar. Die Collection enthält Plattform-Admin-, Tenant-, Tenant-User-, Field-, Action- und Todo-Endpunkte.

### Self-service registration

`POST /api/auth/register` is public and creates a tenant together with its first `TENANT_ADMIN` account. The registrant can sign in immediately using the returned tenant ID:

```bash
curl -i -X POST http://localhost:8080/api/auth/register \
  -H 'Content-Type: application/json' \
  -d '{"tenantName":"demo","tenantLocation":"0000 UndefinedLocation","email":"admin@example.com","password":"mindestens-12-Zeichen"}'
```

The response is `201 Created` and includes the tenant ID, name, location, and administrator email. The combination of tenant name and location must be unique, and user emails must be unique; the password policy described above applies.

### Plattform-Admin

`POST /api/tenants` erstellt einen Tenant samt erstem Tenant-Admin. Nur ein Plattform-Admin darf diesen Endpunkt verwenden:

```bash
curl -i -X POST http://localhost:8080/api/tenants \
  -H "Authorization: Bearer $PLATFORM_TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"name":"demo","location":"0000 UndefinedLocation","adminEmail":"admin@example.com","adminPassword":"mindestens-12-Zeichen"}'
```

Die Antwort enthält Tenant-ID, Name, Ort und Admin-ID; der Status ist `201 Created`. Ein Plattform-Admin kann außerdem mit `POST /api/tenants/{tenantId}/users` weitere Mitglieder anlegen.

### Login und Tenant-JWT

Plattform-Admin-Token ohne Tenant:

```bash
curl -X POST http://localhost:8080/api/auth/token \
  -H 'Content-Type: application/json' \
  -d '{"email":"platform-admin@example.com","password":"mindestens-12-Zeichen"}'
```

Tenant-Admin- oder Member-Token: Die Anmeldung prüft, dass der Benutzer dem angegebenen Tenant angehört. Der signierte Token enthält unter anderem `sub`, `tenant_id`, `roles` und `exp`.

```bash
curl -X POST http://localhost:8080/api/auth/token \
  -H 'Content-Type: application/json' \
  -d '{"email":"admin@example.com","password":"mindestens-12-Zeichen","tenantId":2}'
```

`tenantId` ist die ID aus der Antwort beim Tenant-Anlegen (im Beispiel `1`, wenn dies der erste Tenant ist). Die Antwort enthält `accessToken`, `tokenType` (`Bearer`), `expiresIn` sowie `refreshToken` und `refreshExpiresIn` (jeweils Sekunden). Verwende den Access-Token für Tenant-Endpunkte und bewahre den Refresh-Token sicher auf. Um ohne erneute Passworteingabe neue Tokens zu erhalten, sende den Refresh-Token an:

```bash
curl -X POST http://localhost:8080/api/auth/refresh \
  -H 'Content-Type: application/json' \
  -d '{"refreshToken":"<refreshToken aus der Login-Antwort>"}'
```

Jede Erneuerung stellt einen neuen Access- und Refresh-Token aus und macht den verwendeten Refresh-Token ungültig. Eine abgelaufene oder bereits verwendete Refresh-Token-Anfrage wird mit `401 Unauthorized` abgelehnt. Die Berechtigung und Tenant-Mitgliedschaft werden bei der Erneuerung erneut geprüft.

```bash
export TOKEN='<accessToken aus der Login-Antwort>'
```

### Mitglieder verwalten

Nur `TENANT_ADMIN`-Tokens des aktuellen Tenants dürfen diese Endpunkte aufrufen. Ein neuer Benutzer wird mit Passwort angelegt (mindestens 12 Zeichen, höchstens 72 UTF-8-Bytes); für ein bereits existierendes globales Konto wird `password` weggelassen.

```bash
# Mitglieder des JWT-Tenants auflisten
curl http://localhost:8080/api/tenant-users \
  -H "Authorization: Bearer $TOKEN"

# Benutzer anlegen oder einem bestehenden Benutzer Zugriff geben
curl -i -X POST http://localhost:8080/api/tenant-users \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"email":"member@example.com","password":"mindestens-12-Zeichen","role":"MEMBER"}'

# Rolle ändern
curl -X PUT http://localhost:8080/api/tenant-users/2/role \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"role":"TENANT_ADMIN"}'
```

Ein Tenant muss mindestens einen Admin behalten. Rollenänderungen werden in bereits ausgestellten JWTs erst nach deren Ablauf (maximal 15 Minuten) wirksam.

### Field und Action

Die Tenant-ID wird nicht als Header oder Request-Feld übergeben; sie kommt aus dem JWT. Die vorhandenen CRUD-Beispiele funktionieren daher mit einem Tenant-Token:

```bash
# Field anlegen (201 Created, Location-Header)
curl -i -X POST http://localhost:8080/api/fields \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"name":"field-a","fieldNr":42}'

# Action für ein Field anlegen
curl -i -X POST http://localhost:8080/api/actions \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"name":"open","field":{"id":1}}'

# Action ohne Field anlegen
curl -i -X POST http://localhost:8080/api/actions \
  -H "Authorization: Bearer $TOKEN" \
  -H 'Content-Type: application/json' \
  -d '{"name":"standalone"}'

# Field mit allen Actions laden
curl http://localhost:8080/api/fields/1/actions \
  -H "Authorization: Bearer $TOKEN"
```

Ein Field aus einem anderen Tenant ist nicht sichtbar; eine Action kann nicht mit einem Field aus einem anderen Tenant gespeichert werden. Die API enthält außerdem `GET /api/fields`, `GET /api/fields/{id}`, `GET /api/fields/name/{name}`, `GET /api/actions`, `GET /api/actions/{id}`, `GET /api/actions/name/{name}` sowie `GET /api/todos`, `GET /api/todos/{id}` und `POST /api/todos`. Auch diese Endpunkte sind tenant-isoliert.

## Tests

```bash
./mvnw test
```

Die H2-Tests prüfen die gemeinsame Initialmigration und Entity-Mappings. Die zweite Migration aktiviert PostgreSQL-spezifisches RLS und wird nur im PostgreSQL-Laufzeitprofil angewendet.

## Manuelle Tests

Für manuelle UI-Tests (Mandanten-Trennung, Tenant-Auswahl) gibt es ein Seed-Script, das ein festes Szenario aus drei Tenants, drei Tenant-Admins und drei mandantenübergreifenden Benutzern anlegt:

```bash
set -a; . ./.envrc; set +a
psql "postgresql://$POSTGRES_USER:$POSTGRES_PASSWORD@localhost:5432/$POSTGRES_DB" \
  -v ON_ERROR_STOP=1 -f scripts/seed-ui-test-scenario.sql
```

Soll die Datenbank vorher vollständig geleert werden, zuerst `scripts/reset-database.sql` als Schema-Eigentümer ausführen und das Backend neu starten; Flyway legt das Schema dann leer neu an.

Konten, Passwörter und Details: [scripts/README.md](scripts/README.md).
