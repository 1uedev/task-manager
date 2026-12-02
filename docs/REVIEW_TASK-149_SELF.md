# Eigene Gegenprüfung von TASK-149 vor dem Ergebnis PR

Gegenprüfung im Stil der Codex Berichte gegen den fertigen Stand des Branches `claude/project-thread-av1na6` (Stand des Codes und der Tests: Commit e79d347; danach ändern sich nur dieser Bericht, TODO.md, DECISIONS.md und die README), nach Abnahmekriterium 5 von TASK-149 und nach der Forderung Holgers, jede Befundklasse vollständig zu schließen. Geprüft wurden ausdrücklich die Schreibstellen und Zeitfenster der Oberfläche ab dem Klick, der Datenbankstand jedes Lesens der Ticketläufe, die Abhängigkeit von der Bereinigung, die Unterschiede zwischen JavaScript und Java bei Leerraum und Groß und Kleinschreibung, die Laufzeit bei langen Unicode Zeilen und der Abgleich des Testersatzes über die Kataloge.

**Hinweis zu H2.** Alle in diesem Bericht genannten Gegenproben hat nur der Autor ausgeführt, keine ist unabhängig wiederholt. Die Tabelle der Gegenproben unten stammt aus einem Lauf von `tools/mutations/run.py` in sauberen Worktrees der genannten Commits; die Befehle stehen unter „Ausgeführt“, damit die Prüfung sie nachstellen kann.

## Abweichung von Regel 2: kein REPEATABLE READ

Regel 2 verlangt für die Ticketläufe eine einzige Transaktion mit Schnappschuss. Das ist in diesem Code nicht möglich: `JdbcPermissions.bounded()` verweigert jede Verbindung außerhalb von READ COMMITTED (P5 aus DEC-072), und die Rechteprüfung liest jede Abfrage aus ihrem eigenen Stand. Eine Transaktion mit höherer Isolation würde die Rechteprüfung brechen, die die ganze Anwendung schützt, und ich habe sie nicht gelockert.

Umgesetzt ist stattdessen ein stabiler Stand aus mehreren Durchläufen (`TicketAssist.stable`): Die Quellen werden vollständig zusammengesetzt, bis zwei Durchläufe nacheinander in Ticketversion und Prüfsumme (Texte, Einträge, Empfängerdaten, Sprache) übereinstimmen, höchstens vier Durchläufe; der zweite dieser Durchläufe wird mit seiner Version verwendet. Ein Stand, der sich nie setzt, endet mit 503 `assist.busy` und `Retry-After`, nie mit einem gemischten Stand. Die Begründung, warum zwei übereinstimmende Durchläufe keinen gemischten Stand ergeben:

- Jede Änderung der Ticketzeile erhöht ihre Version, und die Version fällt nie. Ein Zurückdrehen (A, B, A) der Ticketzeile zwischen zwei Durchläufen ist daher nicht möglich; zwei Durchläufe mit gleicher Version haben die Zeile im selben Zustand gelesen.
- Einträge (Mails, Antworten, Beiträge) kommen nur hinzu. Ein neuer Eintrag ändert die Prüfsumme; ein Durchlauf, der ihn nicht sah, und einer, der ihn sah, stimmen nicht überein.
- Ein Stand, der nach dem zweiten Durchlauf noch wechselt, ist ein späterer Stand: Beim Lesen und bei der Bestätigung baut der Prüfer die Prüfsumme neu und erkennt jede Abweichung (`ai.source_changed`).

Benannte Restgrenze: Für Daten ohne eigenen Versionszähler (zum Beispiel die Adresse eines Kontakts) ist ein Zurückdrehen zwischen zwei Durchläufen nicht ausgeschlossen. Ein Durchlauf könnte dann Teile aus zwei Ständen zusammensetzen, die beide kurz vorher galten. Ausgeschlossen sind dagegen alle Wechsel an der Ticketzeile und alle neuen Einträge, die Fälle des Berichts. Für diese Grenze gibt es keinen Test, weil ein Test sie nur mit einem Zurückdrehen in Millisekunden erzeugen könnte; sie steht auch im PR.

Die Anforderung und die Wiki Überarbeitung lesen Nummer, aktuellen Stand und Inhalt in einer Abfrage (TASK-148) und brauchen keine Wiederholung.

## Befunde dieser Gegenprüfung, alle behoben

### S1: Ein Sperrkonflikt bei der Prüfung eines Vorschlags galt als geänderte Quelle (Klasse F2)

`stillValid` der drei Anwendungsfälle fing jede `RuntimeException` ab und antwortete „Quelle geändert“. Ein Sperrkonflikt (55P03), ein Deadlock (40P01) oder ein Serialisierungsfehler (40001) im selben Moment hätte einen gültigen Vorschlag für immer entwertet. Behoben: Eine solche Störung wird weitergereicht (`Retryable`) und antwortet 503 `ai.db_busy`; der Vorschlag bleibt gültig. Die Gegenprobe zeigte außerdem, dass für Anforderung und Wiki kein Test diese Klasse belegte (die Zuordnung der Tests war falsch); ergänzt sind `aLockConflictWhileTheSourcesAreReadAnswers503…` (Zusammenfassung, Mail und Portal, am Start und bei der Prüfung, drei SQL Zustände und ein anderer Fehler) und `aLockConflictWhileASuggestionOfADocumentIsChecked…` (Anforderung und Wiki), dazu die Gegenproben F2-check-retryable, F2-requirement-retryable und F2-wiki-retryable.

### S2: Die Entscheidungen vor dem Einsetzen waren über die Oberfläche nur zum Teil einzeln erreichbar (Klasse F1)

Die erste Gegenprobe zeigte, dass das Entfernen des Vergleichs nach der Prüfung („Text ersetzen“) und des Vergleichs von Editordokument und Eingaben bei der Wiki Übernahme keinen Browsertest scheitern ließ. Der Grund ist derselbe wie bei M6 in TASK-148: Eine Änderung der Eingaben verwirft die Ausführung zuerst (Effekt mit `reset()`), der Vergleich dahinter ist eine zweite Schicht, die über die Oberfläche allein nicht erreichbar ist. Eine zweite Schicht, die kein Test allein beweist, ist keine belegte Schicht. Behoben: Die Entscheidungen stehen jetzt als reine Funktionen in `clickState.ts` (`stillBound`) und `wikiTakeOver.ts` (`takeOverVerdict`, `sameBinding`) und werden mit Wahrheitstafeln einzeln geprüft (`clickState.test.ts`, `wikiTakeOver.test.ts`); die Seiten rufen sie auf, die Browsertests belegen das Zusammenspiel, und jede einzelne Bedingung hat eine Gegenprobe (F1-click-state-*, F1-wiki-*). Der Quelltest der Schreibstellen verlangt, dass die Seiten diese Funktionen benutzen.

### S3: Der Läufer der Gegenproben zählte scheiternde Browsertests als Fehler (Werkzeug)

Die Berichte der Browsertests enthalten bei einem Fehlschlag Farbcodes (ESC), die XML 1.0 nicht erlaubt; der Läufer wertete solche Fälle als „error“ statt als gefangen. Ein veralteter Eintrag eines abgebrochenen Laufs blockierte außerdem `--check`. Behoben: Der Bericht wird vor dem Lesen bereinigt, die Läufe setzen `NO_COLOR`, der Eintrag blockiert nur noch echte Läufe, Regressionstest in `tests/test_mutations.py`. Ein Eintrag (`F1-clipboard-one-write`) hatte außerdem einen Namensausschnitt, der den Test nicht traf; er steht jetzt auf dem Titel des Tests der zwei Klicks.

### S4: Die Klasse F5 ging über die drei genannten Dateien hinaus

Der Quelltest `UnicodeConversionSourceTest` liest alle Quellen der Module `ai`, `assist`, `wiki` und `requirements` und zeigte weitere Umwandlungen unbegrenzter Werte: `AiAdapters` (Antwort eines Anbieters bis 2 MB wurde mit `toLowerCase` umgewandelt, nur um nach Wörtern zu suchen), `AiTargets` (IPv6 Literal und Eintrag der Freigabeliste wurden vor jeder Längenprüfung umgewandelt) und `WikiMarkdown` (Info Zeile eines Codezauns, Adresse eines Links). Alle sind behoben, jede verbleibende Umwandlung hat eine benannte Grenze, und der Test scheitert an jeder neuen Stelle ohne Grenze.

### S5: Die Klasse F4 ging über die Textstelle hinaus

Der Quelltest `no file of the AI interface uses JavaScript trim, trimStart or trimEnd` zeigte `trim()` an weiteren Stellen, an denen ein Text zum Server geht oder vom Server kommt: Formulare der Zugänge, Modelle, Skills und Probeläufe in `AiPage`, Ziel und Entwurf in `TicketAi`, eigenes Ziel und Überschriften in `WikiAi`. Alle benutzen jetzt `strip` aus `visibleText.ts`. Der Server hat nur noch `trim()` an den If-Match Köpfen (`AiRequests`, `WikiRequests`, `RequirementRequests`), also an Kopfwerten, nicht an Text, den die Person eingibt.

### S6: Der Testersatz kannte nur einzelne Fälle der Spring Bindung (Klasse F6)

Der Testersatz bildete die Bindung von Pfad, Parametern und Körper mit einer kleinen Funktion (`springInt`) nach. Gemessen am echten Server wich er in vielen Klassen ab: Leerraum um UUIDs und Zahlen, Ziffern anderer Schriften, Hexadezimalzahlen, wiederholte Parameter, Brüche, Zeichenfolge `null`, Zahl oder Wahrheitswert als Text, unbekannte Pfade, andere Methoden, Ticketnummer als `long`, leerer Körper, Reihenfolge vor dem Portalkonto. Behoben: `springBinding.mjs` bildet die Bindung vollständig nach, und der Katalog `assist-inputs.json` (510 Fälle) wurde am echten Server gemessen und läuft gegen Server und Testersatz.

### S7: Außerhalb des Auftrags, nicht behoben: die Suche ist bei langen Folgen großer Sigma quadratisch

`SearchText.terms` im Suchmodul (`Nfkc.of(text).toLowerCase(Locale.ROOT)`) braucht für eine lange Folge großer griechischer Sigma quadratische Zeit; das Speichern eines Wikientwurfs mit etwa 524 000 Σ hielt die Suchprojektion über elf Minuten an. Das Suchmodul gehört nicht zum Umfang von TASK-149 und DEC-181; ich habe es nicht geändert. Die Tests dieses Auftrags benutzen „é“ als Füllzeichen, damit sie die Suche nicht treffen. Vorschlag: eine eigene Folgeaufgabe mit derselben Regel (Länge und Zeichenvorrat vor der Umwandlung oder eine Umwandlung ohne Kontext). Der Befund steht in `backend/README.md`.

