# Installation, Version und Update

Diese Anleitung gilt für den Betrieb einer Installation mit der Betriebsvorlage `deploy/compose.yaml` (TASK-132, DEC-162). Die Vorführung im Hauptverzeichnis (`compose.yaml`, [DEMO.md](DEMO.md)) bleibt davon unberührt und ist kein Betrieb. Sicherung und Wiederherstellung stehen in [BACKUP_RESTORE.md](BACKUP_RESTORE.md), die Anforderungen an den Betrieb in [OPERATIONS.md](OPERATIONS.md).

## Überblick

| Teil | Was es ist |
|---|---|
| Version | Schema `MAJOR.MINOR.PATCH`, entsteht nur, wenn Holger auf main ein Tag `vMAJOR.MINOR.PATCH` setzt |
| Images | `ghcr.io/1uedev/task-manager` und `ghcr.io/1uedev/task-manager-backup`, nur über den Digest; der Dienst `images` lehnt jede andere Angabe ab, auch ein Tag (TASK-136) |
| Betriebsvorlage | `deploy/compose.yaml` mit Caddy (TLS), Webprozess, Ausführer, PostgreSQL und Sicherungsdienst; `deploy/compose.proxy.yaml` für einen eigenen Proxy statt Caddy |
| Datenbankrollen | Verwaltung (`taskmanager`), Migration (`taskmanager_migrate`, besitzt das Schema), Laufzeit (`taskmanager_app`, nur Zeilen), Sicherung (`taskmanager_backup`) |
| Schemaänderung | genau einmal je Update mit `docker compose run --rm migrate`; Webprozess und Ausführer ändern das Schema nie und dürfen es mit ihrer Rolle auch nicht |
| Rückkehr | nur durch Rücksicherung des Sicherungspunkts von vor dem Update, nie durch ein älteres Image |

## Versionsmatrix

Geprüft und unterstützt ist genau diese Zusammenstellung. Anderes ist bis zu einer eigenen Prüfung nicht unterstützt (Regel 2 von TASK-131).

| Bestandteil | Version | Herkunft |
|---|---|---|
| Betriebssystem des Hosts | Ubuntu 24.04 LTS, x86 64 | Betreiber |
| Docker Engine und Docker Compose | die bei der Freigabe gewartete Version, im Freigabebericht festgehalten (TASK-134) | Betreiber |
| Anwendung | Java 25 (Eclipse Temurin JRE), im Image | Release |
| PostgreSQL | 18.6, Container aus der Lieferung | Vorlage, über Digest |
| TLS Einstieg | Caddy 2.10.2 | Vorlage, über Digest |
| Sicherung | restic 0.18.1 mit den Werkzeugen von PostgreSQL 18.6 | Release (`task-manager-backup`) |

Eine eigene PostgreSQL 18 Instanz des Kunden ist erlaubt, wenn die Sicherung nach demselben Verfahren läuft; die Vorlage geht von der mitgelieferten aus.

## Voraussetzungen

- Ein Host nach der Messreferenz aus [OPERATIONS.md](OPERATIONS.md) (4 vCPU, 16 GB RAM, SSD). Die Grenzen der Vorlage folgen deren Budgets: Webprozess 4 GB und 2 CPU, Ausführer 2 GB und 1 CPU, PostgreSQL 6 GB und 2 CPU, Caddy 256 MB, Sicherung 1 GB; sie lassen sich in `deploy/.env` ändern.
- Ein Name im DNS, der auf den Host zeigt, und die Ports 80 und 443. Für ein Zertifikat über ACME müssen beide aus dem Internet erreichbar sein; mit eigenem Zertifikat reicht 443 im eigenen Netz.
- Ein Sicherungsziel auf einem anderen Rechner: S3 kompatibler Objektspeicher oder SFTP ([BACKUP_RESTORE.md](BACKUP_RESTORE.md)).
- Lesezugriff auf zwei Registries: `ghcr.io` für die beiden Images des Release und `docker.io` für PostgreSQL und Caddy, beide über den Digest in `compose.yaml`. Solange die Pakete in `ghcr.io/1uedev` nicht öffentlich sind, meldet sich der Host mit einem Token mit dem Recht `read:packages` an (`docker login ghcr.io`). Ein eigener Spiegel ist möglich, wenn er dieselben Digests liefert; die Namen in `compose.yaml` und die Prüfung in `check-images.sh` sind dann anzupassen.

## Installation

1. **Release holen.** Aus dem Release der gewünschten Version `task-manager-VERSION-deploy.tar.gz` und `SHA256SUMS-VERSION` laden, mit `sha256sum --check --ignore-missing SHA256SUMS-VERSION` prüfen und entpacken. Das Paket hat den Aufbau des Repositorys: `deploy/` mit `compose.yaml`, `compose.proxy.yaml`, `Caddyfile`, `check-images.sh`, `db-init.sh`, `db-roles.sh`, `db-roles.sql`, `archive-wal.sh`, `restore-place.sh` und `.env.example` mit den Digests genau dieser Version, `docs/` mit dieser Anleitung, [BACKUP_RESTORE.md](BACKUP_RESTORE.md), [OPERATIONS.md](OPERATIONS.md) und den Anleitungen, auf die sie verweisen, Die Probe der Rücksicherung und alle weiteren Verweise führen auf das Repository beim Tag der Version, weil sie Buildkontexte und Demodaten des Quellstands brauchen (TASK-137). Der Workflow `Release` prüft das Paket vor der Veröffentlichung entpackt in einem frischen Verzeichnis (`tools/release/check-package.sh`). Alle folgenden Befehle laufen im Verzeichnis `deploy/`.
2. **Einstellungen anlegen.** `.env.example` nach `.env` kopieren und mit `chmod 600 .env` schützen. Domain, TLS Art, Sicherungsziel eintragen; die vier Datenbankpasswörter, das Sicherungspasswort und den Schlüssel mit `openssl rand -base64 32` erzeugen. `TASK_MANAGER_SECRET_KEY`, das Sicherungspasswort und die Zugangsdaten des Ziels zusätzlich getrennt vom Host ablegen und prüfen, dass sie dort lesbar sind (Regel 9 von TASK-131).
3. **Zertifikat.** Mit `TASK_MANAGER_TLS=acme` holt Caddy das Zertifikat selbst. Mit `TASK_MANAGER_TLS=own` liegen `certificate.pem` (mit Zwischenzertifikaten) und `key.pem` im Verzeichnis `TASK_MANAGER_TLS_DIR` (Vorgabe `./tls`), lesbar für den Container. Mit einem eigenen Proxy entfällt dieser Schritt (siehe unten).
4. **Images prüfen und holen:** `docker compose run --rm images`, dann `docker compose pull`. In `.env` stehen nur die beiden Digests `TASK_MANAGER_IMAGE_DIGEST` und `TASK_MANAGER_BACKUP_IMAGE_DIGEST` aus `digests-VERSION.env`; `compose.yaml` setzt sie hinter die festen Namen `ghcr.io/1uedev/task-manager@` und `ghcr.io/1uedev/task-manager-backup@`. Damit kann bei keinem Befehl ein Tag an ihre Stelle treten, auch nicht bei `pull`, `up --no-deps` oder `run --no-deps`: Docker lehnt die Angabe als ungültige Referenz ab (TASK-137). Der Dienst `images` nennt einen falschen Wert vorher mit Grund und meldet sonst `both images are referenced by digest`.
5. **Schema anlegen:** `docker compose run --rm migrate`. Die Datenbank legt beim ersten Start die Rollen an (`db-roles.sh`); `migrate` meldet sich als `taskmanager_migrate` an und meldet `Migrations applied: N` und die Schemaversion.
6. **Erste Verwaltung:** `docker compose run --rm app bootstrap-admin <Anmeldename>`. Das Einmalpasswort steht nur in dieser Ausgabe.
7. **Starten:** `docker compose up -d`. Danach unter `https://<Domain>` anmelden und das Passwort ändern.
8. **Sicherung prüfen:** `docker compose logs backup` zeigt nach spätestens 15 Minuten `point NAME complete (database up to ...)`. Vor der ersten Nutzung einmal die Probe aus [BACKUP_RESTORE.md](BACKUP_RESTORE.md) durchgehen und die Vorlage für Zuständigkeiten ausfüllen.

