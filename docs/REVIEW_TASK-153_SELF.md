# Eigene Gegenprüfung von TASK-153 vor dem Ergebnis PR

Gegenprüfung im Stil der Codex Berichte gegen den fertigen Stand des Branches `claude/project-thread-1shuz2` (Abnahmekriterium 4), lesend über alle Wege, Reihenfolgen und Randfälle der Befunde F1 bis F6 und der Hinweise H2 und H3 aus [REVIEW_TASK-150_PR-385.md](REVIEW_TASK-150_PR-385.md). Gezielt gelaufen sind nur die Tests der geänderten Klassen und Browserdateien und die Repository Prüfungen (Holgers Vorgabe vom 2. Dezember 2026); die Vollsuiten, alle Browserdateien und die Läufe der Gegenproben (`tools/mutations`) laufen in der CI und in der Codex Prüfung. Die Gegenproben im Manifest sind gelesen und mit ihren Tests abgeglichen, aber in diesem Lauf nicht ausgeführt.

## Ergebnis

Alle Befunde und Hinweise sind nach den Regeln 1 bis 8 behoben (H1 bleibt bei TASK-151). Die Gegenprüfung fand beim Schreiben und beim Lauf ganzer Klassen mehrere Stellen derselben Klassen (S1 bis S6), alle behoben. Offen bleiben die benannten Grenzen am Ende; sie stehen in backend/README.md und, wo sie den Vertrag betreffen, in contracts/assist.openapi.yaml.

## F1: Übergabe der Anforderungsübernahme an den Editor

Behoben: Der übernommene Vorschlag trägt nun den Stand, für den ihn der Server bestätigt hat (`ProposalBase`: Revision, Version, Rohwerte von Titel, Beschreibung und Kriterien, `requirementProposal.ts`). `adoptable(proposal, requirement)` prüft beim Öffnen des Editors Revision, Version und jeden Rohwert; nur bei genau diesem Stand geht der Vorschlag in den Editor (`EditorPanel` in `RequirementsPage.tsx` hält das Ergebnis einmal fest), sonst bleibt der Editor leer von KI Text und der Hinweis „gone“ erscheint. Titel und Kriterien werden über `titleWith` und `criteriaWith` geschrieben, die die gebundene Art des Vorschlags prüfen; die Beschreibung geht über denselben Weg wie vorher, jetzt mit demselben Wächter.

Wege der Klasse und ihre Belege:

| Weg | Gebundener Stand | Beleg |
| --- | --- | --- |
| Titel übernehmen | Revision, Version, Rohtitel | requirementProposal.test.ts: Vorschlag passt nur zu genau diesem Stand; jeder Teil allein macht ihn unbrauchbar |
| Kriterium ändern oder neu | Revision, Version, Rohkriterien | dasselbe, Wahrheitstafel je Art |
| Beschreibung | Revision, Version, Rohbeschreibung | dasselbe |
| Leerraum an den Rändern | Rohwerte zählen, auch geschütztes Leerzeichen | Test „raw values count“ |
| Feld fehlt gegen Feld leer | getrennte Zustände | Test „an absent field and an empty one“ |
| Start des Editors mit Titel oder Kriterium | nur für die Art des übernommenen Vorschlags | Test „the editor starts with the proposed title or criterion only for the kind“ |
| Schreibstelleninventar | beide Seiten der Übergabe | writeSites.test.ts: Aufruf mit seinen Argumenten und der Wert des Attributs bei der Übergabe stehen im Inventar; die Initialisierung von Titel und Kriterien ist eingetragen |

Browser: ai-documents.test.mjs läuft in allen 36 Fällen der Datei; der Fall „ein Speichern eines anderen nach der Prüfung“ belegt den Pfad über den Server (412), die neue Clientprüfung den Pfad zwischen Prüfung und Öffnen des Editors. Ein eigener Browsertest für das Einschieben eines Nachladens genau zwischen Prüfung und Editor fehlt; der Fall ist durch die Wahrheitstafel und die Inventarprüfung beider Seiten belegt (benannte Grenze 5).

## F2: Ein Datenbankstand je Entscheidung