### S8: Die zwei Bedingungen der stabilen Quellenfassung und das Ziel des Entwurfs hatte kein Test einzeln belegt (Klassen F2 und F4)

Der Lauf der Gegenproben im Backend ließ drei Einträge überleben. `F2-stable-version` und `F2-stable-digest` entfernen je eine der beiden Bedingungen, unter denen zwei Durchläufe als einig gelten (gleiche Ticketversion, gleiche Prüfsumme). Die vorhandenen Tests ändern bei jeder Störung Titel und Version zugleich; jede Bedingung allein hätte dort gereicht, die andere war nicht belegt. `F4-server-draft-goal` ersetzt `strip` durch `trim` beim Ziel des Antwortentwurfs: Alle Fälle des Katalogs antworteten mit demselben Status, weil keiner ein Ziel enthielt, das nur mit `strip` auf 500 Zeichen kommt. Behoben mit drei Belegen, die je nur eine Bedingung treffen:

- `anEntryThatJoinsInTheMiddleOfAPassOfAStartIsNeverReadHalf` (Zusammenfassung, Mail, Portal): Nach den Antworten des zweiten Durchlaufs kommen eine Mail und ein Beitrag des Kunden hinzu, die Version des Tickets bleibt. Nur die Prüfsumme unterscheidet die Durchläufe; das Modell muss beide neuen Einträge sehen, nie nur einen (ohne die Prüfsumme sah es den Beitrag ohne die Mail).
- `aChangeOfTheVersionAloneBetweenTwoPassesCostsAnotherPass` (Zusammenfassung, Mail): Nur die Version der Ticketzeile steigt, kein Text ändert sich. Die Prüfsumme bleibt gleich, trotzdem verlangt die Einigung einen dritten Durchlauf; gezählt an den Abfragen der Ticketzeile (drei Durchläufe statt zwei), und der Lauf nennt die neue Version.
- Katalogfall `draft_goal_of_500_after_strip_of_unicode_white_space`: 500 Zeichen mit U+2003 und U+3000 an beiden Enden ist mit `strip` ein gültiges Ziel (202), mit `trim` 504 Zeichen (400). Der Fall läuft gegen den echten Server und gegen den Testersatz.

## Befundklassen, Wege, Tests und Gegenproben

### F1: Schreiben in ein Feld oder einen Editor nur für den Stand des Klicks

Der Quelltest `writeSites.test.ts` zählt alle Schreibstellen der Oberfläche (`onDraft`, `onTakeOver`, `writeClipboard`, die Zwischenablage) und scheitert an jeder, die nicht mit Bedingung und Browsertest aufgeführt ist.

| Schreibweg | Bedingung unmittelbar vor dem Schreiben | Belegt durch (Oberfläche) | Gegenproben |
| --- | --- | --- | --- |
| Antwortentwurf in ein leeres Feld, Mail und Portal | Das Feld ist bei der Ankunft noch leer | „a text typed while the mail draft is written stays …“, „… the portal draft …“ | F1-ticket-auto-insert-empty |
| „Text ersetzen“, Mail und Portal getrennt | Das Feld zeigt noch genau den Text des Klicks (`current.current !== seen`); andernfalls Hinweis `assist.draftTextChanged`, der Entwurf bleibt bereit | je vier Tests: getippter Text bleibt, geleertes Feld bleibt leer, zurückgenommene Änderung wird ersetzt, unveränderter Text wird ersetzt | F1-ticket-text-changed |
| Antwortentwurf bei geändertem Ziel, vor und während der Prüfung | Eingaben des Klicks (`stillBound`), Effekt verwirft Entwurf und Prüfung | „a changed goal while the draft is offered / while "Text ersetzen" is checked drops the held draft …“ | F1-ticket-click-binding, F1-click-state-click, F1-click-state-live, F1-click-state-held |
| Anforderung: Übernahme eines Befunds in den Editor | Eingaben des Klicks (`stillBound`), nur die neuere von zwei Übernahmen, nur die vom Server bestätigte Stelle | „of two take overs only the newer one …“, „a switch of the language while the take over is checked inserts nothing“ | F1-requirement-take-over, F1-requirement-newer-take-over, F1-write-sites-guard |
| Wiki: Übernahme in den Editor | Editor zeigt noch Revision und Dokument des Klicks, Eingaben des Klicks (`takeOverVerdict`) | „a late result of the take over leaves the editor as it is …“, „a take over whose editor shows the same as at the click is inserted“ | F1-wiki-document-compare, F1-wiki-binding, F1-wiki-editor-*, F1-wiki-binding-*, F1-wiki-same-*, F1-wiki-verdict-* |
| Zwischenablage, Zusammenfassung | Eine Schreibung zur Zeit, Prüfung unmittelbar vorher | „two clicks right after each other start one check and one write“, „copying checks the summary again …“ | F1-clipboard-one-write |
| Zwischenablage, Befund der Anforderung | `clipboardBusy()`, kein Feld, kein Editor | „rule 1: the findings of the shown revision go into the editor“ | durch `writeSites.test.ts` auf Vorhandensein geprüft |

Die Einheitentests prüfen jede Bedingung allein: `clickState.test.ts` (kein Klick, geänderte Eingaben, verworfene oder ersetzte Ausführung) und `wikiTakeOver.test.ts` (nicht lesbarer Editor, andere Revision, anderes Dokument bei gleicher Revision, jedes der sechs Eingabefelder einzeln, verworfene Ausführung, ersetzte Ausführung mit gleichen Werten, Reihenfolge der Meldungen). Die Szenarien des Berichts (Mail und Portal getrennt mit einer Änderung des Felds zwischen Klick und Ankunft bei einem einzigen verzögerten GET) laufen als Browsertests in `ai-assist.test.mjs`.

### F2: ein Datenbankstand für jedes Lesen der Ticketläufe

Jedes Lesen für Start, Prüfung und Übernahme der vier Anwendungsfälle mit Abfragen je Tabelle und Isolation (erzeugt von `ReadsReport` während der Tests, nicht von Hand geschrieben):

Anforderung und Wiki:

| Weg | Abfragen je Tabelle | Isolation |
| --- | --- | --- |
| Anforderungsprüfung, Start | requirement 1; requirement_revision 1; wiki_revision 0; wiki_variant 0; | READ COMMITTED, eine Abfrage für Stand und Inhalt |
| Anforderungsprüfung, Prüfung des Vorschlags | requirement 1; requirement_revision 1; wiki_revision 0; wiki_variant 0; | READ COMMITTED, in einer eigenen Transaktion |
| Anforderungsprüfung, Übernahme | requirement 3; requirement_revision 1; wiki_revision 0; wiki_variant 0; | READ COMMITTED, ein Stand nach dem Lesen der Ausführung |
| Wiki Überarbeitung, Start | requirement 0; requirement_revision 0; wiki_revision 1; wiki_variant 1; | READ COMMITTED, eine Abfrage für Fassung und Entwurfsrevision |
| Wiki Überarbeitung, Prüfung des Vorschlags | requirement 0; requirement_revision 0; wiki_revision 1; wiki_variant 1; | READ COMMITTED, in einer eigenen Transaktion |
| Wiki Überarbeitung, Ergebnis | requirement 0; requirement_revision 0; wiki_revision 3; wiki_variant 3; | READ COMMITTED, ein Stand nach dem Lesen der Ausführung |

Ticket:

| Weg | Abfragen je Tabelle | Isolation |
| --- | --- | --- |
| Ticket, Start summary | helpdesk_message 4; helpdesk_portal_post 2; helpdesk_reply 2; sla_ticket 2; ticket 8; | READ COMMITTED, zwei Durchläufe, Einigung nach Version und Prüfsumme |
| Ticket, Prüfung des Vorschlags nach summary | helpdesk_message 4; helpdesk_portal_post 2; helpdesk_reply 2; sla_ticket 2; ticket 8; | READ COMMITTED, zwei Durchläufe, Einigung nach Version und Prüfsumme |
| Ticket, Start reply-draft:mail | helpdesk_message 2; helpdesk_portal_post 2; helpdesk_reply 2; sla_ticket 0; ticket 4; | READ COMMITTED, zwei Durchläufe, Einigung nach Version und Prüfsumme |
| Ticket, Prüfung des Vorschlags nach reply-draft:mail | helpdesk_message 2; helpdesk_portal_post 2; helpdesk_reply 2; sla_ticket 0; ticket 4; | READ COMMITTED, zwei Durchläufe, Einigung nach Version und Prüfsumme |
| Ticket, Start reply-draft:portal | helpdesk_message 2; helpdesk_portal_post 2; helpdesk_reply 2; sla_ticket 0; ticket 4; | READ COMMITTED, zwei Durchläufe, Einigung nach Version und Prüfsumme |
| Ticket, Prüfung des Vorschlags nach reply-draft:portal | helpdesk_message 2; helpdesk_portal_post 2; helpdesk_reply 2; sla_ticket 0; ticket 4; | READ COMMITTED, zwei Durchläufe, Einigung nach Version und Prüfsumme |

Belegt durch:

- `aChangeBetweenTheReadingsOfASummaryStartNeverMixesStates`: Das Lesen wird nach jedem der fünf Lesewege (Ticketzeile, Priorität, Mails, Antworten, Beiträge) angehalten, ein Speichern des Titels, die Priorität „kritisch“ und eine neue Mail werden bestätigt, danach läuft der Start weiter. Der Testanbieter erhält nur Quellen eines Stands mit dessen Version (Titel, Priorität und Mails gehören zusammen), und der Vorschlag ist danach gültig.
- `aChangeBetweenTheReadingsOfADraftStartNeverMixesStates`: dasselbe für Mail und Portalentwurf mit den fünf Lesewegen (Kunde, Mails, Antworten, Beiträge, Ticketzeile).
- `anEntryThatJoinsInTheMiddleOfAPassOfAStartIsNeverReadHalf` und `aChangeOfTheVersionAloneBetweenTwoPassesCostsAnotherPass`: je eine der beiden Bedingungen der Einigung allein (Prüfsumme bei gleicher Version, Version bei gleicher Prüfsumme), siehe S8.
- `aStateThatNeverSettlesEndsTheStartWith503AndNoExecution`: ein Stand, der sich in jedem Durchlauf ändert, endet mit 503 `assist.busy`, ohne Ausführung und ohne dass das Modell etwas sieht.
- `theCheckOfASuggestionSettlesLikeAStart`: die Prüfung eines Vorschlags setzt die Quellen wie ein Start zusammen; eine Änderung nur der Version lässt ihn gültig, ein nie stabiler Stand antwortet 503, eine echte Änderung `ai.source_changed`.
- `everyReadOfTheSourcesOfATicketRunsInTwoPassesWhenNothingChanges` und `everyPathOfTheDocumentUseCasesReadsItsContentInOneStatement`: die Tabellen oben mit ihren Zählungen.
- Anforderung: `aSaveBetweenTheReadingsOfAStartNeverPairsTheNamedVersionWithNewerContent` (Version und Inhalt aus einer Abfrage) und `aNewerRevisionBetweenTheReadingsOfAStartNeverChangesTheContentOfTheNamedRevision` (genannte ältere Revision bei einer inzwischen neueren). Wiki: `aSaveOfTheDraftBetweenTheReadingsOfAStartNeverPairsTheBaseRevisionWithNewerContent`. Der Nachweis der Revisionsbindung steht getrennt von der Vorgabe einer einzigen Abfrage: Die Einträge H2-wiki-split-select und H2-requirement-split-select fangen die Zerlegung in zwei Abfragen allein über die Abfragenzahl, die Einträge H2-wiki-newest-draft und H2-requirement-split-pairing fangen die Bindung an die genannte Revision über den Inhalt.
- Sperrkonflikte (S1): drei SQL Zustände und ein anderer Fehler am Start und bei der Prüfung, für Zusammenfassung, Mail, Portal, Anforderung und Wiki.

### F3: die Antwort hängt nicht vom Zeitpunkt der Bereinigung ab

`RunService.load` liest die Zeile des Vorschlags und die Uhr einmal. Ein abgelaufener Vorschlag antwortet `ai.suggestion_expired`, ohne seine Bezüge, bevor Revision, Version oder Quelle eingeordnet werden; die Einordnung (`assist.review_not_current`, 412 `requirement.version_conflict`, `ai.source_changed` und die übrigen) gilt nur für Vorschläge, die noch gelten. Vertrag, README, Katalog und Testersatz folgen.

- Jeder Katalogfall mit abgelaufenem Vorschlag (`expired`, `expired_and_saved`, `expired_started_on_older_revision`, `expired_and_new_revision`, `expired_and_discarded`, `expired_and_edit_lost`, `expired_and_section_saved`, `expired_and_archived`) läuft zweimal: mit stehengebliebener Zeile und abgelaufener Zeit (`kept`) und mit gelöschter Zeile wie nach der Bereinigung (`deleted`), und beide Male wird dieselbe Antwort verlangt (`theTakeOverOfTheRequirementAnswersEveryCaseOfTheSharedCatalog`, `theResultRouteOfTheWikiAnswersEveryCaseOfTheSharedCatalog`).
- Die Fälle geänderte Version und von Anfang an historische Revision nach dem physischen Löschen stehen im selben Katalog.
- Der Testersatz läuft dieselben Fälle aus demselben Katalog (`assist-cases.test.mjs`).
- Gegenproben: F3-expiry-by-time, F3-expiry-wiki.

### F4: Leerraum und Kürzen wie `String.strip`

| Ort | Regel | Belegt durch | Gegenproben |
| --- | --- | --- | --- |
| Gemeinsamer Katalog | `contracts/cases/strip-whitespace.json`: 8 Bereiche von Codepunkten, die `String.strip` entfernt, und 12 Beispielwerte | `StripWhitespaceCatalogTest` (JDK gegen Katalog, alle Codepunkte), `stripWhitespace.test.ts` (`javaWhitespace` gegen Katalog, alle Codepunkte) | F4-java-whitespace-nbsp, F4-java-whitespace-controls |
| Oberfläche | `strip`, `isBlank` aus `visibleText.ts`; kein `trim`, `trimStart`, `trimEnd` in einer Datei der KI Oberfläche | Quelltest „no file of the AI interface uses JavaScript trim, trimStart or trimEnd“ | |
| Textstelle eines Befunds | `proposalFor` sucht mit derselben Kürzung wie der Quelltext | `requirementProposal.test.ts`: U+00A0 vorn (nicht gefunden, nicht übernahmefähig), U+2003 und U+001C (gekürzt), passende Stelle, Stelle in Kriterium, Beschreibung und neuem Kriterium | F4-requirement-proposal-trim |
| Server, Ticketquellen | Zeile eines Felds, Name, Betreff, Text eines Eintrags und Ziel des Antwortentwurfs mit `strip` | `theTicketSourcesAreStrippedLikeJavaForEveryCaseOfTheSharedCatalog`, `theTicketRoutesAnswerEveryCaseOfTheSharedCatalog` (13 Fälle der Quellen) | F4-server-ticket-line, F4-server-ticket-entry, F4-server-draft-goal |
| Testersatz | `javaStrip` aus derselben Datei wie die Oberfläche, nie `trim` | „the sources of a ticket are stripped like Java for every case of the shared catalog“, „the AI assistance of the stand in never uses trim“ | F4-stand-in-ticket-line, F6-stand-in-no-trim |
| Server, Köpfe | `trim()` nur an den If-Match Köpfen (`AiRequests`, `WikiRequests`, `RequirementRequests`) | durch die Suche in den Quellen belegt (siehe S5) | |

### F5: Umwandlungen nach Unicode Regeln erst nach Längen und Zeichenprüfung

Alle Stellen der Module `ai`, `assist`, `wiki`, `requirements` mit Umwandlung nach Unicode Regeln (`toLowerCase`, `toUpperCase`, `Normalizer`, `equalsIgnoreCase`, `regionMatches(true …)`, `CASE_INSENSITIVE`, `(?i)`) mit ihrer Grenze; `UnicodeConversionSourceTest` scheitert an jeder neuen Stelle ohne Eintrag und an jedem Eintrag, der nicht genau einmal vorkommt:

| Stelle | Grenze des Texts, über den sie läuft |
| --- | --- |
| `AiTargets`, `(?i)(https?)://` und Schema | ohne `UNICODE_CASE`, nur ASCII; die Adresse hat höchstens 200 Zeichen |
| `AiTargets.ipv6` | Länge des ganzen Literals höchstens 60, vor jeder Umwandlung |
| `AiTargets.releasedEntry` | Länge des Eintrags höchstens 260, vor jeder Umwandlung |
| `AiTargets`, `IDN.toASCII(…)` | das Ergebnis ist ASCII, die Adresse hat höchstens 200 Zeichen |
| `AiAdapters.mentions` | gar keine Umwandlung: ASCII Kleinschreibung von Hand, linear, ohne Kopie |
| `WikiMarkdown.codeLanguage` | höchstens 20 Zeichen und nur ASCII Zeichenvorrat, geprüft in einem Durchlauf vor jeder Umwandlung |
| `WikiMarkdown.startsWithWikiScheme` | fünf Zeichen ohne Kontext, der Rest der Adresse wird nicht gelesen |
| `WikiDocument`, `(?i)(https?://…` | ohne `UNICODE_CASE`, nur ASCII, ein linearer Durchlauf durch den Text eines Knotens, den die Dokumentgrenze von 1 MiB begrenzt |
| `WikiService`, Titel | höchstens 200 Zeichen, beim Schreiben der Seite geprüft |

Szenarien: `aLineOfGreekCapitalSigmasIsWrittenReadAndCheckedInBoundedTimeInEveryPlace` (Codezaun, Link, Inline Markierung, Überschrift, Liste, Zitat, Platzhalterzeile, je eine lange Zeile nahe der Grenze des Dokuments, unverändert zurückgegeben oder mit `WikiMarkdown.Invalid` abgelehnt, in begrenzter Zeit), `theLanguageOfACodeFenceIsCheckedByLengthAndCharactersBeforeAnyConversion`, `theWikiSchemeOfALinkIsFoundByFiveCharactersWithoutConvertingTheAddress`, `aRefusalOfAProviderIsClassifiedByItsWordsInLinearTime`, `anAddressPartLongerThanAnyValidOneIsRefusedBeforeAnyConversion`. Die Sortierung der Stellvertreter in `problem` ist entfernt. Gegenproben: F5-fence-language, F5-link-scheme, F5-provider-answer, F5-release-entry, F5-ipv6-literal, F5-unlisted-conversion. Außerhalb dieser Module siehe S7.

### F6: der Testersatz verhält sich an jeder Eingabe wie der Server

| Regelwerk | Quelle der Wahrheit | Server | Testersatz |
| --- | --- | --- | --- |
| Pfadvariablen, Parameter, Körper, Methoden, Pfade, Portalkonto | `contracts/cases/assist-inputs.json` (510 Fälle, am echten Server gemessen) | `everyInputClassOf…TheSharedCatalogSays` in `AssistDocumentsApiTest` und `AssistApiTest` | `springBinding.mjs`, „the document routes / the ticket routes answer every input class of the shared catalog like the server“ |
| Abdeckung gegen den Vertrag | `contracts/assist.openapi.yaml` | `AssistInputsCoverageTest` und `everyOperationAndEveryRequiredInputOfTheContractHasACaseInTheSharedCatalog` | |
| Anforderung, Wiki und Ticket: Ziel, Absätze, Namen, Optionen, Größen, Ablauf | `contracts/cases/assist-routes.json` (Übernahme 30 und 24, Starts 9, 24 und 12, Optionen 17, 9 und 3, Ticketquellen 13, Größen 6, Grenzen) | `…AnswerEveryCaseOfTheSharedCatalog` | `assist-cases.test.mjs` |
| Sichtbarer Text | `contracts/cases/visible-text.json` (20 Dokumente) | `WikiPlainTextTest` | `visibleText.test.ts` und der Katalogtest des Testersatzes |
| Leerraum | `strip-whitespace.json` | siehe F4 | siehe F4 |

Das Modell der Bindung, wie es der Vertrag beschreibt und der Testersatz nachbildet: UUID im Pfad (Ränder bis U+0020 gekürzt, `UUID.fromString` mit seinen nachsichtigen Teilen, Ziffern anderer Schriften), `long` und `int` (alle Leerzeichen von Java entfernt, `0x`, `0X` und `#`, Vorzeichen), wiederholter `int` Parameter (erster Wert), wiederholter Textparameter (mit Komma verbunden), Jackson für ganze Zahlen aus JSON Zahlen (Bruch abgeschnitten, Bereich geprüft) und Zeichenfolgen (Ränder bis U+0020, leer und `null` sind kein Wert, ASCII und andere Ziffern, kein Hexadezimal und keine Exponentialschreibweise), Text aus Zeichenfolge, Zahl und Wahrheitswert, Feld, Objekt und Wahrheitswert als Zahl 400, unbekannte Eigenschaften ignoriert, leerer Körper wie ein leeres Objekt, 405 `request.method_not_allowed`, 404 `resource.not_found` für einen Schrägstrich am Ende und für Pfade ohne Zuordnung, Portalkonten zuerst die Fehler der Bindung (400, 405, 404) und danach 403. Gegenproben: F6-binding-*, F6-server-*, F6-catalog-*.