Die Vorlage gibt keinem Container den Docker Socket und keinen privilegierten Modus. Webprozess, Ausführer und Caddy laufen mit schreibgeschütztem Dateisystem, ohne Linux Capabilities (Caddy nur mit dem Recht, Port 80 und 443 zu öffnen) und ohne Rechteerweiterung. Daten liegen nur in den benannten Volumes `db-data`, `files-data`, `wal-archive`, `backup-state`, `restore-target`, `caddy-data` und `caddy-config`; ein Austausch der Container behält sie (Prüffall O01). Das Image enthält keine Passwörter und keine Schlüssel.

Das Zugriffsprotokoll von Caddy hält Methode, Pfad ohne Query, Status und Dauer fest, nie Query, Referrer, Cookies oder `Authorization`: die Rückkehr einer Git Anmeldung trägt dort Code und Zustand (TASK-136, `tools/caddy/check-log.sh` prüft es mit einer synthetischen Rückkehr).

## Datenbankrollen

`db-roles.sql` legt vier Rollen fest (TASK-136):

| Rolle | Wer sie benutzt | Darf |
|---|---|---|
| `taskmanager` (`TASK_MANAGER_DB_PASSWORD`) | nur der Betreiber für Verwaltung und `db-roles.sh` | alles; kein Prozess der Anwendung meldet sich damit an |
| `taskmanager_migrate` (`TASK_MANAGER_MIGRATE_DB_PASSWORD`) | nur `migrate` | besitzt Schema, Tabellen, Folgen und Funktionen, darf sie ändern |
| `taskmanager_app` (`TASK_MANAGER_APP_DB_PASSWORD`) | Webprozess, Ausführer und alle anderen Befehle | Zeilen lesen und schreiben, Folgen benutzen, Funktionen ausführen; keine Tabelle anlegen, ändern, leeren oder löschen, keine Rollen |
| `taskmanager_backup` (`TASK_MANAGER_BACKUP_DB_PASSWORD`) | der Sicherungsdienst | Replikation für die Basissicherung, Wiederherstellungspunkt und Wechsel des Schreibprotokolls, die Migrationshistorie, die Liste der gespeicherten Inhalte und die Sperre der Bereinigung (Migration V0072); keine Inhalte der Anwendung |

`db-roles.sh` läuft bei der Anlage der Datenbank von selbst und bei jedem Update ein weiteres Mal (Schritt 5 dort); jeder Lauf bringt die Rollen auf diesen Stand. **Übergang für Installationen aus der Zeit vor TASK-136:** Dort besitzt `taskmanager` alle Objekte und Webprozess und Ausführer melden sich damit an. Der Update Schritt mit `db-roles.sh` überträgt alle Tabellen, Sichten, Folgen, Funktionen und Typen an `taskmanager_migrate`, gibt `taskmanager_app` die Rechte auf Zeilen und nimmt `taskmanager_backup` das Leserecht auf alle Tabellen; danach melden sich die Prozesse mit ihren eigenen Rollen an. Vorher die beiden neuen Passwörter in `.env` eintragen.

**Eigentümer der Erweiterung `pg_trgm`** (Suche nach Tags, V0033): PostgreSQL kann eine Erweiterung keinem anderen Eigentümer übergeben; sie behält die Rolle, die sie angelegt hat (TASK-139). In einer neuen Installation und in einer aus der Zeit vor TASK-136 ist das `taskmanager`, in einer Installation mit der Vorlage von TASK-136 `taskmanager_migrate`, weil dort V0033 mit dieser Rolle lief. Beides ist ein unterstützter Zustand und bleibt nach jedem Update so; nie gehört sie `taskmanager_app`. Ihre Funktionen gehören immer dem Eigentümer der Erweiterung, `taskmanager_app` darf sie ausführen und nichts an ihr ändern. Den Eigentümer zeigt `docker compose exec db psql -U taskmanager -d taskmanager -c "select pg_get_userbyid(extowner) from pg_extension where extname = 'pg_trgm'"`.

## Eigener Proxy des Kunden

Ein vorhandener Proxy darf Caddy ersetzen. Der Weg ist vollständig in der Lieferung:

1. In `.env` die Zeilen `COMPOSE_FILE=compose.yaml:compose.proxy.yaml` und `TASK_MANAGER_PROXY_BIND=127.0.0.1:8080` aktivieren. Docker Compose liest damit bei jedem Befehl beide Dateien; `caddy` startet nicht, Port 80 und 443 bleiben frei, und der Webprozess ist nur unter `TASK_MANAGER_PROXY_BIND` erreichbar. Für einen Proxy auf demselben Rechner bleibt es bei `127.0.0.1`.
   **Proxy auf einem anderen Rechner.** Die Adresse allein begrenzt nur die Schnittstelle, nicht wer sie erreicht. Die Quelle muss zusätzlich begrenzt werden (TASK-137), auf eine von zwei Arten:
   - ein eigenes Netz nur zwischen Proxy und Host (eigenes VLAN oder eine Punkt zu Punkt Verbindung wie WireGuard), und `TASK_MANAGER_PROXY_BIND` auf die Adresse des Hosts in genau diesem Netz, oder
   - eine Regel der Host Firewall, die den Port nur für die Adresse des Proxys öffnet. Docker umgeht Regeln in `INPUT` für veröffentlichte Ports; die Regel gehört deshalb in die Kette `DOCKER-USER`, zum Beispiel `iptables -I DOCKER-USER -p tcp -m conntrack --ctorigdst <Adresse des Hosts> --ctorigdstport <Port> --ctdir ORIGINAL ! -s <Adresse des Proxys> -j DROP` mit Adresse und Port aus `TASK_MANAGER_PROXY_BIND` (bei mehreren Schnittstellen zusätzlich mit `-i <Schnittstelle>`), dauerhaft gespeichert. Die Regel prüft den ursprünglichen Zielendpunkt vor der Adressumsetzung von Docker; ein `--dport 8080` träfe nach der Umsetzung auch andere Dienste des Hosts mit demselben Port im Container (TASK-139, H4). `--ctdir ORIGINAL` beschränkt sie auf Pakete in der Richtung, in der die Verbindung aufgebaut wurde: Die Antworten des Containers an den Proxy tragen im Verbindungseintrag denselben ursprünglichen Zielendpunkt, aber die Adresse des Containers als Quelle, und würden ohne diese Angabe ebenfalls verworfen (TASK-140).
   Danach den Zugang dreifach prüfen: vom Proxy liefert `curl -sS -o /dev/null -w '%{http_code}\n' -H 'Host: <Domain>' http://<Adresse>:<Port>/actuator/health/readiness` den Status `200`; das belegt zugleich den Antwortverkehr, denn ohne die Antworten des Containers käme kein Status an. Ein größerer Abruf vom Proxy, etwa `curl -sS -o /dev/null -w '%{http_code} %{size_download}\n' -H 'Host: <Domain>' http://<Adresse>:<Port>/`, zeigt `200` mit der vollen Größe der Startseite, also auch Antworten über mehrere Pakete. Von einem zweiten Rechner im selben Netz endet derselbe Aufruf ohne Verbindung (Zeitüberschreitung oder abgelehnt), und `iptables -L DOCKER-USER -v -n` zeigt danach bei der Regel gezählte Pakete. Alles mit Datum festhalten; ohne die Prüfung vom zweiten Rechner gilt der Zugang nicht als begrenzt. Nie `0.0.0.0` in einem offenen Netz.
2. `TASK_MANAGER_DOMAIN` bleibt der Name, unter dem Browser die Installation erreichen; die Vorlage setzt daraus `TASK_MANAGER_PUBLIC_URL=https://<Domain>`. `TASK_MANAGER_TLS` und das Zertifikat entfallen.
3. Der Proxy muss:
   - TLS beenden und nur HTTPS anbieten; der Sitzungscookie ist immer `Secure`,
   - `Host` unverändert weitergeben und `X-Forwarded-For`, `X-Forwarded-Proto` und `X-Forwarded-Host` setzen,
   - Anfragen bis 30 MB annehmen (Anhänge bis 25 MB) und Antworten nicht puffern müssen,
   - Lesezeiten von mindestens 60 Sekunden erlauben,
   - `Strict-Transport-Security` setzen,
   - in seinem Zugriffsprotokoll Query und Referrer weglassen oder kürzen, wie es die Vorlage für Caddy tut.
4. Weiter mit Schritt 4 der Installation. Updates und Rückkehr laufen ebenso, nur ohne `caddy` in den Befehlen.

## Was der Start prüft