Behoben: `platform.Snapshots` führt eine Entscheidung in einer Transaktion mit REPEATABLE READ aus. Innerhalb einer solchen Transaktion tritt die Arbeit bei, in jeder anderen, auch einer schwächeren äußeren Transaktion, öffnet sie eine neue; ein stilles Beitreten zu READ COMMITTED gibt es nicht (`theSnapshotHelperJoinsASnapshotAndNeverAWeakerTransaction`). Start, Prüfung eines Vorschlags, Übernahme und Wiki Ergebnis laufen für Ticket, Anforderung und Wiki durch dieses eine Werkzeug; `assist.internal.Snapshot` ist entfallen.

Der Start plant (Rechte, Zuordnung, Zugang, Modell, Skill, Quellen) aus dem Schnappschuss. Die Tagesgrenzen und der Eintrag des Laufs brauchen Schreibsperren und laufen weiter getrennt in READ COMMITTED (`lockLimits`, Eintrag in eigener Transaktion). Der Eintrag vergleicht den Stand der Konfiguration noch einmal mit dem Plan; weicht er ab, endet der Start mit 409 `ai.configuration_changed` (benannte Grenze 1, im Vertrag).

Entzug der Sitzung und des Kontos an den echten Adaptern (`aWithdrawalAtAnyPointOfAStartOrACheckIsRefusedOrSeenAsOneState`): Die Sitzungszeile, das Konto und die Gruppenmitgliedschaft werden in beiden Reihenfolgen entzogen, vor jeder einzeln angehaltenen Abfrage der Entscheidung, bei Start und Prüfung. Ergebnis je Reihenfolge: Der Entzug vor der Prüfung gibt 401 oder 403; der Entzug danach wartet auf die Sperre des Schnappschusses (der Test hält ihn asynchron und prüft, dass er erst nach dem Ende der Entscheidung durchgeht) oder eine spätere Sperre scheitert mit 40001 und gibt 503 `assist.busy` beziehungsweise `ai.db_busy`. Ein Gruppenentzug bei der Prüfung gibt 200 mit entwertetem Vorschlag, was als verweigerter Eintrag gezählt wird.

Vollständige Lesetabellen: `ReadsReport` führt nun RIGHTS (Projekt, Mitglied, Sitzung, Identitätseinstellung, Projektkonfiguration, Rechtetabellen), CONFIGURATION (KI Zuordnung, Zugang, Modell, Skill) und RECORD (Lauf, Vorschlag); `decision(...)` und `decided` halten nach jeder Abfrage an. Die Tabellenlisten sind ein Teil des Tests: Eine neu gelesene Tabelle ohne Eintrag lässt `snapshot(...)` scheitern.

Weitere Belege: `aConfigurationChangeBetweenTheSnapshotAndTheRecordRefusesTheStart`, die Ticketläufe aus TASK-150 (jede einzeln angehaltene Abfrage), die Dokumentläufe (`AssistDocumentsApiTest.snapshot(...)` für Anforderung und Wiki, Start, Prüfung, Übernahme, Ergebnis).

## F3: Gespeicherte Bezüge

Behoben: `StoredReferences` liest die Bezüge eines Laufs streng (Zweck, Revision größer gleich 1 als ganze Zahl, erlaubte Sprache, Form und Nichtleere des Fingerabdrucks, Form der Prüfsumme, Sprachfassung); ein fehlender, beschädigter oder falsch geformter Bezug nimmt den technischen Pfad (500). `invalidOrTechnical` unterscheidet bei der Prüfung der Quellen: nur die erwarteten fachlichen Ablehnungen (403, 404, 409, 412 der Quellports) entwerten den Vorschlag, jede andere 4xx und jede 5xx Antwort ist ein technischer Fehler.