Eingaben je Route, die der Server prüft, mit der Anzahl der Fälle, die sie belegen (erzeugt aus dem Katalog durch `python3 tools/mutations/inputs_report.py`, jeder Fall genau einmal gezählt):

| Route | Eingabe | Art | Fälle | Klassen |
|---|---|---|---|---|
| `GET /requirements/{requirementId}/ai` | Pfadvariable `requirement` | UUID oder Zahl | 11 | blank, not_a_uuid, too_long, unknown, unknown_with_a_sign, unknown_with_unicode_digits, unknown_without_leading_zeros, upper_case, with_a_no_break_space, with_an_information_separator, with_spaces |
| `GET /requirements/{requirementId}/ai` | Parameter `revision` | Query | 26 | beyond_an_int, capital_hexadecimal, capitalized_name, empty, hash_hexadecimal, hexadecimal, hexadecimal_without_digits, missing, negative, negative_hexadecimal, repeated_equal, repeated_first_invalid, repeated_first_valid, signed_hexadecimal, with_a_comma, with_a_fraction, with_a_no_break_space, with_a_sign, with_a_vertical_tab, with_an_information_separator, with_an_inner_hash, with_an_inner_space, with_leading_zeros, with_spaces, with_unicode_digits, zero |
| `GET /requirements/{requirementId}/ai` | Methode | 405 | 2 | delete, post |
| `GET /requirements/{requirementId}/ai` | Pfad | 404 | 1 | slash |
| `GET /requirements/{requirementId}/ai` | Portalkonto | 400, 403, 404, 405 | 5 | with_a_malformed_id, with_a_valid_request, with_an_unknown_tail, with_another_method, without_revision |
| `POST /requirements/{requirementId}/ai/review` | Pfadvariable `requirement` | UUID oder Zahl | 11 | blank, not_a_uuid, too_long, unknown, unknown_with_a_sign, unknown_with_unicode_digits, unknown_without_leading_zeros, upper_case, with_a_no_break_space, with_an_information_separator, with_spaces |
| `POST /requirements/{requirementId}/ai/review` | Eigenschaft `revision` | Körper | 28 | an_array, an_object, as_a_decimal_string, as_a_fraction, as_a_hex_string, as_a_padded_string, as_a_signed_string, as_a_string, as_a_string_of_negative_zero, as_a_string_of_unicode_digits, as_a_string_with_a_leading_zero, as_a_string_with_a_no_break_space, as_a_string_with_a_vertical_tab, as_a_string_with_an_exponent, as_a_string_with_an_inner_space, as_a_text, as_a_whole_fraction, as_an_empty_string, as_the_text_null, beyond_a_long, beyond_an_int, false, far_beyond_an_int_as_a_fraction, negative, negative_fraction, null, true, zero |
| `POST /requirements/{requirementId}/ai/review` | Eigenschaft `version` | Körper | 28 | an_array, an_object, as_a_decimal_string, as_a_fraction, as_a_hex_string, as_a_padded_string, as_a_signed_string, as_a_string, as_a_string_of_negative_zero, as_a_string_of_unicode_digits, as_a_string_with_a_leading_zero, as_a_string_with_a_no_break_space, as_a_string_with_a_vertical_tab, as_a_string_with_an_exponent, as_a_string_with_an_inner_space, as_a_text, as_a_whole_fraction, as_an_empty_string, as_the_text_null, beyond_a_long, beyond_an_int, false, far_beyond_an_int_as_a_fraction, negative, negative_fraction, null, true, zero |
| `POST /requirements/{requirementId}/ai/review` | Eigenschaft `language` | Körper | 9 | a_number, an_array, an_object, capitalized, empty, english, null, true, with_a_space |
| `POST /requirements/{requirementId}/ai/review` | Körper als Ganzes | Körper | 8 | is_a_number, is_a_string, is_an_array, is_an_array_of_the_object, is_an_empty_object, is_null, is_true, with_an_unknown_property |
| `POST /requirements/{requirementId}/ai/review` | Methode | 405 | 2 | delete, get |
| `POST /requirements/{requirementId}/ai/review` | Pfad | 404 | 1 | slash |
| `POST /requirements/{requirementId}/ai/review` | Portalkonto | 400, 403, 404, 405 | 6 | with_a_malformed_body, with_a_malformed_id, with_a_valid_request, with_an_invalid_value, with_an_unknown_tail, with_another_method |
| `GET /requirements/{requirementId}/ai/review/{runId}` | Pfadvariable `requirement` | UUID oder Zahl | 11 | blank, not_a_uuid, too_long, unknown, unknown_with_a_sign, unknown_with_unicode_digits, unknown_without_leading_zeros, upper_case, with_a_no_break_space, with_an_information_separator, with_spaces |
| `GET /requirements/{requirementId}/ai/review/{runId}` | Pfadvariable `reviewRun` | UUID oder Zahl | 11 | blank, not_a_uuid, too_long, unknown, unknown_with_a_sign, unknown_with_unicode_digits, unknown_without_leading_zeros, upper_case, with_a_no_break_space, with_an_information_separator, with_spaces |
| `GET /requirements/{requirementId}/ai/review/{runId}` | Parameter `field` | Query | 9 | capitalized, capitalized_name, empty, missing, repeated, repeated_equal, unknown, with_a_comma, with_a_space |
| `GET /requirements/{requirementId}/ai/review/{runId}` | Methode | 405 | 2 | delete, post |
| `GET /requirements/{requirementId}/ai/review/{runId}` | Pfad | 404 | 1 | slash |
| `GET /requirements/{requirementId}/ai/review/{runId}` | Portalkonto | 400, 403, 404, 405 | 5 | with_a_malformed_id, with_a_valid_request, with_an_unknown_field, with_an_unknown_tail, with_another_method |
| `GET /wiki/pages/{pageId}/ai` | Pfadvariable `page` | UUID oder Zahl | 11 | blank, not_a_uuid, too_long, unknown, unknown_with_a_sign, unknown_with_unicode_digits, unknown_without_leading_zeros, upper_case, with_a_no_break_space, with_an_information_separator, with_spaces |
| `GET /wiki/pages/{pageId}/ai` | Parameter `language` | Query | 8 | capitalized, capitalized_name, empty, repeated, repeated_equal, the_source_language, with_a_comma, with_a_space |
| `GET /wiki/pages/{pageId}/ai` | Methode | 405 | 2 | delete, post |
| `GET /wiki/pages/{pageId}/ai` | Pfad | 404 | 1 | slash |
| `GET /wiki/pages/{pageId}/ai` | Portalkonto | 400, 403, 404, 405 | 5 | with_a_malformed_id, with_a_valid_request, with_an_unknown_language, with_an_unknown_tail, with_another_method |
| `POST /wiki/pages/{pageId}/ai/revision` | Pfadvariable `page` | UUID oder Zahl | 11 | blank, not_a_uuid, too_long, unknown, unknown_with_a_sign, unknown_with_unicode_digits, unknown_without_leading_zeros, upper_case, with_a_no_break_space, with_an_information_separator, with_spaces |
| `POST /wiki/pages/{pageId}/ai/revision` | Parameter `language` | Query | 7 | capitalized, empty, repeated, repeated_equal, the_source_language, with_a_comma, with_a_space |
| `POST /wiki/pages/{pageId}/ai/revision` | Eigenschaft `revision` | Körper | 28 | an_array, an_object, as_a_decimal_string, as_a_fraction, as_a_hex_string, as_a_padded_string, as_a_signed_string, as_a_string, as_a_string_of_negative_zero, as_a_string_of_unicode_digits, as_a_string_with_a_leading_zero, as_a_string_with_a_no_break_space, as_a_string_with_a_vertical_tab, as_a_string_with_an_exponent, as_a_string_with_an_inner_space, as_a_text, as_a_whole_fraction, as_an_empty_string, as_the_text_null, beyond_a_long, beyond_an_int, false, far_beyond_an_int_as_a_fraction, negative, negative_fraction, null, true, zero |
| `POST /wiki/pages/{pageId}/ai/revision` | Eigenschaft `section` | Körper | 29 | above_the_last, an_array, an_object, as_a_decimal_string, as_a_fraction, as_a_hex_string, as_a_padded_string, as_a_signed_string, as_a_string, as_a_string_of_negative_zero, as_a_string_of_unicode_digits, as_a_string_with_a_leading_zero, as_a_string_with_a_no_break_space, as_a_string_with_a_vertical_tab, as_a_string_with_an_exponent, as_a_string_with_an_inner_space, as_a_text, as_a_whole_fraction, as_an_empty_string, as_the_text_null, beyond_a_long, beyond_an_int, false, far_beyond_an_int_as_a_fraction, negative, negative_fraction, null, true, zero |
| `POST /wiki/pages/{pageId}/ai/revision` | Eigenschaft `goal` | Körper | 9 | a_number, an_array, an_object, capitalized, empty, null, true, unknown, with_a_space |
| `POST /wiki/pages/{pageId}/ai/revision` | Eigenschaft `text` | Körper | 5 | a_number, a_text, an_array, an_object, true |
| `POST /wiki/pages/{pageId}/ai/revision` | Eigenschaft `text` beim eigenen Ziel | Körper | 9 | a_fraction, a_number, a_text, an_array, an_object, blank, false, null, true |
| `POST /wiki/pages/{pageId}/ai/revision` | Körper als Ganzes | Körper | 8 | is_a_number, is_a_string, is_an_array, is_an_array_of_the_object, is_an_empty_object, is_null, is_true, with_an_unknown_property |
| `POST /wiki/pages/{pageId}/ai/revision` | Methode | 405 | 2 | delete, get |
| `POST /wiki/pages/{pageId}/ai/revision` | Pfad | 404 | 1 | slash |
| `POST /wiki/pages/{pageId}/ai/revision` | Portalkonto | 400, 403, 404, 405 | 7 | with_a_malformed_body, with_a_malformed_id, with_a_valid_request, with_an_invalid_value, with_an_unknown_language, with_an_unknown_tail, with_another_method |
| `GET /wiki/pages/{pageId}/ai/revision/{runId}` | Pfadvariable `page` | UUID oder Zahl | 11 | blank, not_a_uuid, too_long, unknown, unknown_with_a_sign, unknown_with_unicode_digits, unknown_without_leading_zeros, upper_case, with_a_no_break_space, with_an_information_separator, with_spaces |
| `GET /wiki/pages/{pageId}/ai/revision/{runId}` | Pfadvariable `revisionRun` | UUID oder Zahl | 11 | blank, not_a_uuid, too_long, unknown, unknown_with_a_sign, unknown_with_unicode_digits, unknown_without_leading_zeros, upper_case, with_a_no_break_space, with_an_information_separator, with_spaces |
| `GET /wiki/pages/{pageId}/ai/revision/{runId}` | Parameter `language` | Query | 8 | capitalized, capitalized_name, empty, repeated, repeated_equal, the_source_language, with_a_comma, with_a_space |
| `GET /wiki/pages/{pageId}/ai/revision/{runId}` | Methode | 405 | 2 | delete, post |
| `GET /wiki/pages/{pageId}/ai/revision/{runId}` | Pfad | 404 | 1 | slash |
| `GET /wiki/pages/{pageId}/ai/revision/{runId}` | Portalkonto | 400, 403, 404, 405 | 5 | with_a_malformed_id, with_a_valid_request, with_an_unknown_language, with_an_unknown_tail, with_another_method |
| `GET /projects/{projectId}/tickets/{number}/ai` | Pfadvariable `project` | UUID oder Zahl | 11 | blank, not_a_uuid, too_long, unknown, unknown_with_a_sign, unknown_with_unicode_digits, unknown_without_leading_zeros, upper_case, with_a_no_break_space, with_an_information_separator, with_spaces |
| `GET /projects/{projectId}/tickets/{number}/ai` | Pfadvariable `ticket` | UUID oder Zahl | 17 | beyond_a_long, beyond_an_int, blank, hexadecimal, negative, negative_hexadecimal, not_a_number, the_largest_long, with_a_fraction, with_a_no_break_space, with_a_sign, with_an_information_separator, with_an_inner_space, with_leading_zeros, with_spaces, with_unicode_digits, zero |
| `GET /projects/{projectId}/tickets/{number}/ai` | Methode | 405 | 2 | delete, post |
| `GET /projects/{projectId}/tickets/{number}/ai` | Pfad | 404 | 1 | slash |
| `GET /projects/{projectId}/tickets/{number}/ai` | Portalkonto | 400, 403, 404, 405 | 4 | with_a_malformed_id, with_a_valid_request, with_an_unknown_tail, with_another_method |
| `POST /projects/{projectId}/tickets/{number}/ai/summary` | Pfadvariable `project` | UUID oder Zahl | 11 | blank, not_a_uuid, too_long, unknown, unknown_with_a_sign, unknown_with_unicode_digits, unknown_without_leading_zeros, upper_case, with_a_no_break_space, with_an_information_separator, with_spaces |
| `POST /projects/{projectId}/tickets/{number}/ai/summary` | Pfadvariable `ticket` | UUID oder Zahl | 17 | beyond_a_long, beyond_an_int, blank, hexadecimal, negative, negative_hexadecimal, not_a_number, the_largest_long, with_a_fraction, with_a_no_break_space, with_a_sign, with_an_information_separator, with_an_inner_space, with_leading_zeros, with_spaces, with_unicode_digits, zero |
| `POST /projects/{projectId}/tickets/{number}/ai/summary` | Eigenschaft `language` | Körper | 9 | a_number, an_array, an_object, capitalized, empty, english, null, true, with_a_space |
| `POST /projects/{projectId}/tickets/{number}/ai/summary` | Körper als Ganzes | Körper | 8 | is_a_number, is_a_string, is_an_array, is_an_array_of_the_object, is_an_empty_object, is_null, is_true, with_an_unknown_property |
| `POST /projects/{projectId}/tickets/{number}/ai/summary` | Methode | 405 | 2 | delete, get |
| `POST /projects/{projectId}/tickets/{number}/ai/summary` | Pfad | 404 | 1 | slash |
| `POST /projects/{projectId}/tickets/{number}/ai/summary` | Portalkonto | 400, 403, 404, 405 | 6 | with_a_malformed_body, with_a_malformed_id, with_a_valid_request, with_an_invalid_value, with_an_unknown_tail, with_another_method |
| `POST /projects/{projectId}/tickets/{number}/ai/reply-draft` | Pfadvariable `project` | UUID oder Zahl | 11 | blank, not_a_uuid, too_long, unknown, unknown_with_a_sign, unknown_with_unicode_digits, unknown_without_leading_zeros, upper_case, with_a_no_break_space, with_an_information_separator, with_spaces |
| `POST /projects/{projectId}/tickets/{number}/ai/reply-draft` | Pfadvariable `ticket` | UUID oder Zahl | 17 | beyond_a_long, beyond_an_int, blank, hexadecimal, negative, negative_hexadecimal, not_a_number, the_largest_long, with_a_fraction, with_a_no_break_space, with_a_sign, with_an_information_separator, with_an_inner_space, with_leading_zeros, with_spaces, with_unicode_digits, zero |
| `POST /projects/{projectId}/tickets/{number}/ai/reply-draft` | Eigenschaft `channel` | Körper | 9 | a_number, an_array, an_object, capitalized, empty, null, portal, true, with_a_space |
| `POST /projects/{projectId}/tickets/{number}/ai/reply-draft` | Eigenschaft `goal` | Körper | 6 | a_fraction, a_number, a_text, an_array, an_object, true |
| `POST /projects/{projectId}/tickets/{number}/ai/reply-draft` | Körper als Ganzes | Körper | 8 | is_a_number, is_a_string, is_an_array, is_an_array_of_the_object, is_an_empty_object, is_null, is_true, with_an_unknown_property |
| `POST /projects/{projectId}/tickets/{number}/ai/reply-draft` | Methode | 405 | 2 | delete, get |
| `POST /projects/{projectId}/tickets/{number}/ai/reply-draft` | Pfad | 404 | 1 | slash |
| `POST /projects/{projectId}/tickets/{number}/ai/reply-draft` | Portalkonto | 400, 403, 404, 405 | 6 | with_a_malformed_body, with_a_malformed_id, with_a_valid_request, with_an_invalid_value, with_an_unknown_tail, with_another_method |
| unbekannter Pfad unter `/ai` | je Gruppe | 404 | 3 | requirement_with_an_unknown_tail, ticket_with_an_unknown_tail, wiki_with_an_unknown_tail |