Nur der Containerbefehl `migrate` ändert das Schema. Die Vorlage startet jeden Prozess der Anwendung über den Einstiegspunkt `java -jar /app/app.jar operations`; ein so gestarteter Prozess prüft immer nur und migriert nie, gleich was `TASK_MANAGER_SCHEMA_MODE`, ein Profil, eine Umgebungsvariable oder eine andere Schreibweise sagt: ein anderer Wert als leer oder `verify` wird mit Meldung abgelehnt (TASK-137). Webprozess, Ausführer und alle anderen Befehle laufen damit wie `TASK_MANAGER_SCHEMA_MODE=verify` (Prüffall O11). Für `migrate` und `verify` ist die Prüfung Bedingung des Starts: abgeschaltetes Flyway und jede geänderte Flyway Einstellung der wirksamen Konfiguration (Ablage der Migrationen, Ziel, Historientabelle, Schemas, Baseline, Reihenfolge, Prüfungen, Namensregeln, Platzhalter, eigene Migrationen und Resolver und weitere) werden abgelehnt, ebenso ein Image, das keine seiner Migrationen findet, und ein Prozess, der ohne Prüfung bis zum Start käme, bricht ab. Die Laufzeitrolle darf die Migrationshistorie und die Sperre der Bereinigung seit V0073 nur lesen.

| Lage | Verhalten |
|---|---|
| Schema passt zum Image | Start |
| Migrationen fehlen | kein Start, Meldung „… migration(s) are missing … run the command 'migrate' once“ |
| Datenbank neuer als das Image | kein Start, Meldung „… newer than this image …“; auch `migrate` lehnt mit Rückgabewert 2 ab |
| eine Migration ist früher gescheitert | kein Start, Meldung „… failed in an earlier run …“; Rückkehr zum Punkt von vor dem Update |
| eine Migration scheitert in diesem Lauf von `migrate` | Rückgabewert 2, Meldung „A migration failed in this run; the schema stays at version … Do not start any version on this database: return …“ mit der Ursache; weiter mit „Rückkehr“ |
| geänderte Flyway Einstellungen | kein Start, Meldung „The schema check refuses changed Flyway settings (…)“ mit den Namen; verglichen wird jeder Wert der wirksamen Flyway Konfiguration außer den Verbindungsparametern (Datenquelle, Adresse, Konto, Treiber, Wiederholungen, Protokollierung), auch Platzhalter, Callbacks und Anlage von Schemas (TASK-139); seit TASK-140 auch JDBC Eigenschaften und Kerberos Datei. Seit TASK-146 bleiben nur die Zwischenspeicher außen vor, die Flyway beim Gebrauch füllt (Werte, deren Name mit `cached` beginnt), sodass eine mit `load()` geladene und benutzte Konfiguration mit den Einstellungen des Images besteht; ClassLoader und Plugins müssen genau die des Images sein, ohne Ausnahme für einen Klassenlader des Webservers, und jeder Spring Start bindet sich an diesen Klassenlader. Grenze: der Suchpfad wird über `current_schemas(false)` geprüft, das nicht vorhandene oder nicht durchsuchbare Schemas weglässt; eine gesetzte Option, die heute ebenfalls nur `public` ergibt, ist daran allein nicht zu erkennen |
| Verbindung in einem anderen Schema | kein Start, Meldung „The database connection uses the schema(s) […]“; der Suchpfad der Verbindung muss genau `public` sein, gleich ob `currentSchema`, `options` oder eine Einstellung von Rolle oder Datenbank ihn ändert (TASK-140) |
| eine der beiden Imageangaben in `.env` ist kein Digest oder eine Angabe der Form vor TASK-137 steht darin | kein Start dieses Prozesses, auch bei `run --no-deps`, Rückgabewert 2 (Sicherungsdienst 1), Meldung „Refused: <Name> must be the digest …“ (TASK-139) |
| unbekannter Wert von `TASK_MANAGER_SCHEMA_MODE` | kein Start, Meldung nennt die erlaubten Werte `migrate` und `verify`, nie den Wert selbst |

`migrate` läuft genau einmal: Flyway sperrt seine Historie, ein zweiter Lauf zur selben Zeit wartet und findet nichts mehr zu tun, ein späterer meldet `Migrations applied: 0`. Rückgabewerte: 0 erledigt oder schon aktuell, 2 abgelehnt oder in diesem Lauf gescheitert, 1 unerwarteter Fehler. Die Vorführung startet ohne `operations` und migriert wie bisher beim Start (`TASK_MANAGER_SCHEMA_MODE` leer oder `migrate`).

## Update

Ein Update unterbricht den Betrieb für die Dauer von `migrate` und dem Start, in der Regel wenige Minuten.

1. **Hinweise der Version lesen.** Das Release nennt die Digests und Besonderheiten. Das Paket der bisherigen Version aufbewahren; es ist Teil des Rückwegs.
2. **Sicherungspunkt anlegen.** Über den laufenden Dienst: `docker compose exec backup /opt/backup/entrypoint.sh once` legt sofort einen Punkt an und meldet `point NAME complete (database up to ...)`. Macht der Dienst gerade selbst einen Punkt, meldet der Befehl `another point is being made; this one waits for it` und beginnt danach; beide teilen eine Sperre im Volume `backup-state` (TASK-136). Jeder Punkt und jede Basis erhalten einen eigenen Namen, auch zwei Läufe in derselben Sekunde (TASK-137). Den Namen notieren; er ist der Rückweg. Nur bei angehaltenem Dienst `backup` gilt stattdessen `docker compose run --rm backup once`.
3. **Anhalten:** `docker compose stop app worker caddy`.
4. **Neue Version eintragen:** eine Kopie von `deploy/` mit `.env` als Paket der bisherigen Version aufbewahren. Dann alle Dateien aus `deploy/` des neuen Pakets über die bisherigen legen, `.env` behalten und darin `TASK_MANAGER_IMAGE_DIGEST` und `TASK_MANAGER_BACKUP_IMAGE_DIGEST` auf die beiden Zeilen aus `digests-VERSION.env` des Release setzen; die Zeilen `TASK_MANAGER_IMAGE` und `TASK_MANAGER_BACKUP_IMAGE` aus der Zeit vor TASK-137 entfernen, der Dienst `images` lehnt sie ab. Neue Einstellungen aus `.env.example` übernehmen (seit TASK-136 `TASK_MANAGER_MIGRATE_DB_PASSWORD` und `TASK_MANAGER_APP_DB_PASSWORD`). Dann `docker compose run --rm images` und `docker compose pull`.
5. **Rollen nachführen:** `docker compose up -d --wait db` (wartet, bis die Datenbank Verbindungen annimmt), dann `docker compose exec db sh /opt/taskmanager/db-roles.sh`. Der Befehl ist bei jedem Update gefahrlos und überträgt beim ersten Mal die Objekte einer älteren Installation an die Migrationsrolle.
6. **Schema ändern:** `docker compose run --rm migrate`, genau einmal.
7. **Starten:** `docker compose up -d`.
8. **Kernabläufe prüfen:** anmelden, Projekt öffnen, Ticket ändern, suchen, Anhang hochladen und herunterladen, Seite der Hintergrundaufträge ansehen.

## Rückkehr

Es gibt keinen Weg zurück über ein älteres Image: die Datenbank ist dann neuer als das Image, und der Start wird abgelehnt. Das gilt auch, wenn `migrate` in einem Lauf scheitert: Migrationen vor der gescheiterten sind dann schon bestätigt, und `migrate` meldet mit Rückgabewert 2 die Version, auf der das Schema steht, und verweist auf diesen Abschnitt. Der einzige Rückweg ist die Rücksicherung des Punkts aus Schritt 2 mit dem Paket und der `.env` der vorherigen Version aus Schritt 4. Was nach diesem Punkt geschrieben wurde, geht dabei verloren; deshalb wird früh entschieden. `tools/update/update-check.sh` geht genau diese Schritte durch: Punkt vor dem Wechsel, eine synthetische nächste Version, deren zweite neue Migration wirklich scheitert, Rückkehr mit dem aufbewahrten Paket bis zum Vergleich aller Inhalte (TASK-137).

Jeder Block dieses Abschnitts beginnt mit derselben Kontrolle: er trägt den Namen dieser Installation fest ein (in der Vorlage `task-manager`), liest den Namen des Projekts im aktuellen Verzeichnis und bricht ab, bevor er etwas anhält, holt, zurückspielt oder löscht, wenn beide nicht übereinstimmen (TASK-146). Wer im Verzeichnis einer anderen Installation steht, bekommt bei jedem Block `abgebrochen: Projekt ... statt ..., nichts geändert`. Heißt die Installation anders, in jedem Block die Zeile `expected=` anpassen. Die Blöcke laufen in einer eigenen Shell, ein Abbruch schließt das Terminal nicht.

