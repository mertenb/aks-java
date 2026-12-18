# scripts

Hilfsskripte für lokale Entwicklung und manuelle Tests. Sie gehören **nicht** zum Anwendungsbuild und werden nicht in das Jar gepackt.

## `seed-ui-test-scenario.sql`

Legt ein festes Test-Szenario in der lokalen PostgreSQL-Datenbank an, mit dem sich die Mandanten-Trennung (Tenant-Auswahl und RLS) manuell in der UI durchspielen lässt.

Das Script ist **keine Flyway-Migration**. Es liegt bewusst außerhalb von `src/main/resources/db/migration`, damit Flyway es nie automatisch anwendet. Es ist **wiederholbar**: ein erneuter Lauf entfernt die Szenario-Daten zuerst und legt sie neu an.

### Angelegte Daten

| Tenant                         | Ort            | Konto               | Passwort               | Rolle        |
| :----------------------------- | :------------- | :------------------ | :--------------------- | :----------- |
| MandantA                       | 19067 Cambs    | `admin@mandanta.de` | `admin@mandanta.de&99` | TENANT_ADMIN |
| MandantB                       | 46509 Xanten   | `admin@mandantb.de` | `admin@mandantb.de&99` | TENANT_ADMIN |
| MandantC                       | 43459 Timbuktu | `admin@mandantc.de` | `admin@mandantc.de&99` | TENANT_ADMIN |
| MandantA + MandantB            | 19067 Cambs    | `user@beratera-b`   | `user@beratera-b&99`   | MEMBER       |
| MandantC                       | 46509 Xanten   | `user@beraterc`     | `user@beraterc&99`     | MEMBER       |
| MandantA + MandantB + MandantC | 43459 Timbuktu | `user@beratera-b-c` | `user@beratera-b-c&99` | MEMBER       |

Regel für die Passwörter: die eigene, klein geschriebene E-Mail mit angehängtem `&99`. Die Passwörter werden als fertige BCrypt-Hashes (`$2y$10$…`) eingetragen.

 Ein Betrieb wird über die Kombination aus Name und Ort identifiziert (`uq_tenant_name_location`); das Script adressiert seine Zeilen deshalb immer über beide Spalten und lässt gleichnamige Betriebe an anderen Orten unberührt.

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