Fälle im Katalog: 510 (documents 360, ticket 150); in der Tabelle jeder genau einmal gezählt: 510.

Antworten des Servers in den Fällen: 200 ok (42), 202 ok (83), 400 request.invalid (242), 403 auth.forbidden (17), 404 ai.run_not_found (8), 404 project.not_found (12), 404 requirement.not_found (12), 404 requirement.revision_not_found (4), 404 resource.not_found (21), 404 ticket.not_found (18), 404 wiki.page_not_found (12), 405 request.method_not_allowed (27), 412 requirement.version_conflict (5), 412 wiki.version_conflict (4), 428 requirement.precondition_required (3).

### H1: Bytezahl des tatsächlich zurückgegebenen Dokuments

`theMergedVersionAnswersEverySizeCaseOfTheSharedCatalog` prüft im Positivfall zusätzlich die UTF-8 Bytezahl des zurückgegebenen Dokuments gegen die Grenze von 1 MiB und gegen die erwartete Größe; Fälle: knapp darunter, genau auf der Grenze, ein Byte darüber, 999 950 Byte plus 50 000 Zeichen (Zeichen gegen Bytes). Der Testersatz zählt UTF-8 Bytes gleich (`H1-stand-in-limit-bytes`). Gegenproben: H1-limit-exactly, H1-limit-characters, H1-stand-in-limit-bytes.

### H2: ausführbare Liste der Gegenproben

`tools/mutations/manifest.json` hat 70 Einträge mit Datei, genau ersetztem Text, Selektor des Tests und erwarteter Abweichung. `tools/mutations/run.py` führt einen oder alle aus, stellt die Datei in jedem Fall wieder her (auch bei Abbruch) und wertet einen Eintrag nur als gefangen, wenn die unveränderte Fassung grün ist, die veränderte rot und der erwartete Test unter den scheiternden ist; ein Eintrag mit `keep` darf diese Tests nicht berühren. `tests/test_mutations.py` prüft, dass jeder ersetzte Text genau einmal vorkommt und die Tests existieren.

## Gegenproben aus dem Lauf

70 Einträge, Ergebnis: 70 caught. Alle Läufe im sauberen Worktree von e79d347. Alle Läufe hat nur der Autor ausgeführt.

| Befund | caught |
| --- | --- |
| F1 | 23 |
| F2 | 6 |
| F3 | 2 |
| F4 | 7 |
| F5 | 6 |
| F6 | 19 |
| H1 | 3 |
| H2 | 4 |