1. **Kontrollieren**, nur lesend, vor allem anderen: der Block hält nichts an und ändert nichts. Er prüft den Namen des Projekts und dass `task-manager_db-data` und `task-manager_files-data` zu dieser Installation gehören, und meldet `Kontrolle bestanden`. Fehlt die Meldung, hier aufhören: dann liegt das Verzeichnis einer anderen Installation vor.
   ```sh
   (
     set -eu
     expected=task-manager        # der Name dieser Installation
     project=$(docker compose config --format json | python3 -c 'import json,sys; print(json.load(sys.stdin)["name"])')
     [ "$project" = "$expected" ] || { echo "abgebrochen: Projekt $project statt $expected, nichts geändert" >&2; exit 1; }
     for volume in db-data files-data; do
       [ "$(docker volume inspect -f '{{index .Labels "com.docker.compose.project"}}' "${expected}_$volume")" = "$expected" ] \
         && [ "$(docker volume inspect -f '{{index .Labels "com.docker.compose.volume"}}' "${expected}_$volume")" = "$volume" ] \
         || { echo "abgebrochen: ${expected}_$volume gehört nicht zu $expected, nichts geändert" >&2; exit 1; }
     done
     echo "Kontrolle bestanden: $expected mit ${expected}_db-data und ${expected}_files-data"
   )
   ```
2. **Anhalten:**
   ```sh
   (
     set -eu
     expected=task-manager        # der Name dieser Installation
     project=$(docker compose config --format json | python3 -c 'import json,sys; print(json.load(sys.stdin)["name"])')
     [ "$project" = "$expected" ] || { echo "abgebrochen: Projekt $project statt $expected, nichts geändert" >&2; exit 1; }
     docker compose stop
   )
   ```
3. **Vorherige Version eintragen:** `deploy/` und `.env` aus dem aufbewahrten Paket der vorherigen Version zurücklegen. Die `.env` aus der Zeit des Punkts gehört dazu, weil die zurückgespielte Datenbank die Passwörter ihrer Rollen mitbringt. Dann Images prüfen und holen. Wer innerhalb derselben Version zurückkehrt, überspringt diesen Schritt.
   ```sh
   (
     set -eu
     expected=task-manager        # der Name dieser Installation
     project=$(docker compose config --format json | python3 -c 'import json,sys; print(json.load(sys.stdin)["name"])')
     [ "$project" = "$expected" ] || { echo "abgebrochen: Projekt $project statt $expected, nichts geändert" >&2; exit 1; }
     docker compose run --rm images
     docker compose pull
   )
   ```
4. **Punkt zurückspielen und beweisen:** In `point=` den Namen aus Update Schritt 2 eintragen. Der Block prüft, dass der Punkt in der Liste steht, spielt genau ihn zurück und bricht ab, wenn die Meldung `point NAME restored and proven` fehlt; dann nicht weitermachen.
   ```sh
   (
     set -eu
     expected=task-manager        # der Name dieser Installation
     project=$(docker compose config --format json | python3 -c 'import json,sys; print(json.load(sys.stdin)["name"])')
     [ "$project" = "$expected" ] || { echo "abgebrochen: Projekt $project statt $expected, nichts geändert" >&2; exit 1; }
     point=NAME                   # der Name aus Update Schritt 2
     points=$(docker compose run --rm --no-deps backup points)
     printf '%s\n' "$points" | grep -F -- "$point" > /dev/null \
       || { echo "abgebrochen: der Punkt $point steht nicht in der Liste" >&2; exit 1; }
     result=$(docker compose run --rm --no-deps backup restore /restore "$point")
     printf '%s\n' "$result"
     printf '%s\n' "$result" | grep -F "point $point restored and proven" > /dev/null \
       || { echo "abgebrochen: der Punkt $point ist nicht bewiesen zurückgespielt" >&2; exit 1; }
   )
   ```