Wege der Klasse: Ticket, Anforderung und Wiki lesen ihre Bezüge ausschließlich über `StoredReferences` (Test `StoredReferencesTest`, sieben Fälle je Art des Bruchs). Die Routen belegen es in `AssistDocumentsApiTest` mit den erweiterten Listen beschädigter Bezüge (Typ, Bereich, Form, fehlend, Leerstring, Tausch der Art) je Anwendungsfall; die Fänge der Quellports an Ticket und Wiki sind über keine Route erreichbar, weil kein Port dort unerwartete 4xx liefert, und stehen deshalb als Hilfsfunktionsproben im Manifest (`T153-F3-helper-4xx`, `T153-F3-helper-5xx`), der Fang an der Anforderung als `T153-F3-requirement-catch`.

## F4: Zeitabhängigkeit offener Läufe

Behoben und für offene Läufe hergestellt, nicht nur eingegrenzt: `RunService.effective(run, now)` liest einen offenen Lauf, der älter ist als der längste zulässige, als `ai.interrupted`, unabhängig davon, ob die wiederkehrende Bereinigung schon gelaufen ist. Der Abbruch ändert einen so gelesenen Lauf nicht mehr, genau wie nach der Bereinigung. `AiStore.failStale(startedBefore, longest)` benutzt dieselbe Grenze. Beleg: `anOldOpenExecutionReadsAsInterruptedBeforeAndAfterTheCleanUp` (vor und nach der Bereinigung gleiche Antwort in Status, Liste, Abruf und Abbruch).

Regel 4 der Aufgabe, ausdrücklich: Die Unabhängigkeit von der Bereinigung gilt für Vorschlagsablauf und offene Alt Läufe; die Statistik des Tages zählt den gespeicherten Stand (benannte Grenze 3).

## F5: CA Eingabe im Testersatz

Behoben: Der Testersatz (`backend.mjs`, `aiSettings`) behandelt die CA wie `ConfigService`: Java Leerraum allein gilt als keine CA, sonst wird nach Java Art gekürzt, die Länge vor der Zielbindung geprüft, und der Schlüssel bleibt nur bei unveränderter kanonischer CA erhalten (`aiPemCertificates`). `ai-admin-inputs.json` enthält die Zertifikate und zwölf CA Fälle, darunter Leerraum, Kürzen, Länge, zwei Zertifikate, Wechsel der CA mit und ohne neuen Schlüssel und das Update mit `keySet`. Server (`AiApiTest`, Katalogläufer mit Helfer `certificates()`) und Testersatz (assist-cases.test.mjs) lesen denselben Katalog. Der Testersatz prüft die Form des PEM Textes, nicht das X.509 Zertifikat (benannte Grenze 4).

## F6: Transportfälle der KI Verwaltung und des Status

Behoben: Der Rohkatalog (`assist-inputs.json`, Gruppe `ai`) hat 89 Fälle für `/api/v1/ai/admin/...` und `/api/v1/ai/status` mit Methode, Kopfzeilen, Körperbytes und der Antwort des Servers (Medientyp, Zeichensatz, kaputtes JSON, falsche Typen, leerer und fehlender Körper, HEAD, OPTIONS, CSRF, Zahlen). `AssistApiTest.theAiAdministrationRoutesAnswerEveryRawCaseOfTheSharedCatalog` führt sie am echten Server aus, der Testersatz (`springBinding.mjs`: `bindAssistRequest`, ROUTES mit `bodies` und `required`) am Ersatz. Der Binder behandelt nicht endliche Zahlen (`Infinity`, `1e999`) als reguläre Fehlerantwort statt `RangeError`; Wahrheitswerte und UUIDs binden wie Jackson (Zahl nicht null als wahr, Texte nach Java Kürzen, UUID auch in der 22 stelligen Base64 Form). Medientyp, Zeichensatz und Zahlbindung je Route stehen in backend/README.md.

## H2: Wirksame Gegenproben und Tiefe der Schreibstellenprüfung