| Id | Befund | Schicht | Datei | Test | Erwartete Abweichung | Bleibt grün | Erste Abweichung | Ergebnis |
| --- | --- | --- | --- | --- | --- | --- | --- | --- |
| F1-ticket-text-changed | F1 | Antwortentwurf ersetzt keinen Text, der nach dem Klick geändert wurde (Ticket) | `TicketAi.tsx` | ai-assist.test.mjs ~ a text typed while | a text typed while | keiner | ai-assist.test.mjs#a text typed while the one check waits stays, the draft stays ready, and a new click replaces it | caught |
| F1-ticket-click-binding | F1 | Antwortentwurf: ein geändertes Ziel verwirft den bereitliegenden Entwurf und die laufende Prüfung (Ticket, erste Schicht) | `TicketAi.tsx` | ai-assist.test.mjs ~ a changed goal | a changed goal | keiner | ai-assist.test.mjs#a changed goal while the draft is offered drops the held draft, and the own text stays (F1) | caught |
| F1-requirement-take-over | F1 | Übernahme in den Anforderungseditor nur für die Eingaben des Klicks (Anforderung, Verwendung der Prüfung) | `RequirementAi.tsx` | ai-documents.test.mjs ~ take over | take over | keiner | ai-documents.test.mjs#a switch of the language while the take over is checked inserts nothing (F1) | caught |
| F1-wiki-document-compare | F1 | Einsetzen in den Wiki Editor nur, wenn der Editor noch das Dokument des Klicks zeigt (Entscheidung allein) | `wikiTakeOver.ts` | wikiTakeOver.test.ts | another document in the editor | keiner | wikiTakeOver.test.ts#another document in the editor under the same revision lets nothing in | caught |
| F1-wiki-binding | F1 | Einsetzen in den Wiki Editor nur für die Eingaben des Klicks (Entscheidung allein) | `wikiTakeOver.ts` | wikiTakeOver.test.ts | every input of the click counts | keiner | wikiTakeOver.test.ts#every input of the click counts: page, language, section, goal, own goal and revision | caught |
| F1-wiki-editor-unreadable | F1 | Wiki Editor: ein nicht lesbarer Editor (Speichern läuft, Konflikt, eigene Eingabe) lässt nichts ein | `wikiTakeOver.ts` | wikiTakeOver.test.ts | cannot be read now | keiner | wikiTakeOver.test.ts#an editor that cannot be read now (a save runs, a conflict is open, own input) lets nothing in | caught |
| F1-wiki-editor-revision | F1 | Wiki Editor: eine andere Revision im Editor lässt nichts ein | `wikiTakeOver.ts` | wikiTakeOver.test.ts | another revision | keiner | wikiTakeOver.test.ts#another revision in the editor lets nothing in | caught |
| F1-wiki-binding-live | F1 | Wiki: geänderte Eingaben der Seite lassen nichts ein | `wikiTakeOver.ts` | wikiTakeOver.test.ts | every input of the click counts | keiner | wikiTakeOver.test.ts#every input of the click counts: page, language, section, goal, own goal and revision | caught |
| F1-wiki-binding-held | F1 | Wiki: eine verworfene oder ersetzte Ausführung lässt nichts ein | `wikiTakeOver.ts` | wikiTakeOver.test.ts | a binding the page dropped | keiner | wikiTakeOver.test.ts#a binding the page dropped meanwhile, or replaced by another one, lets nothing in | caught |
| F1-wiki-same-null | F1 | Wiki: ohne gebundene Ausführung sind die Eingaben nie gleich | `wikiTakeOver.ts` | wikiTakeOver.test.ts | every input of the click counts | keiner | wikiTakeOver.test.ts#every input of the click counts: page, language, section, goal, own goal and revision | caught |
| F1-wiki-same-pageId | F1 | Wiki: ein geändertes Eingabefeld "pageId" lässt nichts ein | `wikiTakeOver.ts` | wikiTakeOver.test.ts | every input of the click counts | keiner | wikiTakeOver.test.ts#every input of the click counts: page, language, section, goal, own goal and revision | caught |
| F1-wiki-same-language | F1 | Wiki: ein geändertes Eingabefeld "language" lässt nichts ein | `wikiTakeOver.ts` | wikiTakeOver.test.ts | every input of the click counts | keiner | wikiTakeOver.test.ts#every input of the click counts: page, language, section, goal, own goal and revision | caught |
| F1-wiki-same-section | F1 | Wiki: ein geändertes Eingabefeld "section" lässt nichts ein | `wikiTakeOver.ts` | wikiTakeOver.test.ts | every input of the click counts | keiner | wikiTakeOver.test.ts#every input of the click counts: page, language, section, goal, own goal and revision | caught |
| F1-wiki-same-goal | F1 | Wiki: ein geändertes Eingabefeld "goal" lässt nichts ein | `wikiTakeOver.ts` | wikiTakeOver.test.ts | every input of the click counts | keiner | wikiTakeOver.test.ts#every input of the click counts: page, language, section, goal, own goal and revision | caught |
| F1-wiki-same-own | F1 | Wiki: ein geändertes Eingabefeld "own" lässt nichts ein | `wikiTakeOver.ts` | wikiTakeOver.test.ts | every input of the click counts | keiner | wikiTakeOver.test.ts#every input of the click counts: page, language, section, goal, own goal and revision | caught |
| F1-wiki-same-revision | F1 | Wiki: ein geändertes Eingabefeld "revision" lässt nichts ein | `wikiTakeOver.ts` | wikiTakeOver.test.ts | every input of the click counts | keiner | wikiTakeOver.test.ts#every input of the click counts: page, language, section, goal, own goal and revision | caught |
| F1-click-state-live | F1 | Gemeinsame Bedingung des Klicks: geänderte Eingaben der Seite stoppen das Schreiben | `clickState.ts` | clickState.test.ts | inputs of the page that changed | keiner | clickState.test.ts#without a click nothing is written | caught |
| F1-click-state-held | F1 | Gemeinsame Bedingung des Klicks: eine verworfene oder ersetzte Ausführung stoppt das Schreiben | `clickState.ts` | clickState.test.ts | a held execution that was dropped | keiner | clickState.test.ts#a held execution that was dropped or replaced since the click stops the write | caught |
| F1-wiki-verdict | F1 | Wiki Editor: die Seite wendet die Entscheidung vor dem Einsetzen an (Editor geändert) | `WikiAi.tsx` | ai-documents.test.mjs ~ take over | take over | keiner | ai-documents.test.mjs#a late result of the take over leaves the editor as it is when the person types into the editor meanwhile (F1) | caught |
| F1-ticket-auto-insert-empty | F1 | Antwortentwurf: automatisch nur in ein Feld, das bei der Ankunft noch leer ist (Mail und Portal) | `TicketAi.tsx` | ai-assist.test.mjs ~ draft is written stays | draft is written stays | keiner | ai-assist.test.mjs#a text typed while the mail draft is written stays, the draft is only offered to replace it (F2) | caught |
| F1-requirement-newer-take-over | F1 | Anforderungseditor: von zwei Übernahmen kommt nur die neuere an | `RequirementAi.tsx` | ai-documents.test.mjs ~ of two take overs only the newer one | of two take overs only the newer one | keiner | ai-documents.test.mjs#of two take overs only the newer one reaches the editor, answers in the order old then new | caught |
| F1-clipboard-one-write | F1 | Eine Zwischenablage Schreibung zur Zeit (Zusammenfassung) | `TicketAi.tsx` | ai-assist.test.mjs ~ two clicks right after each other | two clicks right after each other | keiner | ai-assist.test.mjs#two clicks right after each other start one check and one write (TASK-144, F3; TASK-145, H1) | caught |
| F1-write-sites-guard | F1 | Quelltest der Schreibstellen: Schutz der Übernahme in den Anforderungseditor | `RequirementAi.tsx` | writeSites.test.ts | each listed write site still holds its comparison | keiner | writeSites.test.ts#each listed write site still holds its comparison and its browser tests exist | caught |
| F2-stable-version | F2 | Stabiler Quellenstand der Ticketläufe: gleiche Version in zwei Durchläufen | `TicketAssist.java` | AssistApiTest#aChangeOfTheVersionAloneBetweenTwoPassesCostsAnotherPass | aChangeOfTheVersionAloneBetweenTwoPassesCostsAnotherPass | keiner | AssistApiTest#aChangeOfTheVersionAloneBetweenTwoPassesCostsAnotherPass | caught |
| F2-stable-digest | F2 | Stabiler Quellenstand der Ticketläufe: gleiche Prüfsumme in zwei Durchläufen | `TicketAssist.java` | AssistApiTest#anEntryThatJoinsInTheMiddleOfAPassOfAStartIsNeverReadHalf | anEntryThatJoinsInTheMiddleOfAPassOfAStartIsNeverReadHalf | keiner | AssistApiTest#anEntryThatJoinsInTheMiddleOfAPassOfAStartIsNeverReadHalf | caught |
| F2-never-settles | F2 | Ein Stand, der sich nie setzt, endet mit 503 statt mit einem gemischten Stand | `TicketAssist.java` | AssistApiTest#aStateThatNeverSettlesEndsTheStartWith503AndNoExecution | aStateThatNeverSettlesEndsTheStartWith503AndNoExecution | keiner | AssistApiTest#aStateThatNeverSettlesEndsTheStartWith503AndNoExecution | caught |
| F2-check-retryable | F2 | Die Prüfung eines Vorschlags meldet einen Sperrkonflikt als 503, nicht als geänderte Quelle | `TicketAssist.java` | AssistApiTest#aLockConflictWhileTheSourcesAreReadAnswers503AtTheStartAndTheCheckAndNeverReadsItAsAChangedSource<br>AssistApiTest#theCheckOfASuggestionSettlesLikeAStart | aLockConflictWhileTheSourcesAreRead | keiner | AssistApiTest#aLockConflictWhileTheSourcesAreReadAnswers503AtTheStartAndTheCheckAndNeverReadsItAsAChangedSource | caught |
| F2-requirement-retryable | F2 | Die Prüfung eines Vorschlags der Anforderungsprüfung meldet einen Sperrkonflikt als 503, nicht als geänderte Quelle | `RequirementAssist.java` | AssistDocumentsApiTest#aLockConflictWhileASuggestionOfADocumentIsCheckedAnswers503AndNeverReadsItAsAChangedSource | aLockConflictWhileASuggestionOfADocument | keiner | AssistDocumentsApiTest#aLockConflictWhileASuggestionOfADocumentIsCheckedAnswers503AndNeverReadsItAsAChangedSource | caught |
| F2-wiki-retryable | F2 | Die Prüfung eines Vorschlags der Wiki Überarbeitung meldet einen Sperrkonflikt als 503, nicht als geänderte Quelle | `WikiAssist.java` | AssistDocumentsApiTest#aLockConflictWhileASuggestionOfADocumentIsCheckedAnswers503AndNeverReadsItAsAChangedSource | aLockConflictWhileASuggestionOfADocument | keiner | AssistDocumentsApiTest#aLockConflictWhileASuggestionOfADocumentIsCheckedAnswers503AndNeverReadsItAsAChangedSource | caught |
| F3-expiry-by-time | F3 | Ein abgelaufener Vorschlag antwortet abgelaufen, auch wenn die Bereinigung die Zeile nicht gelöscht hat (Anforderung) | `RunService.java` | AssistDocumentsApiTest#theTakeOverOfTheRequirementAnswersEveryCaseOfTheSharedCatalog | theTakeOverOfTheRequirementAnswersEveryCaseOfTheSharedCatalog | keiner | AssistDocumentsApiTest#theTakeOverOfTheRequirementAnswersEveryCaseOfTheSharedCatalog | caught |
| F3-expiry-wiki | F3 | Ein abgelaufener Vorschlag antwortet abgelaufen, auch wenn die Bereinigung die Zeile nicht gelöscht hat (Wiki) | `RunService.java` | AssistDocumentsApiTest#theResultRouteOfTheWikiAnswersEveryCaseOfTheSharedCatalog | theResultRouteOfTheWikiAnswersEveryCaseOfTheSharedCatalog | keiner | AssistDocumentsApiTest#theResultRouteOfTheWikiAnswersEveryCaseOfTheSharedCatalog | caught |
| F4-java-whitespace-nbsp | F4 | Leerraum von Java in der Oberfläche: U+00A0 gehört nicht dazu | `visibleText.ts` | stripWhitespace.test.ts | javaWhitespace answers like the list for every code point | keiner | stripWhitespace.test.ts#javaWhitespace answers like the list for every code point | caught |
| F4-java-whitespace-controls | F4 | Leerraum von Java in der Oberfläche: U+001C bis U+001F gehören dazu | `visibleText.ts` | stripWhitespace.test.ts | javaWhitespace answers like the list for every code point | keiner | stripWhitespace.test.ts#javaWhitespace answers like the list for every code point | caught |
| F4-requirement-proposal-trim | F4 | Stelle eines Vorschlags mit dem Kürzen von Java gesucht | `requirementProposal.ts` | requirementProposal.test.ts | white space of Java at the ends of passage and suggestion is stripped | keiner | requirementProposal.test.ts#the passage of the report: a leading no break space is no part of "Ein Ziel" and finds nothing | caught |
| F4-server-ticket-line | F4 | Server: Zeile eines Felds der Zusammenfassung mit dem Kürzen von Java | `TicketAssist.java` | AssistApiTest#theTicketSourcesAreStrippedLikeJavaForEveryCaseOfTheSharedCatalog | theTicketSourcesAreStrippedLikeJavaForEveryCaseOfTheSharedCatalog | keiner | AssistApiTest#theTicketSourcesAreStrippedLikeJavaForEveryCaseOfTheSharedCatalog | caught |
| F4-server-ticket-entry | F4 | Server: Name, Betreff und Text eines Eintrags mit dem Kürzen von Java | `TicketAssist.java` | AssistApiTest#theTicketSourcesAreStrippedLikeJavaForEveryCaseOfTheSharedCatalog | theTicketSourcesAreStrippedLikeJavaForEveryCaseOfTheSharedCatalog | keiner | AssistApiTest#theTicketSourcesAreStrippedLikeJavaForEveryCaseOfTheSharedCatalog | caught |
| F4-server-draft-goal | F4 | Server: Ziel des Antwortentwurfs mit dem Kürzen von Java | `TicketAssist.java` | AssistApiTest#theTicketRoutesAnswerEveryCaseOfTheSharedCatalog | theTicketRoutesAnswerEveryCaseOfTheSharedCatalog | keiner | AssistApiTest#theTicketRoutesAnswerEveryCaseOfTheSharedCatalog | caught |
| F4-stand-in-ticket-line | F4 | Testersatz: Zeile eines Felds der Zusammenfassung mit dem Kürzen von Java | `backend.mjs` | assist-cases.test.mjs ~ sources of a ticket | sources of a ticket | keiner | assist-cases.test.mjs#the sources of a ticket are stripped like Java for every case of the shared catalog | caught |
| F5-fence-language | F5 | Sprache eines Codezauns geprüft vor jeder Umwandlung (Wiki Schreiber) | `WikiMarkdown.java` | WikiMarkdownTest#aLineOfGreekCapitalSigmasIsWrittenReadAndCheckedInBoundedTimeInEveryPlace | aLineOfGreekCapitalSigmasIsWrittenReadAndCheckedInBoundedTimeInEveryPlace | keiner | WikiMarkdownTest#aLineOfGreekCapitalSigmasIsWrittenReadAndCheckedInBoundedTimeInEveryPlace | caught |
| F5-link-scheme | F5 | Schema wiki: durch Vergleich von fünf Zeichen (Wiki Leser) | `WikiMarkdown.java` | WikiMarkdownTest#aLineOfGreekCapitalSigmasIsWrittenReadAndCheckedInBoundedTimeInEveryPlace | aLineOfGreekCapitalSigmasIsWrittenReadAndCheckedInBoundedTimeInEveryPlace | keiner | WikiMarkdownTest#aLineOfGreekCapitalSigmasIsWrittenReadAndCheckedInBoundedTimeInEveryPlace | caught |
| F5-provider-answer | F5 | Wortsuche in der Antwort eines Anbieters ohne Umwandlung | `AiAdapters.java` | AiInternalsTest#aRefusalOfAProviderIsClassifiedByItsWordsInLinearTime | aRefusalOfAProviderIsClassifiedByItsWordsInLinearTime | keiner | AiInternalsTest#aRefusalOfAProviderIsClassifiedByItsWordsInLinearTime | caught |
| F5-release-entry | F5 | Längengrenze eines Eintrags der Freigabeliste vor der Umwandlung | `AiTargets.java` | AiInternalsTest#anAddressPartLongerThanAnyValidOneIsRefusedBeforeAnyConversion | anAddressPartLongerThanAnyValidOneIsRefusedBeforeAnyConversion | keiner | AiInternalsTest#anAddressPartLongerThanAnyValidOneIsRefusedBeforeAnyConversion | caught |
| F5-ipv6-literal | F5 | Längengrenze eines IPv6 Literals vor der Umwandlung | `AiTargets.java` | AiInternalsTest#anAddressPartLongerThanAnyValidOneIsRefusedBeforeAnyConversion | anAddressPartLongerThanAnyValidOneIsRefusedBeforeAnyConversion | keiner | AiInternalsTest#anAddressPartLongerThanAnyValidOneIsRefusedBeforeAnyConversion | caught |
| F5-unlisted-conversion | F5 | Quelltextprüfung: neue Umwandlung ohne Grenze in der Liste | `WikiMarkdown.java` | UnicodeConversionSourceTest#everyConversionByUnicodeRulesInTheModulesIsListedWithItsBound | everyConversionByUnicodeRulesInTheModulesIsListedWithItsBound | keiner | UnicodeConversionSourceTest#everyConversionByUnicodeRulesInTheModulesIsListedWithItsBound | caught |
| F6-server-required-revision | F6 | Server: fehlende Revision der Anforderungsoption ist 400, bevor ein Objekt gelesen wird | `RequirementAssistController.java` | AssistDocumentsApiTest#theOptionRoutesAnswerEveryCaseOfTheSharedCatalog | theOptionRoutesAnswerEveryCaseOfTheSharedCatalog | keiner | AssistDocumentsApiTest#theOptionRoutesAnswerEveryCaseOfTheSharedCatalog | caught |
| F6-stand-in-no-trim | F6 | Testersatz: kein trim in der KI Unterstützung (Quelltest) | `backend.mjs` | assist-cases.test.mjs ~ never uses trim | never uses trim | keiner | assist-cases.test.mjs#the AI assistance of the stand in never uses trim | caught |
| F6-catalog-required-input | F6 | Fallkatalog: jede Pflichteingabe des Vertrags hat einen Fall | `assist-routes.json` | AssistContractTest#everyOperationAndEveryRequiredInputOfTheContractHasACaseInTheSharedCatalog | everyOperationAndEveryRequiredInputOfTheContractHasACaseInTheSharedCatalog | keiner | AssistContractTest#everyOperationAndEveryRequiredInputOfTheContractHasACaseInTheSharedCatalog | caught |
| H1-limit-exactly | H1 | Größengrenze der zusammengeführten Fassung: genau 1 MiB wird angenommen | `WikiDocument.java` | AssistDocumentsApiTest#theMergedVersionAnswersEverySizeCaseOfTheSharedCatalog | theMergedVersionAnswersEverySizeCaseOfTheSharedCatalog | keiner | AssistDocumentsApiTest#theMergedVersionAnswersEverySizeCaseOfTheSharedCatalog | caught |
| H1-limit-characters | H1 | Größengrenze der zusammengeführten Fassung zählt Bytes, nicht Zeichen | `WikiDocument.java` | AssistDocumentsApiTest#theMergedVersionAnswersEverySizeCaseOfTheSharedCatalog | theMergedVersionAnswersEverySizeCaseOfTheSharedCatalog | keiner | AssistDocumentsApiTest#theMergedVersionAnswersEverySizeCaseOfTheSharedCatalog | caught |
| H1-stand-in-limit-bytes | H1 | Testersatz: Größengrenze der zusammengeführten Fassung zählt UTF-8 Bytes | `backend.mjs` | assist-cases.test.mjs ~ size case | size case | keiner | assist-cases.test.mjs#the merged version answers every size case of the shared catalog like the server | caught |
| H2-wiki-split-select | H2 | Wiki: Fassung und Entwurfsrevision in zwei Abfragen (mit der genannten Revision): die Vorgabe einer einzigen Abfrage scheitert, die Revisionsbindung bleibt grün | `WikiRepository.java` | AssistDocumentsApiTest#everyPathOfTheDocumentUseCasesReadsItsContentInOneStatement<br>AssistDocumentsApiTest#aSaveOfTheDraftBetweenTheReadingsOfAStartNeverPairsTheBaseRevisionWithNewerContent | everyPathOfTheDocumentUseCasesReadsItsContentInOneStatement | aSaveOfTheDraftBetweenTheReadingsOfAStartNeverPairsTheBaseRevisionWithNewerContent | AssistDocumentsApiTest#everyPathOfTheDocumentUseCasesReadsItsContentInOneStatement | caught |
| H2-wiki-newest-draft | H2 | Wiki: der Inhalt kommt vom inzwischen neuesten Entwurf statt von der genannten Revision: die Revisionsbindung scheitert | `WikiRepository.java` | AssistDocumentsApiTest#aSaveOfTheDraftBetweenTheReadingsOfAStartNeverPairsTheBaseRevisionWithNewerContent | aSaveOfTheDraftBetweenTheReadingsOfAStartNeverPairsTheBaseRevisionWithNewerContent | keiner | AssistDocumentsApiTest#aSaveOfTheDraftBetweenTheReadingsOfAStartNeverPairsTheBaseRevisionWithNewerContent | caught |
| H2-requirement-split-select | H2 | Anforderung: Stand und Revision in zwei Abfragen: die Vorgabe einer einzigen Abfrage scheitert | `RequirementRepository.java` | AssistDocumentsApiTest#everyPathOfTheDocumentUseCasesReadsItsContentInOneStatement | everyPathOfTheDocumentUseCasesReadsItsContentInOneStatement | keiner | AssistDocumentsApiTest#everyPathOfTheDocumentUseCasesReadsItsContentInOneStatement | caught |
| H2-requirement-split-pairing | H2 | Anforderung: Stand und Revision in zwei Abfragen: ein Speichern dazwischen paart die Version mit neuerem Inhalt | `RequirementRepository.java` | AssistDocumentsApiTest#aSaveBetweenTheReadingsOfAStartNeverPairsTheNamedVersionWithNewerContent | aSaveBetweenTheReadingsOfAStartNeverPairsTheNamedVersionWithNewerContent | keiner | AssistDocumentsApiTest#aSaveBetweenTheReadingsOfAStartNeverPairsTheNamedVersionWithNewerContent | caught |
| F6-binding-trim | F6 | Testersatz: Ränder einer UUID bis U+0020 gekürzt wie Java trim, nicht wie JavaScript | `springBinding.mjs` | assist-cases.test.mjs ~ document routes answer every input class | document routes answer every input class | keiner | assist-cases.test.mjs#the document routes answer every input class of the shared catalog like the server | caught |
| F6-binding-whitespace | F6 | Testersatz: Zahl in Pfad und Parameter ohne die Leerzeichen von Java, nicht die von JavaScript | `springBinding.mjs` | assist-cases.test.mjs ~ document routes answer every input class | document routes answer every input class | keiner | assist-cases.test.mjs#the document routes answer every input class of the shared catalog like the server | caught |
| F6-binding-unicode-digits | F6 | Testersatz: Ziffern anderer Schriften zählen wie bei Character.digit | `springBinding.mjs` | assist-cases.test.mjs ~ document routes answer every input class | document routes answer every input class | keiner | assist-cases.test.mjs#the document routes answer every input class of the shared catalog like the server | caught |
| F6-binding-uuid-length | F6 | Testersatz: eine UUID über 36 Zeichen ist 400 | `springBinding.mjs` | assist-cases.test.mjs ~ document routes answer every input class | document routes answer every input class | keiner | assist-cases.test.mjs#the document routes answer every input class of the shared catalog like the server | caught |
| F6-binding-required-parameter | F6 | Testersatz: eine fehlende oder unlesbare Revision der Anforderungsoption ist 400 | `springBinding.mjs` | assist-cases.test.mjs ~ document routes answer every input class | document routes answer every input class | keiner | assist-cases.test.mjs#the document routes answer every input class of the shared catalog like the server | caught |
| F6-binding-repeated-text | F6 | Testersatz: wiederholte Textparameter werden mit Komma verbunden | `springBinding.mjs` | assist-cases.test.mjs ~ document routes answer every input class | document routes answer every input class | keiner | assist-cases.test.mjs#the document routes answer every input class of the shared catalog like the server | caught |
| F6-binding-text-null | F6 | Testersatz: die Zeichenfolge null im Körper ist kein Wert, wie bei Jackson | `springBinding.mjs` | assist-cases.test.mjs ~ document routes answer every input class | document routes answer every input class | keiner | assist-cases.test.mjs#the document routes answer every input class of the shared catalog like the server | caught |
| F6-binding-fraction | F6 | Testersatz: ein Bruchteil im Körper wird abgeschnitten, nicht gerundet | `springBinding.mjs` | assist-cases.test.mjs ~ document routes answer every input class | document routes answer every input class | keiner | assist-cases.test.mjs#the document routes answer every input class of the shared catalog like the server | caught |
| F6-binding-text-coercion | F6 | Testersatz: eine Zahl oder ein Wahrheitswert wird als Text gelesen | `springBinding.mjs` | assist-cases.test.mjs ~ document routes answer every input class | document routes answer every input class | keiner | assist-cases.test.mjs#the document routes answer every input class of the shared catalog like the server | caught |
| F6-binding-unmapped-tail | F6 | Testersatz: ein Pfad unter /ai ohne Zuordnung ist 404 resource.not_found | `springBinding.mjs` | assist-cases.test.mjs ~ document routes answer every input class | document routes answer every input class | keiner | assist-cases.test.mjs#the document routes answer every input class of the shared catalog like the server | caught |
| F6-binding-method | F6 | Testersatz: eine andere Methode an einer bekannten Route ist 405 | `springBinding.mjs` | assist-cases.test.mjs ~ document routes answer every input class | document routes answer every input class | keiner | assist-cases.test.mjs#the document routes answer every input class of the shared catalog like the server | caught |
| F6-binding-ticket-number | F6 | Testersatz: eine Ticketnummer ohne Ticket (null, negativ, riesig) wird wie unbekannt gesucht | `springBinding.mjs` | assist-cases.test.mjs ~ ticket routes answer every input class | ticket routes answer every input class | keiner | assist-cases.test.mjs#the ticket routes answer every input class of the shared catalog like the server | caught |
| F6-binding-before-portal | F6 | Testersatz: die Bindung der Anfrage kommt vor der Prüfung des Portalkontos | `backend.mjs` | assist-cases.test.mjs ~ document routes answer every input class | document routes answer every input class | keiner | assist-cases.test.mjs#the document routes answer every input class of the shared catalog like the server | caught |
| F6-server-ticket-number-type | F6 | Server: die Ticketnummer des Pfads ist eine long, kein int | `TicketAssistController.java` | AssistApiTest#everyInputClassOfTheTicketRoutesIsAnsweredAsTheSharedCatalogSays | everyInputClassOfTheTicketRoutesIsAnsweredAsTheSharedCatalogSays | keiner | AssistApiTest#everyInputClassOfTheTicketRoutesIsAnsweredAsTheSharedCatalogSays | caught |
| F6-server-body-required | F6 | Server: ein fehlender oder null Körper der Anforderungsprüfung ist ein leerer Körper, kein 400 | `RequirementAssistController.java` | AssistDocumentsApiTest#everyInputClassOfTheDocumentRoutesIsAnsweredAsTheSharedCatalogSays | everyInputClassOfTheDocumentRoutesIsAnsweredAsTheSharedCatalogSays | keiner | AssistDocumentsApiTest#everyInputClassOfTheDocumentRoutesIsAnsweredAsTheSharedCatalogSays | caught |
| F6-catalog-coverage | F6 | Katalog: jede Eingabeklasse jeder Route hat einen Fall (Abdeckung gegen den Vertrag) | `assist-inputs.json` | AssistInputsCoverageTest#everyPathVariableQueryParameterAndBodyPropertyOfTheContractHasItsCasesInTheInputCatalog | everyPathVariableQueryParameterAndBodyPropertyOfTheContractHasItsCasesInTheInputCatalog | keiner | AssistInputsCoverageTest#everyPathVariableQueryParameterAndBodyPropertyOfTheContractHasItsCasesInTheInputCatalog | caught |