5. **Daten des gescheiterten Updates entfernen**, in drei getrennten Blöcken (TASK-139): Container entfernen, sichern, löschen. Der Löschblock prüft Projekt, Volumes und Sicherung selbst noch einmal.
   1. **Container entfernen:**
      ```sh
      (
        set -eu
        expected=task-manager        # der Name dieser Installation
        project=$(docker compose config --format json | python3 -c 'import json,sys; print(json.load(sys.stdin)["name"])')
        [ "$project" = "$expected" ] || { echo "abgebrochen: Projekt $project statt $expected, nichts geändert" >&2; exit 1; }
        for volume in db-data files-data; do
          [ "$(docker volume inspect -f '{{index .Labels "com.docker.compose.project"}}' "${expected}_$volume")" = "$expected" ] \
            && [ "$(docker volume inspect -f '{{index .Labels "com.docker.compose.volume"}}' "${expected}_$volume")" = "$volume" ] \
            || { echo "abgebrochen: ${expected}_$volume gehört nicht zu $expected, nichts geändert" >&2; exit 1; }
        done
        docker compose down
      )
      ```
   2. **Sichern, wenn der Stand des gescheiterten Updates zur Analyse bleiben soll:** Jeder Versuch legt im aktuellen Verzeichnis ein eigenes, neues Verzeichnis `gescheitert-ZEIT-ZUFALL` an (TASK-146) und trägt es in die Datei `sicherung-neueste` als jüngsten Versuch ein (TASK-156). Gleich nach der Prüfung des Projekts entfernt er diese Datei; damit ist jede ältere Löschfreigabe entzogen, auch wenn der Versuch danach an den Volumes, an einem noch laufenden Container, an der Uhr, am Anlegen des Verzeichnisses oder an einem Archiv scheitert (TASK-156). Eingetragen wird nur ein Verzeichnis, das dieser Versuch selbst angelegt hat. Welcher Versuch der jüngste ist, bestimmt also die Reihenfolge der Läufe, nicht der Name und nicht die Uhr. Der Block bricht beim ersten Fehler ab und solange noch ein Container eines der beiden Volumes benutzt. Nur wenn beide Archive vollständig lesbar sind, schreibt er zuletzt die Datei `satz` mit Projekt, Anlagezeit jedes Volumes und Prüfsumme jedes Archivs und meldet `beide Archive vollständig in gescheitert-ZEIT-ZUFALL`:
      ```sh
      (
        set -eu
        expected=task-manager        # der Name dieser Installation
        project=$(docker compose config --format json | python3 -c 'import json,sys; print(json.load(sys.stdin)["name"])')
        [ "$project" = "$expected" ] || { echo "abgebrochen: Projekt $project statt $expected, nichts geändert" >&2; exit 1; }
        rm -f sicherung-neueste      # entzieht jede ältere Löschfreigabe, gleich nach der Projektprüfung
        for volume in db-data files-data; do
          [ "$(docker volume inspect -f '{{index .Labels "com.docker.compose.project"}}' "${expected}_$volume")" = "$expected" ] \
            && [ "$(docker volume inspect -f '{{index .Labels "com.docker.compose.volume"}}' "${expected}_$volume")" = "$volume" ] \
            || { echo "abgebrochen: ${expected}_$volume gehört nicht zu $expected, nichts geändert" >&2; exit 1; }
          [ -z "$(docker ps -aq --filter "volume=${expected}_$volume")" ] \
            || { echo "abgebrochen: ein Container benutzt noch ${expected}_$volume, zuerst Container entfernen" >&2; exit 1; }
        done
        now=$(date -u +%Y%m%dT%H%M%SZ)
        unique=$(od -An -N4 -tx1 /dev/urandom | tr -d ' \n')
        [ "${#now}" -eq 16 ] && [ "${#unique}" -eq 8 ] || { echo "abgebrochen: kein Name für den Versuch" >&2; exit 1; }
        attempt=gescheitert-$now-$unique
        mkdir "$attempt"             # ein vorhandenes Verzeichnis wird nie zu diesem Versuch
        printf '%s %s\n' "$expected" "$attempt" > sicherung-neueste.neu
        mv sicherung-neueste.neu sicherung-neueste
        printf 'projekt %s\n' "$expected" > "$attempt/satz.neu"
        for volume in db-data files-data; do
          docker run --rm -v "${expected}_$volume:/from:ro" -v "$PWD/$attempt:/to" --entrypoint tar \
            postgres:18.6@sha256:74935e72241653ca55e0414067e6d8763aceb8a810eb51b452253ec3dcfc4336 \
            -czf "/to/$volume.tar.gz" -C /from .
          tar -tzf "$attempt/$volume.tar.gz" > /dev/null
          created=$(docker volume inspect -f '{{.CreatedAt}}' "${expected}_$volume")
          sum=$(sha256sum < "$attempt/$volume.tar.gz" | cut -d ' ' -f 1)
          printf '%s %s %s\n' "$volume" "$created" "$sum" >> "$attempt/satz.neu"
        done
        mv "$attempt/satz.neu" "$attempt/satz"
        echo "beide Archive vollständig in $attempt"
      )
      ```
      Fehlt die Meldung, ist die Sicherung unvollständig: die Ursache beheben und den Block wiederholen, nicht löschen. Ein unvollständiger Versuch bleibt als Verzeichnis ohne `satz` liegen und sperrt das Löschen, bis ein neuerer Versuch vollständig ist. Nur ein falsches Projekt oder eine fehlende Vorlage lässt die Eintragung stehen, denn das Verzeichnis kann dann zu einer anderen Installation gehören; jeder spätere Abbruch, auch an einem fremden Volume oder einem noch laufenden Container, hat sie schon entzogen, und erst ein neuer vollständiger Versuch gibt das Löschen wieder frei. Die Eintragung gilt je Verzeichnis: Sichern und Löschen laufen im selben Verzeichnis, nicht in einer Kopie von `deploy/`.
   3. **Löschen**, erst wenn 2 gemeldet hat oder bewusst ausgelassen ist. Solange `archive=ja` steht, löscht der Block nur, wenn `sicherung-neueste` im aktuellen Verzeichnis genau eine Zeile mit diesem Projekt und einem Versuch `gescheitert-…` nennt, dieser Versuch vollständig ist und genau diese Volumes dieser Installation sichert: `satz` nennt dieses Projekt, die Anlagezeit beider Volumes stimmt noch, beide Archive haben die notierte Prüfsumme und sind lesbar. Ältere vollständige Versuche zählen nicht, sobald ein neuerer Versuch begonnen hat, auch mit zurückgestellter Uhr, in derselben Sekunde oder bei einem Fehler vor dem Anlegen seines Verzeichnisses (TASK-156). Sonst meldet er den Grund und löscht nichts. Wer bewusst nicht sichert, setzt `archive=nein`:
      ```sh
      (
        set -eu
        expected=task-manager        # der Name dieser Installation
        project=$(docker compose config --format json | python3 -c 'import json,sys; print(json.load(sys.stdin)["name"])')
        [ "$project" = "$expected" ] || { echo "abgebrochen: Projekt $project statt $expected, nichts geändert" >&2; exit 1; }
        archive=ja                   # nein nur, wenn Schritt 2 bewusst ausgelassen ist
        for volume in db-data files-data; do
          [ "$(docker volume inspect -f '{{index .Labels "com.docker.compose.project"}}' "${expected}_$volume")" = "$expected" ] \
            && [ "$(docker volume inspect -f '{{index .Labels "com.docker.compose.volume"}}' "${expected}_$volume")" = "$volume" ] \
            || { echo "abgebrochen: ${expected}_$volume gehört nicht zu $expected, nichts geändert" >&2; exit 1; }
          [ -z "$(docker ps -aq --filter "volume=${expected}_$volume")" ] \
            || { echo "abgebrochen: ein Container benutzt noch ${expected}_$volume" >&2; exit 1; }
        done
        if [ "$archive" != nein ]; then
          attempt=
          if [ -f sicherung-neueste ] && [ "$(wc -l < sicherung-neueste)" -eq 1 ]; then
            read -r owner attempt rest < sicherung-neueste
            [ "$owner" = "$expected" ] && [ -z "$rest" ] || attempt=
          fi
          case "$attempt" in gescheitert-*[!0-9A-Za-z-]* | */* ) attempt= ;; gescheitert-?*) ;; *) attempt= ;; esac
          [ -n "$attempt" ] && [ -d "$attempt" ] && [ -f "$attempt/satz" ] \
            || { echo "abgebrochen: der neueste Sicherungsversuch ${attempt:-(keiner)} ist nicht vollständig" >&2; exit 1; }
          [ "$(sed -n 1p "$attempt/satz")" = "projekt $expected" ] && [ "$(wc -l < "$attempt/satz")" -eq 3 ] \
            || { echo "abgebrochen: $attempt sichert nicht $expected" >&2; exit 1; }
          for volume in db-data files-data; do
            [ -f "$attempt/$volume.tar.gz" ] || { echo "abgebrochen: $attempt/$volume.tar.gz fehlt" >&2; exit 1; }
            created=$(docker volume inspect -f '{{.CreatedAt}}' "${expected}_$volume")
            sum=$(sha256sum < "$attempt/$volume.tar.gz" | cut -d ' ' -f 1)
            grep -Fx "$volume $created $sum" "$attempt/satz" > /dev/null \
              || { echo "abgebrochen: $attempt/$volume.tar.gz gehört nicht zu diesem Volume oder ist verändert" >&2; exit 1; }
            tar -tzf "$attempt/$volume.tar.gz" > /dev/null 2>&1 \
              || { echo "abgebrochen: $attempt/$volume.tar.gz ist unvollständig" >&2; exit 1; }
          done
        fi
        docker volume rm "${expected}_db-data" "${expected}_files-data"
      )
      ```
   Alle anderen Volumes bleiben, auch das Ziel der Rücksicherung. Zwischen Sichern und Löschen wird nichts gestartet; die Prüfung bindet den Satz an Projekt, Volumes und Archivinhalt, nicht an Schreibvorgänge eines dazwischen gestarteten Containers.
6. **An ihren Platz legen:**
   ```sh
   (
     set -eu
     expected=task-manager        # der Name dieser Installation
     project=$(docker compose config --format json | python3 -c 'import json,sys; print(json.load(sys.stdin)["name"])')
     [ "$project" = "$expected" ] || { echo "abgebrochen: Projekt $project statt $expected, nichts geändert" >&2; exit 1; }
     docker compose run --rm restore-place
     docker compose up -d --wait db
   )
   ```
7. **Freigeben:** In `person=` den eigenen Namen eintragen. Rückgabewert 0: weiter. Rückgabewert 3: Inhalte fehlen oder sind beschädigt; nicht starten, sondern nach [BACKUP_RESTORE.md](BACKUP_RESTORE.md) einen anderen Punkt prüfen. 2 oder 1: nichts ist geändert, Meldung lesen.
   ```sh
   (
     set -eu
     expected=task-manager        # der Name dieser Installation
     project=$(docker compose config --format json | python3 -c 'import json,sys; print(json.load(sys.stdin)["name"])')
     [ "$project" = "$expected" ] || { echo "abgebrochen: Projekt $project statt $expected, nichts geändert" >&2; exit 1; }
     person="Name der Person"
     docker compose run --rm app after-restore "$person"
   )
   ```
8. **Rechte abgleichen:** die von `after-restore` genannten Konten mit Rechten für das ganze Unternehmen durchsehen und Sperren oder Entzüge seit dem Punkt nachziehen, bevor jemand arbeitet (Schritt 8 in [BACKUP_RESTORE.md](BACKUP_RESTORE.md)).
9. **Starten:** Die Vormerkung schreibt die Rücksicherung in ihrer abgeschotteten Instanz als `taskmanager` (`TASK_MANAGER_RESTORE_DB_USER`).
   ```sh
   (
     set -eu
     expected=task-manager        # der Name dieser Installation
     project=$(docker compose config --format json | python3 -c 'import json,sys; print(json.load(sys.stdin)["name"])')
     [ "$project" = "$expected" ] || { echo "abgebrochen: Projekt $project statt $expected, nichts geändert" >&2; exit 1; }
     docker compose up -d
   )
   ```
10. **Kernabläufe prüfen** wie nach einem Update.

## Prüfung im Repository

