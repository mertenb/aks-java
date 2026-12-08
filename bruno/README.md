# AKS API - Bruno

Diese Collection enthält alle REST-Endpunkte der AKS-API. Öffne in Bruno **Open Collection** und wähle den Ordner `bruno` aus. Importiere nicht die Datei `bruno.json`: Sie ist die Collection-Konfiguration, keine Environment-Datei. Bruno lädt beim Öffnen des Ordners die Environment aus `environments/local.yml`; `local` ist als Standard-Environment gesetzt.

Kopiere die .env-example datei nach .env und setze die Passwörter.
## Anmeldung und Token

1. Passe `loginEmail` in den Environment-Variablen an und hinterlege `loginPassword` im Secrets-Tab.
2. Sende **Authentication > Login**. Das Post-Response-Script speichert `accessToken` und `refreshToken` nach einer erfolgreichen Antwort.
3. Geschützte Requests fügen den Bearer-Token automatisch mit einem Pre-Request-Script hinzu.
4. Sende zum Erneuern **Authentication > Refresh Token**. Die Antwort enthält rotierte Tokens, die wiederum gespeichert werden. Der verwendete Refresh-Token ist danach ungültig.

Token und Passwörter werden als Secret-Environment-Variablen lokal verschlüsselt gespeichert. Für den Tenant-Login nutze **Authentication > Tenant Login**.

## Request-Reihenfolge

- Für Plattform-Admin-Endpunkte melde dich mit dem Plattform-Admin an.
- Für Tenant-Endpunkte melde dich mit `tenantAdminEmail` und `tenantAdminPassword` sowie der `tenantId` des Mandanten an. **Create Tenant** übernimmt die Tenant- und Admin-ID aus der Antwort in die Environment.
- IDs und Suchnamen für einzelne Requests werden über die `local`-Environment-Variablen `tenantId`, `userId`, `fieldId`, `actionId`, `todoId`, `fieldName` und `actionName` gesetzt.

## Enthaltene Endpunkte

- Authentication: Token erstellen und Refresh-Token erneuern
- Plattform-Admin: Tenant erstellen/abrufen, Tenant-Benutzer abrufen und hinzufügen
- Tenant-Benutzer: auflisten, abrufen, anlegen und Rolle ändern
- Fields: auflisten, nach ID/Name abrufen, Actions eines Fields abrufen und anlegen
- Actions: auflisten, nach ID/Name abrufen und anlegen
- Todos: auflisten, abrufen und anlegen

Die Tenant-ID für Field-, Action- und Todo-Endpunkte wird ausschließlich aus dem JWT bezogen.