## Grenzen und benannte Abweichungen

1. **Kein REPEATABLE READ** (siehe oben): stabiler Stand aus Durchläufen mit der benannten Restgrenze für Daten ohne Versionszähler.
2. **Suchmodul** (S7): quadratische Zeit bei langen Folgen großer Sigma, nicht Teil des Auftrags.
3. **Zweite Schichten:** Die Bedingungen, die nach dem Verwerfen durch den Effekt der Seite nur über die reinen Funktionen einzeln erreichbar sind, sind durch die Wahrheitstafeln belegt; die Seite ruft die Funktionen auf, und das belegt der Quelltest der Schreibstellen und das Zusammenspiel der Browsertests. Der Vergleich nach dem Lesen („Text ersetzen“) ist nach dem Effekt der Seite über die Oberfläche allein nicht erreichbar.
4. **Testersatz:** JSON Zahlen über 2^53 verlieren in JavaScript ihren genauen Wert; die Ziffernbereiche folgen der Unicode Fassung von Node.js, nicht der des JDK; Inhaltstypen werden nicht nachgebildet (der Browser sendet JSON).
5. **Serverseitige Idempotenz der Bestätigung** (H1 von TASK-148) und das erneute Abfragen beim Kopieren eines Befunds (TASK-147) bleiben benannte Grenzen, nicht Teil dieses Auftrags.
6. **Nur vom Autor ausgeführt:** alle Gegenproben und Läufe; keine unabhängige Wiederholung.