| Workflow | Wann | Was |
|---|---|---|
| Update | bei Änderungen an Migrationen, Start der Anwendung (`TaskManagerApplication`, `application.yaml`), Betriebsmodul, Vorlage, Demodaten, dieser Anleitung oder Prüfung, auf Anforderung | nimmt als ältere Version das neueste veröffentlichte Release, das nicht dieser Stand ist und in seiner Geschichte liegt, mit Vorlage und Digests aus dem Release; nur solange kein stabiles Release veröffentlicht ist, den festen Stand vor Paket A18 auf main, gebaut. Gibt es Releases, aber keinen passenden Vorgänger, bricht die Prüfung mit eigenem Grund ab (TASK-137). Installiert die ältere Version hinter TLS mit Demodaten, Anhang und Wikibild, aktualisiert nach dieser Anleitung und prüft: ein Tag wird von der Vorlage bei `pull`, `up --no-deps` und `run --no-deps` abgelehnt, Rollen übertragen, ein synthetischer Fehler von `db-roles.sh` bei vollständiger Protokollierung zeigt kein Passwort, Start vor `migrate` abgelehnt, alle Zeilen aller Tabellen, die der Seed füllt (ohne eine benannte Liste technischer Tabellen), und jede Datei des Dateispeichers unverändert, mit einem absichtlichen Verlust als Gegenprobe, Kernabläufe mit Suche nach dem geänderten Ticket, aktivem Ausführer, Hoch und Herunterladen vor und nach dem Austausch der Container, Laufzeitrolle ohne Schemarechte, ein eigener Punkt neben einem laufenden des Dienstes, ein Update auf eine synthetische nächste Version, deren Migration wirklich scheitert, und die Rückkehr mit Paket und `.env` der vorherigen Version auf genau diesen Punkt, die Metadaten der Images ohne Geheimnisse und die Härtung der Container. Seit TASK-139 außerdem: je eine falsche Imageangabe neben einer gültigen bei `run --no-deps`, je Phase ein frisch fällig gemachter und erfolgreich beendeter Auftrag `files.cleanup`, jede Dateilesung einzeln geprüft, der Löschblock aus „Rückkehr“ erst mit falschem, dann mit richtigem Namen, und ein gespeicherter Fehler einer dem Image unbekannten Migration mit eigener Meldung. Seit TASK-140 außerdem: der Archivblock aus „Rückkehr“ mit einem gescheiterten ersten Archiv, nach dem er ohne zweites Archiv und ohne Erfolgsmeldung abbricht und der Löschblock ohne beide Archive nichts löscht, dann mit zwei vollständigen Archiven. Seit TASK-146 statt dessen: alle zehn Blöcke aus „Rückkehr“ in ihrer Reihenfolge, wie `tools/update/guide_blocks.py` sie liest, zuerst jeder unter einem falschen Namen ohne jede Änderung an Containern und Volumes, dann die Rückkehr mit zwei vollständigen Sicherungsversuchen und einem dritten, dessen erstes Archiv scheitert (seit TASK-156 unter zurückgestellter Uhr, sodass sein Name vor den vollständigen steht), nach dem der Löschblock nichts löscht, und einem vierten vollständigen, nach dem er löscht. Der Bericht `update-run.json` nennt Basis mit Tag oder Commit, Ziel, Images und die geprüften Tabellen |
| Release | von Hand auf main gestartet mit einem Tag `vMAJOR.MINOR.PATCH`, dessen Commit im Stand von main beim Start liegt, nicht vor dem frühesten veröffentlichbaren Stand und ohne eigenen Tag Auslöser (Job `check`, nur Code von main), nach Holgers Freigabe in der Umgebung `release` | baut beide Images, erzeugt Komponentenverzeichnis (SPDX) und Schwachstellenbericht, veröffentlicht in `ghcr.io/1uedev` und legt Digests, Berichte, Prüfsummen und das Paket der Vorlage zur Version; das Release ist bis zum erneuten Abgleich des Tags ein Entwurf (TASK-140); das Tag wird vor dem ersten Push in `ghcr.io` verglichen, das veröffentlichte Release muss sich als unveränderlich melden, und nach einem Fehler nennt der letzte Schritt jedes gepushte Image und ein bestehendes Release (TASK-146); seit TASK-156 auch nach der Anmeldung vor jedem Push, und der letzte Schritt nennt Paketversionen und Release mit ihren Nummern, auch ohne Digest und als Entwurf. `tests/test_release_tools.py` führt die Schritte des Workflows mit Ersatz für Docker und GitHub aus |
| Restore | wöchentlich und bei Änderungen am Sicherungsweg | die Probe aus [BACKUP_RESTORE.md](BACKUP_RESTORE.md) |

Ohne Tag wird nichts veröffentlicht. Die Prüfung des Tags (`tools/release/check-tag.sh`) und das Paket (`tools/release/bundle.py`, mit Prüfung jedes Verweises) testet `tests/test_release_tools.py` ohne Veröffentlichung.

## Veröffentlichen einer Version

Drei Einstellungen des Repositorys sorgen dafür, dass nur Holger eine Version veröffentlicht und eine veröffentlichte Version fest bleibt (TASK-136, TASK-137, TASK-139, TASK-146). Holger richtet sie vor dem ersten Lauf einmal ein und bestätigt die Kontrollen; ohne sie wartet der Workflow `Release` nicht auf eine Freigabe. Die Einrichtung ist sein offener Schritt.

1. **Umgebung `release`:** Settings, Environments, New environment `release`. Unter „Deployment protection rules“ „Required reviewers“ mit Holgers persönlichem Konto als einzigem Prüfer, kein Team und keine Rolle, „Prevent self-review“ aus, damit er selbst freigeben kann. „Allow administrators to bypass configured protection rules“ ausschalten, damit auch ein Konto mit Administratorrechten ohne seine Freigabe nichts veröffentlicht. Unter „Deployment branches and tags“ „Selected branches and tags“ mit genau der Regel für den Branch `main`, weil der Lauf auf main startet. Der Job `release` läuft erst nach seiner Freigabe an; vorher gibt es kein Token mit `packages: write`.
2. **Tag Regelsatz mit persönlicher Ausnahme:** Der Einstellungsdialog bietet für die „Bypass list“ Rollen, Teams und Apps an; die persönliche Ausnahme für ein einzelnes Konto legt die REST Schnittstelle mit dem Typ `User` an. Mit der GitHub CLI, angemeldet als Holger:

   ```sh
   LOGIN=holgers-login                      # Holgers persönlicher GitHub Login
   ID=$(gh api "users/$LOGIN" --jq .id)     # die feste Kontonummer, nicht der Name
   gh api -X POST repos/1uedev/task-manager/rulesets --input - <<JSON
   {"name": "Versionen", "target": "tag", "enforcement": "active",
    "conditions": {"ref_name": {"include": ["refs/tags/v*"], "exclude": []}},
    "rules": [{"type": "creation"}, {"type": "update"}, {"type": "deletion"}, {"type": "non_fast_forward"}],
    "bypass_actors": [{"actor_id": $ID, "actor_type": "User", "bypass_mode": "always"}]}
   JSON
   ```

   **Kontrolle des eingetragenen Kontos:** `gh api repos/1uedev/task-manager/rulesets --jq '.[] | select(.name == "Versionen") | .id'` nennt die Nummer des Regelsatzes, `gh api repos/1uedev/task-manager/rulesets/NUMMER --jq '[.enforcement, .bypass_actors]'` muss genau `"active"` und eine Liste mit einem einzigen Eintrag zeigen: `actor_type` `User` und `actor_id` gleich der Ausgabe von `gh api users/$LOGIN --jq .id`. Jeder weitere Eintrag, eine Rolle wie „Repository admin“ (`RepositoryRole`), ein Team oder eine App (`Integration`) ist zu entfernen. Die Liste auch nach jeder Änderung an Rechten oder Konten des Repositorys so prüfen.

   **Ablehnung eines anderen Kontos:** Mit einem zweiten Konto mit Schreibrecht, wenn es eines gibt, wird `git tag v0.0.0 && git push origin v0.0.0` abgelehnt, mit einem Hinweis auf die Regeln des Repositorys; danach das lokale Tag mit `git tag -d v0.0.0` löschen. Ohne zweites Konto belegt die Kontrolle oben mit genau einem Eintrag `User` die Regel. Holger setzt mit seinem Konto sein erstes Tag wie unter 3; ist die Ausnahme nicht wirksam, lehnt GitHub auch seinen Push ab, und der Regelsatz ist zu prüfen.
