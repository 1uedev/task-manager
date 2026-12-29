# Eigene Gegenprüfung von TASK-196 vor dem Ergebnis PR

Gegenprüfung im Stil der Codex Berichte gegen den fertigen Stand des Branches `claude/project-thread-ro84n4`, je Befundklasse aus [REVIEW_TASK-194_PR-477.md](REVIEW_TASK-194_PR-477.md) und [REVIEW_TASK-194_CLAUDE.md](REVIEW_TASK-194_CLAUDE.md). Es liefen nur gezielte Tests (siehe „Was lief“); die vollständigen Läufe übernimmt CI. Der Konflikthinweis der Seite (Teil von Punkt 7) kam vorab als TASK-198 (PR #480) und ist hier mit übernommen, die Tests dazu sind verschärft.

## Ergebnis

Keine offenen Befunde im Umfang. Jede der acht Klassen ist über alle in der Tabelle genannten Varianten durch einen Test belegt, und je Klasse zeigt mindestens eine Gegenprobe, dass der Test ohne die Behebung rot wird (19 Gegenproben, 18 gefangen, eine nicht unterscheidend, siehe unten). Benannte Grenzen und eine Abweichung vom Vorgehen stehen am Ende und brauchen Holgers Kenntnis.

## 1. Rücksicherung (Claude F1, Kriterium 1)

`NotificationsRestore.holdOpenNotifications` setzt `pending` und `sending` auf `uncertain` mit dem Grund `notifications.restored`, in der einen Transaktion von `after-restore`, mit einem Auditeintrag je Unternehmen.

| Variante | Ergebnis | Beleg |
| --- | --- | --- |
| wartend mit eingereihtem Auftrag | `uncertain`, Auftrag sendet nichts | `NotificationApiTest.aRestoreHoldsEveryOpenNotificationAndTheirJobsSendNothingWhileANewEventStillMails` |
| wartend nach gescheitertem Versuch (Auftrag wartet auf Wiederholung) | dasselbe | ebenda |
| gerade versendet (`sending`) | dasselbe | ebenda |
| schon gesendet | bleibt `sent` | ebenda |
| Auftrag läuft nach der Rücksicherung in jedem Versuch | sendet nie, Zustand bleibt | ebenda (Versuch 1 und 2 je Zeile) |
| neues Ereignis nach der Rücksicherung | wird wie gewohnt gemailt | ebenda |
| Befehl `after-restore` selbst: Bericht, Audit, Detailzähler, Fehlerfall, Wiederholung | „Notifications held as uncertain: 3“, `{"held":3}`, bei Fehler nichts geändert, bei Wiederholung einmal gezählt | `AfterRestoreCommandTest` (Fixture mit allen Zuständen und Aufträgen) |
| Dokumentation | Tabelle, Fall O09, Hinweis auf den Probelauf | `docs/BACKUP_RESTORE.md`, `docs/OPERATIONS.md` |

Gegenproben: M6 (Aufruf im Befehl entfernt) rot, M13 (Audit entfernt) rot.

## 2. Rechte je Ereignisart (Codex F1, Claude F2, Kriterium 2)

`RecipientRights` entscheidet je Art mit `Permissions.inspectAccount` und denselben Regeln, die die Anwendung für diese Auskunft anwendet. Beleg für alle Fälle: `NotificationApiTest.everyKindMailsOnlyPersonsWhomTheApplicationShowsExactlyThatInformation`.

| Art | Fall | Ergebnis |
| --- | --- | --- |
| Eskalation | alle Leseregeln | gesendet |
| Eskalation | ohne `priority`, ohne `customer`, ohne beide | `skipped/no_deadline_right`, keine Mail |
| Antwort per Mail | alle Regeln | gesendet |
| Antwort per Mail | ohne `helpdesk.reply` | `no_answer_right` |
| Antwort per Mail | nur `title` lesbar, nur `title` und `mail`, nur `title` und `contact` | je `no_answer_right` |
| Antwort per Mail | ohne `ticket.read` | `no_read_right` |
| Antwort aus dem Portal | `ticket.read` mit `mail` lesbar, ohne Antwortrecht nötig | gesendet |
| Antwort aus dem Portal | nur `title`; `contact` statt `mail` | `no_answer_right` |
| Antwort aus dem Portal | ohne `ticket.read` | `no_read_right` |
| Zuweisung | ohne `ticket.read` | `no_read_right`; der Titel steht nur bei lesbarem Feld `title` (`theMailNamesTheTitleOnlyForAReaderOfTheTitle...`) |

Gegenproben: M4 (Antwortrecht nicht verlangt) rot, M10 (Portalantwort mit dem Profil der Mail) rot.

## 3. Empfängerauswahl (Codex F2, F5, F6, Kriterium 3)

| Variante | Ergebnis | Beleg |
| --- | --- | --- |
| Zuweisung durch die Person selbst | keine Mail | `noMailGoesToTheActor...` und `theActingPersonIsNeverMailedAboutTheirOwnActionForAnyKind` |
| Kundenmail, die die zuständige Person aus der Prüfwarteschlange zuordnet (Ereignisfeld `actor`) | keine Mail; dieselbe Mail von einer anderen Person zugeordnet mailt die zuständige Person | ebenda |
| Portalbeitrag mit `actor` gleich der zuständigen Person | keine Mail | ebenda |
| Eskalation durch die eigene Änderung der Priorität (Person aus der laufenden Anfrage, Ereignis ohne `actor`) | die Gruppe erhält Mails, die handelnde Person nicht | ebenda (PUT `/sla/priority`) |
| Gruppe von 230 Mitgliedern mit Fremdkonten, Reihenfolge der Kennungen so, dass Berechtigte hinter der Obergrenze liegen | alle Berechtigten bis 200 erhalten Mails, die Obergrenze zählt nach der Rechteprüfung | `aGroupLargerThanTheLimitKeepsTheMembersWhoMayReadWhateverTheOrderOfTheirIdentifiers` |
| Adresse, Zuständigkeit, Gruppe, Schalter ändern sich während der Vorbereitung (gehaltene Sperre, dann Änderung, dann Freigabe) | die Entscheidung beruht auf dem Stand nach den Sperren | `everythingThePreparationDecidesOnIsReadAfterItsLocksWereTaken` |

Gegenproben: M2 (Person der Anfrage nicht ausgenommen) rot, M9 (benannte handelnde Person nicht ausgenommen) rot, M3 (Rechteprüfung vor der Obergrenze entfällt) rot.

## 4. Ausfall des Mailservers (Codex F4, Kriterium 4)

`JobHandler.concurrencyGroup()`, Gruppe `mail.send` für `ReplySender` und `NotificationSender`, Grenze Fäden minus eins (mindestens eins) je Ausführer. Beleg: `JobExecutorTest.attemptsOfOneGroupNeverOccupyEveryWorkerThread` (zwei Handler der Gruppe, mehr wartende Aufträge als Fäden, höchstens ein Faden belegt, ein wiederkehrender Auftrag läuft innerhalb seines Takts, die Belegung wird nach jedem Ende frei) und `NotificationApiTest.bothSendersShareOneConcurrencyGroupSoTheyNeverTakeEveryThread` (beide Versender melden dieselbe Gruppe). Gegenproben: M1 (Grenze gleich Fadenzahl) rot, M11 (Mailantworten außerhalb der Gruppe) rot.

## 5. Gehaltene Sperren (Codex F3, Kriterium 5)

`NotificationApiTest.aHeldRightsRowAnswersRetryableBusyAtEveryEndpointOfTheNotifications` hält die Rechtezeile wie eine lange Rechteänderung und ruft jeden Endpunkt auf (Einstellungen lesen und ändern, Liste, Vermerk): überall 503 `notifications.busy` mit `Retry-After`, auch weil die Vorprüfung des Rechts nun eingepackt ist. `aHeldSettingsRowOrItemRowIsBusyWhereTheEndpointLocksItAndTheOtherEndpointsStillAnswer` hält die Einstellungszeile (nur das Ändern wartet und antwortet 503, Lesen, Liste und Vermerk antworten) und die Zeile der Benachrichtigung (nur der Vermerk antwortet 503, ohne etwas zu ändern). `aSettingsLockNotGrantedInTimeAnswersRetryableBusyAndChangesNothing` belegt, dass beim Ändern nichts gespeichert wird. Gegenprobe: M5 (Vorprüfung nicht eingepackt) rot.

## 6. Adresse (Claude F3, Codex H2, Kriterium 6)

`platform.MailAddress` ist die eine Regel; `MailAddresses` (Konto), `DirectoryService` (Helpdesk Adressen) und der Versand rufen sie auf, der Constraint `identity_account_email_form` (V0079) spiegelt sie.

| Variante | Beleg |
| --- | --- |
| Namensteil mit 63 und 64 Zeichen, Teil vor dem `@` mit 64 und 65 Zeichen, Gesamtlänge 254 und 255, einteilige Domäne | `theAccountTheDatabaseAndTheSenderAcceptExactlyTheSameAddresses` (Konto und Versand) und `NotificationAddressMigrationTest.theDatabaseAcceptsExactlyWhatTheRuleAccepts` (Datenbank, dieselbe Matrix) |
| eine vom Konto angenommene Adresse wird beim Versand angenommen | `anAddressTheAccountAcceptsIsSentTo` |
| Bestandskonten mit Adressen, die die Regel verletzen | V0079 setzt sie auf null (mit `raise notice`), gute bleiben; die Migration scheitert nicht (`anAddressThatBreaksTheRuleIsRemovedAndTheOthersStay`) |
| Administrationsaufruf `PUT /accounts/{id}/email` bei gehaltener Kontenzeile | 503 `auth.busy`, Adresse bleibt (`IdentityBusyApiTest`) |

Gegenprobe: M8 (63er Namensteil auf 64 gelockert) rot. Benannte Folge für Bestandsdaten: Adressen, die die neue Regel verletzen, werden gelöscht und müssen neu eingetragen werden (README und Migrationskommentar nennen es).

## 7. Seite (Claude F4, Codex F8, Kriterium 7)

Der Hinweis gehört der Seite, nicht dem Formular, das mit jeder Version neu gebaut wird; jeder Ausgang setzt Fokus auf den Hinweis. Jeder Browsertest wartet nach dem Erscheinen 1,5 Sekunden und prüft dann, dass der Hinweis noch steht, die Art stimmt (`data-kind`) und der Fokus darauf liegt (`lasting` in `notifications.test.mjs`).

| Ausgang | Art | Eingaben | Test |
| --- | --- | --- | --- |
| gespeichert | success | gespeicherte Werte | `a saved change says so and keeps the focus on the notice` |
| gespeichert ohne Änderung (Server liefert dieselbe Version) | success, eigener Text | | `saving what is already stored is told as unchanged` |
| 412 Konflikt | info | die gespeicherten Werte ersetzen die Eingabe, der Hinweis nennt es | `a conflict keeps its notice and focus ...` |
| 400 Postfach unbrauchbar | problem | Eingaben bleiben | `a refused mailbox is a problem ...` |
| 503 gehalten | problem | Eingaben bleiben, nächster Versuch speichert | `a held lock is a problem, the input stays and the next try saves` |
| Verbindungsabbruch | problem | Eingaben bleiben | `a lost connection is a problem ...` |
| 403 entzogenes Recht | die Anwendung nimmt der ganzen Seite das Recht, die Absage steht dort und bleibt | | `a withdrawn right is told as forbidden and the text stays` |
| Ladefehler Einstellungen und Liste | Meldung mit „Erneut versuchen“, danach erholt sich die Seite | | `a settings load that fails ...`, `a list load that fails ...` |
| „Aktualisieren“ | der Hinweis wird entfernt | | `refreshing clears the notice` |

Gegenproben: FM1 (Hinweis verschwindet nach 0,7 Sekunden) rot, FM2 (kein Fokus) rot, FM3 (Fehler als `info`) rot. FM5 (Neuladen bei einer Ablehnung) überlebt: ein Neuladen mit unveränderter Version baut das Formular nicht neu, die Eingabe bleibt also; die Gegenprobe unterscheidet nichts und zählt nicht als Beleg.

## 8. Klären (Codex F7, Kriterium 8)

`POST /notifications/items/{id}/clear`: Recht, Zeilensperre, 404, 409 außer bei `uncertain`, Wiederholung ändert nichts und schreibt kein zweites Audit, Zustand und Grund bleiben, kein Versand. Backend: `anUncertainNotificationIsMarkedAsClearedWithoutSendingAndOnlyThen` (jeder andere Zustand 409, ohne Recht 403, unbekannte Kennung 404, ein Lauf des Auftrags sendet nichts, Audit ohne Adresse, die Datenbank lässt den Vermerk nur bei `uncertain` zu). Oberfläche: nur unsichere, noch nicht geklärte Zeilen bieten die Schaltfläche; Vermerk, 409 mit neuem Laden, 503 mit zweitem Versuch (`clearing an uncertain notification`). Gegenproben: M7 (jeder Zustand klärbar) rot, M12 (ohne Audit) rot, FM4 (Liste nach 409 nicht neu geladen) rot.

## Was lief

- Backend gezielt: `NotificationApiTest` 29, `AfterRestoreCommandTest` 8, `JobExecutorTest` 27, `ModuleStructureTest` 3, `NotificationAddressMigrationTest` 2, `NotificationContractTest` 1, `DatabaseFoundationTest` 4, `IdentityContractTest` 1, `HelpdeskApiTest` 51, `PortalConversationApiTest` 8, `IdentityBusyApiTest` 29, `PermissionContextsProbeTest` 1, `AdministrationRightsApiTest` 10, alle grün (PostgreSQL 16.16 lokal).
- Oberfläche: `npm run verify` (Typen, Einheitstests, Build), `notifications.test.mjs` 21 Tests.
- Gegenproben: 13 Backend Mutationen (M1 bis M13) und 5 Oberflächen Mutationen (FM1 bis FM5) einzeln gegen den jeweils nächsten Test, danach der Quelltext zurückgesetzt und geprüft.
- Nicht gelaufen: die vollständigen Backend, Browser, Lifecycle und Image Läufe (CI), `SlaApiTest` und der Probelauf der Rücksicherung mit Docker.

## Benannte Grenzen und Abweichungen

1. **Roter Test zuerst nur zum Teil.** Mehrere neue Tests übersetzen gegen den alten Stand nicht (neue Typen, neue Konstruktoren). Der Beleg, dass ein Test ohne die Behebung rot wird, ist deshalb die Gegenprobe auf dem fertigen Stand (Mutation), nicht ein Lauf auf main. Das weicht vom Vorgehen „zuerst rot auf main“ ab.
2. **Probelauf der Rücksicherung nicht erweitert.** `tools/restore/drill.py` schaltet Benachrichtigungen nicht ein; die Rücksicherung ist durch `AfterRestoreCommandTest` und `NotificationApiTest` belegt, nicht durch den Docker Lauf. In `docs/BACKUP_RESTORE.md` benannt.
3. **Rechteprüfung beim Ereignis nur oberhalb von 200 Kandidaten.** Darunter entscheidet allein die Prüfung beim Senden (die dann ohnehin gilt); Zeilen für Personen ohne Recht entstehen also und werden `skipped`. Übersprungene Zeilen sind auf 200 je Ereignis begrenzt, der Rest wird im Log gezählt.
4. **Portalprofil.** Eine Portalantwort braucht `ticket.read` und das lesbare Feld `mail`, nicht `helpdesk.reply`: so zeigt die Anwendung die Konversation. Das ist eine Auslegung; Holger kann sie ändern.
5. **Bestandsadressen.** V0079 löscht gespeicherte Kontoadressen, die die gemeinsame Regel verletzen. Sie lassen sich in der Kontenverwaltung neu eintragen.
6. **Nicht Teil** (wie beauftragt): erneutes Senden, Portalbeiträge in „Neue Kundenantworten“ (TASK-197), die übrigen Hinweise beider Berichte, der Beispielabsender der Demodaten, Vorprüfungen in den Verwaltungsendpunkten anderer Module.

## Nach der getrennten Claude Prüfung ([REVIEW_TASK-196_CLAUDE.md](REVIEW_TASK-196_CLAUDE.md))

Empfehlung dort: nachbessern, klein. Alle drei Befunde sind behoben, die Hinweise nach Ermessen bearbeitet.

| Punkt | Behebung | Beleg |
| --- | --- | --- |
| F1 Zuweisungsmail ohne Leseregel `assignee` | `RecipientRights` verlangt für die Zuweisung `ticket.read` mit lesbarem Feld `assignee`, sonst `no_read_right`; der Titel steht nur bei lesbarem `title` | Fälle in `everyKindMailsOnlyPersonsWhomTheApplicationShowsExactlyThatInformation` (alle Regeln, nur `assignee`, nur `title`, nur `ticket.read`, ohne `ticket.read`, Titel fehlt in der Mail); Gegenprobe M14 (Regel entfernt) rot |
| F2 fehlende Tests für Zuständigkeit und Schalter | beide Fälle als Test (Vorlage der Prüfung) | `aChangeOfTheAssigneeOrTheSwitchWhilePreparationWaitsForItsLocksDecidesTheSending` |
| F3 Zusage zu den Arbeitsfäden zu absolut | kleinere Lösung: Zusage auf „ab zwei Arbeitsfäden“ eingeschränkt in README, Vertrag und Javadoc; die gemeinsame Gruppe und der Preis für Mailantworten bei hängender Strecke stehen im README; die Grenze `groupLimit` ist für einen und acht Fäden mit Test belegt | `JobExecutorTest.attemptsOfOneGroupNeverOccupyEveryWorkerThread`; ein echter hängender SMTP Server ist weiter nicht Teil des Nachweises (benannt) |
| H1 Seite | der Ladefehler der Liste ist im Browsertest belegt (`a list load that fails ...`, Antwort per `page.route`); die Reihenfolge der Meldung beim Konflikt und der Sprung des Fokus bleiben als bekannte Eigenschaft | `notifications.test.mjs` |
| H2 `sla.watch` nach Rücksicherung | ein Satz in `docs/BACKUP_RESTORE.md` | Doku |
| H3 Grenze über 200 | als Grenze im README (Sperren in der Transaktion des Aufrufers, Rest nur im Log) | Doku |
| H4 V0079 | Hinweis im README zum Migrationsprotokoll und zu Kontaktadressen über 64 Zeichen | Doku |
| H5 Altzeilen ohne `detail` | im README als Randfall beim Update benannt | Doku |