## Ausgeführt

Alle Läufe am Commit der Gegenproben (siehe oben), lokal gegen PostgreSQL 16 mit JDK 21, ohne Aufrufe echter KI Anbieter. Die Befehle sind so angegeben, dass die Prüfung sie wiederholen kann.

| Lauf | Befehl | Ergebnis |
| --- | --- | --- |
| Repository | `python3 scripts/validate_repository.py` | OK |
| Aufgabenübersicht | `python3 scripts/task_board.py --check` | aktuell |
| Python Tests | `python3 -m unittest discover -s tests -v` | 172 Tests, OK (darunter `tests/test_mutations.py`) |
| Diff | `git diff --check` | keine Beanstandung |
| Backend KI, Assist, Wiki, Anforderungen | im Ordner backend `./mvnw -o -Djava.version=21 test -Dtest='taskmanager.ai.**.*Test,taskmanager.assist.**.*Test,taskmanager.wiki.**.*Test,taskmanager.requirements.**.*Test,ModuleStructureTest,MigrationConventionTest,DatabaseFoundationTest,ApplicationLifecycleTest'` mit den JDBC Einstellungen des lokalen PostgreSQL | 170 Tests, 0 Fehler |
| Backend Tickets, Helpdesk, Suche, SLA, Projekte, Dateien | dasselbe mit `taskmanager.tickets.**.*Test,taskmanager.helpdesk.**.*Test,taskmanager.search.**.*Test,taskmanager.sla.**.*Test,taskmanager.projects.**.*Test,taskmanager.files.**.*Test,PermissionsContractTest` | 278 Tests, 0 Fehler |
| Oberfläche Bau und Typen | im Ordner frontend `npm run verify` | OK |
| Einheitentests | `node --test tests/*.test.ts` | 153 Tests, 0 Fehler |
| Browsertests | `TASKMANAGER_BROWSER=/opt/pw-browsers/chromium node --test --test-concurrency=2 tests/browser/*.test.mjs` (23 Dateien, darunter ai-documents, ai-assist, assist-cases, ai, wiki, requirements, requirementLinks, app, helpdesk, portal, sla) | 424 Tests, 0 Fehler |
| Gegenproben Oberfläche und Einheitentests | `python3 tools/mutations/run.py --root <Worktree> --ids <alle 42 Einträge>` | 42 gefangen |
| Gegenproben Browsertests, zweiter Lauf | derselbe Aufruf mit den 23 Einträgen der Browsertests, zur Aufdeckung unsteter Tests | 23 gefangen |
| Gegenproben Backend | `MUTATION_MVN_ARGS='-Djava.version=21 …' python3 tools/mutations/run.py --root <Worktree> --ids <alle 28 Einträge>` nacheinander | 28 gefangen |

Nicht gelaufen: echte Anbieter (TASK-128), die Prüfung durch Codex und die Abnahme durch Holger.