3. **Unveränderliche Releases, vor dem ersten Lauf (TASK-146):** Settings, General, Abschnitt „Releases“, „Enable release immutability“ einschalten, oder als Holger `gh api -X PUT repos/1uedev/task-manager/immutable-releases`. Danach lässt GitHub Tag und Dateien eines veröffentlichten Releases nicht mehr ändern, auch nicht durch Holger; die Zuordnung von Version und Commit bleibt nach der Veröffentlichung fest. **Kontrolle vor jeder Freigabe eines Laufs:** `gh api repos/1uedev/task-manager/immutable-releases` muss `"enabled":true` zeigen; sonst die Freigabe ablehnen und die Einstellung zuerst einschalten. Der Workflow selbst kann diese Einstellung nicht lesen (sie braucht Verwaltungsrechte, die sein Token nicht hat). Er prüft deshalb nach der Veröffentlichung, dass GitHub das Release als unveränderlich meldet (`immutable` gleich `true`), und scheitert sonst mit dem Hinweis, das Release zurückzuziehen.
4. **Tag prüfen, setzen und Lauf starten:** Das Tag wird vor dem Push mit derselben Prüfung geprüft, die der Job `check` später ausführt, aus dem Stand von main und gegen genau diesen Stand. Abgelehnt wird es lokal gelöscht und nie gepusht. Die Prüfung wird zuerst in eine eigene Datei gelesen; scheitert das Lesen oder ist die Datei leer, bricht der Block ab, bevor ein Tag entsteht. Gepusht wird nur, wenn die Prüfung mit Erfolg endet und genau Version und Commit dieses Tags nennt; eine Prüfung, die nichts oder etwas anderes meldet, gilt als abgelehnt (TASK-156). In `tag=` die Version und in `commit=` den gewünschten Commit von main eintragen:

   ```sh
   (
     set -eu
     tag=vX.Y.Z
     commit=COMMIT
     git fetch origin main
     reference=$(git rev-parse --verify 'origin/main^{commit}')
     checker=$(mktemp)
     trap 'rm -f "$checker"' EXIT
     git show "$reference:tools/release/check-tag.sh" > "$checker"
     [ -s "$checker" ] || { echo "abgebrochen: die Prüfung aus main ist leer, $tag wird nicht gesetzt" >&2; exit 1; }
     git tag "$tag" "$commit"
     if result=$(bash "$checker" "$tag" "$reference") \
         && [ "$result" = "${tag#v} $(git rev-parse --verify "refs/tags/$tag^{commit}")" ]; then
       echo "$result"
       git push origin "$tag"
     else
       git tag -d "$tag"
       echo "abgebrochen: $tag wird nicht gepusht" >&2
       exit 1
     fi
   )
   ```

   Danach unter Actions den Workflow `Release` mit „Run workflow“ auf dem Branch `main` starten und `vX.Y.Z` als Tag eintragen (oder `gh workflow run release.yml --ref main -f tag=vX.Y.Z`). Workflow und Prüfung kommen damit aus dem Stand von main, auf dem der Lauf startet, nie aus dem Tag (TASK-139). Der Job `check` holt vom Tag nur die Git Objekte, führt keinen Code des Tags aus und prüft mit Leserechten Form `vMAJOR.MINOR.PATCH` und dass der Commit des Tags in der Geschichte genau dieses Stands von main liegt. **Referenzzeitpunkt** ist der Start des Laufs: Ein Commit, der erst danach auf main kommt, wird abgelehnt; dann den Lauf neu starten. Ein Lauf auf einem anderen Branch wird abgelehnt. Vor der Freigabe die Kontrolle aus Schritt 3 wiederholen; erst nach der Freigabe läuft im Job `release` Code des Tags, der genau den geprüften Commit baut und abbricht, wenn das Tag inzwischen auf einen anderen zeigt.

   **Frühester veröffentlichbarer Stand (TASK-140, TASK-146):** `tools/release/first-releasable` nennt den ersten Commit von main, dessen Workflow `Release` nur noch von Hand startet (Merge von PR #360). Der Job `check` liest diese Datei aus dem Stand von main und lehnt ein Tag auf einem älteren Commit ab. Außerdem liest er die Workflows des getaggten Commits, ohne ihren Code auszuführen, und lehnt bei jedem Zweifel ab: einen Lesefehler, einen fehlenden Workflow `Release`, einen Workflow `Release`, dessen Schlüssel `on` auf oberster Ebene etwas anderes nennt als genau das eine Ereignis `workflow_dispatch` als Block (also auch `push` oder `create` als einzelner Wert, als Liste, als Abbildung in einer Zeile, neben einem anderen Ereignis, ein zweites `on`, ein Schlüssel, den YAML als wahr liest, Tabulatoren), und jeden anderen Workflow, der Pakete oder Inhalte schreiben darf oder seine Rechte den Voreinstellungen des Repositorys überlässt. Die Rechte der anderen Workflows liest er seit TASK-156 als YAML Baum mit entschlüsselten Schlüsseln und Werten (auch `\x`, `\u` und `\U` in doppelt quotierten Werten), auf Ebene des Workflows und jedes Jobs: ein Job ohne eigene Rechte erbt die des Workflows, fehlen beide, wird abgelehnt. Abgelehnt wird auch jede Schreibweise, deren Bedeutung der Leser nicht sicher feststellen kann: Anker, Verweise, Typangaben, Merge oder komplexe Schlüssel, doppelte Schlüssel, ein weiteres Dokument, Werte über mehrere Zeilen, Blockwerte als Recht, unbekannte Rechte und Werte. Wie GitHub die Rechte selbst auswertet, belegt diese Prüfung nicht; sie lässt nur Formen zu, deren Lesart eindeutig ist. **Historische Auslöser:** Die älteren Stände von main (TASK-132 bis TASK-137) enthalten noch einen Workflow, der beim Push eines Tags `v*` von selbst startet, und GitHub nimmt dabei den Workflow des getaggten Commits. Ab TASK-136 wartet dessen Job `release` auf die Umgebung `release`, die nur den Branch `main` zulässt und einen Lauf auf einem Tag nicht freigibt; der Stand aus TASK-132 und TASK-135 kennt die Umgebung noch nicht. Schutz ist dort der Tag Regelsatz aus Schritt 2, der nur Holger Tags setzen lässt, und die Prüfung vor dem Push aus Schritt 4. Darum Schritt 2 vor jedem ersten Tag einrichten. Startet trotzdem ein solcher alter Lauf: ihn unter Actions sofort abbrechen, eine wartende Freigabe ablehnen, dann wie unter „Rückweg nach einem Fehler“ zuerst ein entstandenes Release, dann das Tag, dann die Pakete in `ghcr.io` entfernen.

   **Abgleich vor der Veröffentlichung (TASK-140, TASK-146):** Der Job `release` vergleicht den Commit, auf den das Tag in `origin` zeigt, mit dem geprüften vor der Anmeldung bei `ghcr.io` und nach ihr unmittelbar vor jedem der beiden Pushes (TASK-156), legt das Release danach als Entwurf an und vergleicht unmittelbar davor und danach erneut. Zeigt es vor einem Push woanders hin, wird dieses und jedes weitere Image nicht gepusht und nichts veröffentlicht. Zeigt es später woanders hin, wird der Entwurf gelöscht und nichts veröffentlicht; die schon gepushten Images bleiben aber in `ghcr.io`. Erst dann wird der Entwurf veröffentlicht und das Tag ein letztes Mal verglichen.

   **Rückweg nach einem Fehler (TASK-146):** Scheitert der Job `release` nach dem ersten Push, nennt sein letzter Schritt „Way back after a failure“ jedes gepushte Image mit Tag und Digest und dazu die Nummer seiner Paketversion in `ghcr.io`; ist ein Push abgebrochen, bevor ein Digest bekannt war, sucht er die Version über das Tag, mit dem gepusht wurde, und sagt ausdrücklich, wenn die Registry keine hat. Ein Release zu diesem Tag nennt er mit seiner Nummer, auch als Entwurf; er sucht es dafür auf allen Seiten der Liste der Releases, denn einen Entwurf findet GitHub nur dort und nie über sein Tag (TASK-156). Dann in dieser Reihenfolge:
   1. **Release zurückziehen**, wenn eines genannt ist: `gh api --paginate 'repos/1uedev/task-manager/releases?per_page=100' --jq '.[] | select(.tag_name == "vX.Y.Z") | .id'` nennt die Nummer, auch eines Entwurfs, `gh api -X DELETE repos/1uedev/task-manager/releases/NUMMER` löscht es. Ein Entwurf ist noch nicht veröffentlicht und wird nur gelöscht. Die Abfrage über das Tag (`releases/tags/vX.Y.Z`) findet keine Entwürfe und taugt dafür nicht.
   2. **Tag löschen:** `git push origin :refs/tags/vX.Y.Z` und lokal `git tag -d vX.Y.Z`. War das Release schon veröffentlicht und unveränderlich, bleibt der Name des Tags bei GitHub gesperrt und wird nicht neu vergeben; die nächste Version bekommt eine neue Nummer.
   3. **Images in `ghcr.io` löschen:** unter Packages die Pakete `task-manager` und `task-manager-backup`, „Package settings“, „Manage versions“, die Version mit dem genannten Digest löschen. Oder mit der GitHub CLI und dem Recht `delete:packages`: `gh api --paginate "users/1uedev/packages/container/task-manager/versions?per_page=100" --jq '.[] | select(.name == "sha256:...") | .id'` nennt die Nummer, ohne bekannten Digest `--jq '.[] | select(.metadata.container.tags | index(["X.Y.Z"])) | .id'` über das Tag, `gh api -X DELETE users/1uedev/packages/container/task-manager/versions/NUMMER` löscht sie. `1uedev` ist ein persönliches Konto; gehört das Repository später einer Organisation, statt `users/1uedev` den Pfad `orgs/NAME` verwenden. Dasselbe für `task-manager-backup`.
   4. **Kontrolle:** Die Paketlisten aller Seiten nennen weder einen der Digests noch das Tag `X.Y.Z`, die Abfrage der Liste der Releases aus 1 gibt nichts mehr aus (auch keinen Entwurf), und `git ls-remote origin refs/tags/vX.Y.Z` gibt nichts aus.

   Meldet der letzte Vergleich eine Abweichung oder fehlt die Meldung `immutable`, gilt dasselbe: das veröffentlichte Release ist zurückzuziehen.

Grenze: Wer Holgers Konto benutzt, kann für GitHub Holger sein. Ein gemeinsam genutztes Konto lässt sich durch keine dieser Einstellungen von ihm unterscheiden; sein Konto deshalb mit eigenem zweitem Faktor schützen und nicht teilen.

Ob ein Befund des Schwachstellenberichts eine Freigabe verhindert, entscheidet die V1 Freigabeprüfung (TASK-134).

## Betriebszustand und Überwachung

Seit TASK-133 (DEC-163) zeigt die Anwendung ihren Betriebszustand, ohne selbst Alarme zu senden, Telemetrie zu übertragen oder eine Fernwartung zu öffnen.

**Seite „Betrieb“.** Sie erscheint für Personen mit dem Unternehmensrecht `operations.read` und zeigt Version und Schemaversion, Datenbank, Dateispeicher, Aufträge im Hintergrund, Antworten per Mail, Postfächer und das Alter des letzten vollständigen Sicherungspunkts, jeweils als `ok`, `warning` oder `critical`. Die Rechteliste wird beim ersten Start der Unternehmensverwaltung (`bootstrap-admin`) vollständig vergeben. **Bestehende Installationen** vergeben `operations.read` einmal in der Gruppenverwaltung (Seite „Gruppen“), weil keine Migration Rechte verteilt. Portalkonten können das Recht nie erhalten.

| Bereich | Warnung | Kritisch |
|---|---|---|
| Dateispeicher | ab 70 Prozent belegt | ab 85 Prozent oder nicht lesbar |
| Aufträge im Hintergrund | in den letzten 24 Stunden gescheitert | Rückstau (fälliger Auftrag älter als 15 Minuten oder kein Ausführer) |
| Antworten per Mail | gescheitert oder ungewiss | |
| Postfächer | eingeschaltet und seit 15 Minuten ohne erfolgreichen Abruf, oder aktueller Fehler | |
| Sicherung | Alter über 30 Minuten oder noch nie gemeldet | Alter über 45 Minuten |
| Datenbank | | nicht erreichbar |

Der Zustand ist der schlechteste Wert. Ein Ausfall von KI oder Git senkt ihn nie, weil beides die Kernanwendung nicht unbenutzbar macht.

**Überwachungsendpunkt.** `GET /api/v1/operations/status` antwortet mit dem Bericht ohne Namen von Postfächern und ohne Fachinhalt. Er ist an kein Konto gebunden und akzeptiert nur den Schlüssel der Installation als `Authorization: Bearer SCHLÜSSEL`. Den Schlüssel erzeugt der Betreiber selbst und trägt ihn als `TASK_MANAGER_MONITORING_KEY` in die `.env` ein (32 bis 256 sichtbare Zeichen ohne Leerzeichen, zum Beispiel `openssl rand -hex 32`); ohne Eintrag ist der Endpunkt aus und antwortet 404. Antworten: 200 bei `ok` und `warning`, 503 bei `critical`, 401 ohne oder mit falschem Schlüssel. Der Schlüssel öffnet nichts anderes. Ein Schlüsselwechsel ist ein Eintrag in `.env` und ein Neustart des Webprozesses.

```
curl -fsS -H "Authorization: Bearer $KEY" https://tasks.example.com/api/v1/operations/status
```

Wer den Endpunkt von außen abfragt, bekommt bei 503 auch den Totalausfall der Datenbank als Bericht (`critical`), nicht als Fehlerseite. Ein vollständiger Ausfall der Anwendung bleibt Sache einer externen Prüfung.

**Sicherung.** `docker compose run --rm backup backup-status` prüft das Sicherungsziel direkt (Stufen 30 und 45 Minuten, Exitcode 0, 1, 2 oder 3); Einzelheiten stehen in [BACKUP_RESTORE.md](BACKUP_RESTORE.md).

**Speichergrenze.** Ab 90 Prozent belegtem Dateispeicher lehnt die Anwendung neue Anhänge und Wikibilder mit 507 ab (`attachment.storage_full`, `image.storage_full`); vorhandene Dateien bleiben lesbar, nichts wird gelöscht. Mails mit Anhang, die in diesem Zustand eintreffen, bleiben unverarbeitet und werden erneut versucht, sobald Platz ist.

**Diagnosepaket.** `docker compose run --rm app diagnostics` schreibt ein JSON Objekt auf die Standardausgabe: Version, Revision, Einstellungen ohne Geheimnisse (Datenbank nur als Host, Port, Name und Benutzer, Schlüssel und Passwörter nur als „configured“ oder „not configured“), den Zustand wie oben ohne Postfachnamen und die letzten gescheiterten Aufträge mit Art, Fehlercode und Protokollkennung. Es enthält keinen Text eines Tickets oder einer Mail, keinen Auftragsinhalt und keinen Schlüssel. Das Paket gehört in eine Anfrage nach Hilfe; der Betreiber prüft es vorher durch Lesen.

## Ausgehende Verbindungen

Zusätzlich zu der Liste in [BACKUP_RESTORE.md](BACKUP_RESTORE.md):

| Ziel | Zweck | Ohne Verbindung |
|---|---|---|
| ACME Dienst (Let's Encrypt), nur mit `TASK_MANAGER_TLS=acme` | Zertifikat und Erneuerung | das vorhandene Zertifikat gilt bis zu seinem Ablauf; danach eigenes Zertifikat |
| `ghcr.io` | die Images der Anwendung und des Sicherungsdienstes bei Installation und Update | die laufende Installation arbeitet weiter |
| `docker.io` | PostgreSQL und Caddy bei Installation und Update | die laufende Installation arbeitet weiter |

Es gibt keine Telemetrie und keine Verbindung zum Hersteller.

## Grenzen

1. Updates unterbrechen den Betrieb; unterbrechungsfreie und automatische Updates gehören nicht zu V1.
2. Die Debian Pakete im Image des Sicherungsdienstes (ssh Client) kommen beim Bau aus den Paketquellen und sind nicht einzeln festgelegt; das Komponentenverzeichnis der Version hält sie fest, und der Workflow `Release` nennt die Version von `openssh-client` daraus und bricht ab, wenn sie fehlt.
3. Der Weg vom festen Stand vor Paket A18 kennt den Sicherungsdienst noch nicht; Installationen beginnen mit der ersten Version, die ihn enthält. Bis zum ersten Release belegt die Updateprüfung die Rückkehr mit dem Paar aus diesem Stand und einer synthetischen nächsten Version; das Holen privater Images aus `ghcr.io` mit Anmeldung läuft erst ab dem ersten Release mit, die Prüfung der Releasedateien testet `tests/test_update_release_files.py` mit synthetischen Dateien.
4. Die Pakete in `ghcr.io` sind nach der ersten Veröffentlichung privat, bis Holger sie freigibt.
