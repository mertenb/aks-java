# scripts

Hilfsskripte für lokale Entwicklung und manuelle Tests. Sie gehören **nicht** zum Anwendungsbuild und werden nicht in das Jar gepackt.

## `seed-ui-test-scenario.sql`

Legt ein festes Test-Szenario in der lokalen PostgreSQL-Datenbank an, mit dem sich die Mandanten-Trennung (Tenant-Auswahl und RLS) manuell in der UI durchspielen lässt.

Das Script ist **keine Flyway-Migration**. Es liegt bewusst außerhalb von `src/main/resources/db/migration`, damit Flyway es nie automatisch anwendet. Es ist **wiederholbar**: ein erneuter Lauf entfernt die Szenario-Daten zuerst und legt sie neu an.

### Angelegte Daten

| Tenant | Konto | Passwort | Rolle |
| :--- | :--- | :--- | :--- |
| MandantA | `admin@mandanta.de` | `admin@mandanta.de&99` | TENANT_ADMIN |
| MandantB | `admin@mandantb.de` | `admin@mandantb.de&99` | TENANT_ADMIN |
| MandantC | `admin@mandantc.de` | `admin@mandantc.de&99` | TENANT_ADMIN |
| MandantA + MandantB | `user@beratera-b` | `user@beratera-b&99` | MEMBER |
| MandantC | `user@beraterc` | `user@beraterc&99` | MEMBER |
| MandantA + MandantB + MandantC | `user@beratera-b-c` | `user@beratera-b-c&99` | MEMBER |

Regel für die Passwörter: die eigene, klein geschriebene E-Mail mit angehängtem `&99`. Die Passwörter werden als fertige BCrypt-Hashes (`$2y$10$…`) eingetragen.

### Aufruf

Aus dem Ordner `java/`, mit den Werten aus `.envrc`:

```bash
cd java
set -a; . ./.envrc; set +a
psql "postgresql://$POSTGRES_USER:$POSTGRES_PASSWORD@localhost:5432/$POSTGRES_DB" \
  -v ON_ERROR_STOP=1 -f scripts/seed-ui-test-scenario.sql
```

Am Ende gibt das Script eine Übersicht aller angelegten Tenants, Konten und Rollen aus – die Tenant-IDs sind praktisch für UI- und Bruno-Tests.

Läuft die Anwendung in einem anderen Schema als `app`, das Schema explizit mitgeben:

```bash
psql "postgresql://$POSTGRES_USER:$POSTGRES_PASSWORD@localhost:5432/$POSTGRES_DB" \
  -v ON_ERROR_STOP=1 -v schema=<name> -f scripts/seed-ui-test-scenario.sql
```

### Hinweise

- Das Script läuft als **Runtime-Rolle** (`POSTGRES_USER`, Standard `aks_app`), damit die Row-Level-Security genau wie in der Anwendung greift. Als `aks_migrator` (Tabelleneigentümer) würde RLS nicht angewendet.
- Benötigt PostgreSQL 13+; es werden keine Extensions vorausgesetzt.
- Für die UI-Tests Backend (`./mvnw spring-boot:run`) und Frontend (`npm start` in `../ng`) starten und sich mit einem der Konten oben anmelden.