Die neun wirkungslosen Gegenproben aus dem Bericht sind ersetzt oder wirksam gemacht (Einzelheiten und Begründung im `retired_note` des Manifests): die drei nicht kompilierbaren Fang Einträge durch `T153-F3-requirement-catch` und die beiden Hilfsfunktionsproben, die beiden Isolationspaare `H2-wiki-newest-draft` und `H2-requirement-split-pairing` sind ausgemustert, weil unter einem Schnappschuss getrennte Lesungen denselben Stand sehen und der Schutz der Schnappschuss selbst ist (`T150-F2-snapshot`, `T153-F2-join`, `T153-F2-weaker` und die Zähltests). Neu sind 19 Einträge (`T153-F1-*`, `-F2-*`, `-F3-*`, `-F4-*`, `-F5-*`, `-F6-*`). `tests/test_mutations.py` prüft billig, dass jeder Eintrag auf eine vorhandene Textstelle und einen vorhandenen Test zeigt. `writeSites.test.ts` prüft nun auch die Werte der Übergabe (F1, beide Seiten).

## H3: Kommentar

Der Kommentar in AssistApiTest nennt `assist.busy` nur noch für den Start und `ai.db_busy` für die Prüfung eines Vorschlags.

## Funde der Gegenprüfung

- S1: Die Verweigerung des Gruppenentzugs bei der Prüfung ist 200 mit entwertetem Vorschlag, nicht 403; der Test zählt sie als verweigerten Eintrag und prüft den Vorschlagszustand.
- S2: Der Entzug in der Reihenfolge „nach dem Schnappschuss“ blockiert für die Dauer der Entscheidung; der Test lässt ihn deshalb asynchron laufen und prüft, dass er nicht vor dem Ende durchgeht.
- S3: Der Rohkatalog zeigte beim ersten Lauf unterschiedliche Antworten von Server und Testersatz für `1.0` (als Ganzzahl gelesen), UUIDs in Base64 und Zahlen oberhalb von 2^53; alle drei sind modelliert oder als Grenze benannt.
- S4: `writeSites.test.ts` konnte eine Übergabe ohne gebundenen Wert unbemerkt lassen; die Prüfung vergleicht nun den Wert beider Seiten.
- S5: Die Probe „Zuweisung ausgeschaltet“ der Konfigurationsänderung ließ die Zuweisung für alle späteren Tests der Klasse ausgeschaltet (das Modell wird nur einmal je Installation eingerichtet, 17 Folgefehler `ai.unavailable`); der Test stellt sie nach jedem Fall wieder her.
- S6: Der Test der offenen Alt Läufe suchte den Lauf nur auf der ersten Seite des Protokolls und fand ihn im Lauf der ganzen Klasse nicht mehr (der Alt Lauf ist der älteste); er blättert nun mit dem Zeiger `next` weiter.

## Benannte Grenzen

1. Der Start plant aus dem Schnappschuss, vergleicht beim Eintrag die Konfiguration erneut und antwortet bei Abweichung 409 `ai.configuration_changed`; eine zwischen Schnappschuss und Eintrag geänderte Konfiguration wird nicht neu geplant.
2. Maßgeblich bleibt die Prüfung beim Abruf des Ergebnisses; ein Entzug zwischen Prüfung und Abruf wird dort erkannt, nicht früher.
3. Die Statistik des Tages zählt den gespeicherten Stand der Läufe.
4. Der Testersatz prüft die PEM Struktur, nicht das Zertifikat; der Zeichensatzparameter des Medientyps ist nicht modelliert; Zahlen oberhalb von 2^53 und `1.0` werden vom Ersatz anders gelesen als vom Server.
5. Das Einschieben eines Nachladens zwischen Prüfung und Editor hat keinen eigenen Browsertest.
6. Die Fänge der Quellports an Ticket und Wiki sind über keine Route erreichbar und über Hilfsfunktionsproben belegt.

## Gelaufen und nicht gelaufen

Gelaufen: die ganzen Klassen `AssistApiTest` (25), `AssistDocumentsApiTest` (30), `StoredReferencesTest` und `AiApiTest` (31); Einheiten der Oberfläche (162 Tests insgesamt, `requirementProposal` 26) und Typprüfung; Browserdateien `ai.test`, `ai-documents.test`, `assist-cases.test`; `tests.test_mutations`; `validate_repository.py`, `task_board.py --check`, `git diff --check origin/main...HEAD`.

Nicht gelaufen: die Vollsuiten, die übrigen Browserdateien, die Gegenproben (`tools/mutations/run.py`), die Image und GitLab Läufe.
