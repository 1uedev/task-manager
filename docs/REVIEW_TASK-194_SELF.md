# Eigene Gegenprüfung von TASK-194 vor dem Ergebnis PR

Gegenprüfung im Stil der Codex Berichte gegen den fertigen Stand des Branches `claude/project-thread-ro84n4`: lesend über alle Wege, Reihenfolgen und Randfälle der Abnahmekriterien 1 bis 5, je Ereignisart. Es wurden nur gezielte Tests ausgeführt (siehe „Was lief“); die vollständigen Läufe übernehmen CI und Codex.

## Ergebnis

Keine offenen Befunde im Umfang. Zwei Abweichungen vom Entwurf der Aufgabe stehen unten unter „Abweichungen“ und brauchen Holgers Urteil. Die Gegenprüfung fand beim Lesen drei Lücken, die geschlossen wurden: kein Beleg, dass die beiden echten Wege der Kundenantwort den Eintrag nennen, auf dem der Schlüssel der Mail beruht (Tests an `HelpdeskApiTest` und `PortalConversationApiTest`), kein Test der gehaltenen Sperre der Einstellungen (503 `notifications.busy`) und eine Trennlinie `-- ` in der Mail, die nicht zum Stil der Texte passt (entfernt).

## Alle Stellen, an denen ein Ereignis entsteht

Die Schlüssel sind je Art eindeutig, die Stellen in der Anwendung einzeln und gezählt:

| Art | Stelle im Code | Anzahl | Schlüssel der Zeile |
| --- | --- | --- | --- |
| Zuweisung | `TicketService.create` und `TicketService.update`, die einzigen Stellen mit `insert into ticket` und `update ticket set` (`TicketRepository`) | 2 | `Ticket:Version` |
| Kundenantwort | `TicketOpener.append` (Mail beim Einlesen und aus der Prüfwarteschlange) und `PortalConversation` (Beitrag im Portal), die einzigen Stellen mit `new CustomerAnswered` | 2 | Kennung der Mail beziehungsweise des Beitrags |
| Eskalation | `TicketSla.record` (einzige Stelle mit `insert into sla_escalation`), nur für eine wirklich erreichte, nicht für eine übersprungene Stufe | 1 | Kennung der gespeicherten Stufe |

## K1: Genau eine Mail je Ereignis und Person (Kriterium 1)

| Art | Fall | Ergebnis | Beleg |
| --- | --- | --- | --- |
| Zuweisung | Anlage mit Zuständigem, Änderung der Zuständigkeit | eine Mail an die neue Person | `NotificationApiTest.anAssignmentSendsExactlyOneMailToTheNewAssigneeWithTheRightsOfThatPerson` |
| Zuweisung | dasselbe Ereignis zweimal verarbeitet, Auftrag zweimal ausgeführt | eine Zeile, eine Mail | ebenda |
| Zuweisung | Änderung ohne neue Zuständigkeit | keine Zeile | ebenda |
| Kundenantwort | Mail an bestehendes Ticket und Beitrag im Portal | der Eintrag steht im Ereignis (`entryId` gleich Mail- beziehungsweise Beitragskennung) | `HelpdeskApiTest.anAnswerThatJoinsATicketIsNewUntilSomeoneMarksItAsSeen`, `PortalConversationApiTest` (Beitrag) |
| Kundenantwort | derselbe Eintrag zweimal verarbeitet | eine Zeile, eine Mail | `NotificationApiTest.aCustomerAnswerMailsTheAssigneeOnceAndNeverRepeatsForTheSameEntry` |
| Kundenantwort | zweite Antwort | zweite Zeile, zweite Mail | ebenda |
| Eskalation | die Überwachung läuft mehrfach | eine Mail je Stufe und Person | `NotificationApiTest.anEscalationStageMailsTheReadersOfTheGroupOnceWhateverHowOftenTheWatchRuns` |
| Eskalation | Ausfall der Überwachung, danach mehrere fällige Stufen | nur die höchste | ebenda |
| alle | zwei gleichzeitige Läufe desselben Auftrags | eine Mail | `NotificationApiTest.twoRunsOfTheSameJobAtTheSameTimeSendOneMail` |

## K2: Rechte und Inhalt (Kriterien 2 und 3)

| Fall | Ergebnis | Beleg |
| --- | --- | --- |
| Leserecht am Ticket nach dem Ereignis entzogen | übersprungen `no_read_right`, keine Mail | `theRightsOfTheRecipientDecideAtSendingNotAtTheEvent` |
| Konto nach dem Ereignis deaktiviert | übersprungen `recipient_unavailable` | ebenda |
| Titel ohne Leseregel für `title` | Mail ohne Titel | `theMailNamesTheTitleOnlyForAReaderOfTheTitle...` |
| Text einer Kundenmail oder eines Beitrags | steht nie in der Mail (Text des Tests „Bitte helfen“) | `aCustomerAnswerMailsTheAssignee...` |
| auslösende Person | bekommt nichts | `noMailGoesToTheActor...` |
| Person ohne Adresse, Portalkonto, unbekanntes Konto, deaktiviertes Konto | übersprungen, keine Adresse in der Liste | `theDecisionForAnotherPersonAnswersOnlyForActiveInternalAccountsWithARight`, `theListShowsStateReason...` |
| Zuständigkeit wechselt vor dem Versand | übersprungen `no_longer_assigned` | `anAssignmentThatChangedBeforeTheSendingIsNotSent`, Kundenantwort ebenda |
| Person verlässt die Gruppe vor dem Versand | übersprungen `no_longer_in_group` | Eskalationstest |
| Schalter aus, kein Postfach | keine Zeile, beziehungsweise übersprungen `switched_off`, `no_sender` | `noMailGoesToTheActor...` |

## K3: Fehlschläge und Ausfall (Kriterium 4)

| Fall | Ergebnis | Beleg |
| --- | --- | --- |
| Mailserver nicht erreichbar | wiederholt, dann `failed` | `aMailServerThatIsDownKeepsTheChangeAndRetriesThenFailsForGood` |
| Annahme unklar (Verbindung bricht nach den Daten ab) | `uncertain`, nie erneut gesendet | `aMailWhoseAcceptanceIsUnknownIsUncertainAndNeverSentAgain` |
| Lauf findet `sending` vor | `uncertain` ohne Senden | `anAttemptThatFindsTheNotificationBeingSentDoesNotSend...` |
| Auftrag verwaist | die Überwachung setzt `pending` auf `failed`, `sending` auf `uncertain` | ebenda |
| Ausfall des Mailservers hält Änderung, Einlesen und `sla.watch` nicht auf | folgt aus dem Aufbau: die Zuhörer schreiben nur Zeilen und einen Auftrag und sprechen nie mit SMTP | Lesen des Codes (`NotificationEvents`); kein Test, der den Server während einer Ticketänderung abschaltet |

## K4: Einstellungen und Konto (Kriterium 5)

| Fall | Ergebnis | Beleg |
| --- | --- | --- |
| Recht fehlt | 403 an allen Endpunkten | `theSettingsNeedTheRightAVersionAndAUsableSender`, Browser „ohne Recht“ |
| `If-Match` fehlt, falsch oder unlesbar | 428 beziehungsweise 412 | ebenda |
| Schalter ohne Postfach, Postfach ohne SMTP, unbekannte Sprache, fehlender Schalter | 400 mit benanntem Code | ebenda |
| keine Änderung | Version und Protokoll bleiben | ebenda |
| Sperre der Einstellungen gehalten | 503 `notifications.busy` mit `Retry-After`, nichts gespeichert | `aSettingsLockNotGrantedInTimeAnswersRetryableBusyAndChangesNothing` |
| Mailadresse: Form, Länge, Kleinschreibung, Portalkonto, Löschen | 400 mit Gründen, sonst gespeichert, Protokoll ohne Adresse | `theAddressOfAnAccountIsCleanedKeptByTheAccountAdministrationAndNeverAudited`, Datenbank Check `identity_account_email_internal` |
| Oberfläche | Seite nur mit Recht, Schalter brauchen Postfach, Konflikt lädt neu, Liste mit Seiten, Adresse im Konto ändern und leeren, fehlerhafte Eingabe bleibt stehen | Browser `notifications.test.mjs` (7 Fälle) |

## Abweichungen vom Entwurf der Aufgabe (zur Entscheidung)

1. **Klärung unklarer Zeilen.** Der Umfang nennt „Klärung unklarer Zeilen“ und Kriterium 4 „die Verwaltung kann ihn klären“. Umgesetzt ist: unklare Zeilen stehen mit Zustand und Grund in der Liste und werden nie von selbst erneut gesendet. Eine Aktion „geklärt“ oder „erneut senden“ gibt es nicht. Begründung: Eine Benachrichtigung hat keinen Kundenbezug, und ein erneutes Senden würde das Risiko einer doppelten Mail genau dort einführen, wo die Aufgabe es ausschließen will. Wer das will, bekommt es als eigene kleine Aufgabe.
2. **Beispielabsender in den Demodaten.** Die Demokonten tragen eine synthetische Adresse. Ein Beispielabsender wurde nicht angelegt, weil das Vorführimage keinen SMTP Server hat; ohne ihn bliebe jeder Versuch ein Fehlschlag in der Liste.

## Benannte Grenzen

- Eine Gruppe mit mehr als 200 Mitgliedern wird je Eskalation auf 200 Empfänger begrenzt.
- `recipient_unavailable` unterscheidet nicht, ob die Adresse fehlt, das Konto deaktiviert, ein Portalkonto oder unbekannt ist. Das verrät der Liste nichts über Konten.
- Die Liste zeigt kein Ticket, nur Art, Person, Zustand und Grund.
- Die Mail ist einfacher Text. Die Sprache ist eine Einstellung des Unternehmens, nicht der Person.
- Der Weg `PUT /accounts/{id}/email` folgt dem Weg der Namensänderung und hat keinen eigenen Test einer gehaltenen Sperre.
- Ein Test mit echtem IMAP für beide Wege der Kundenantwort bis zur Mail fehlt; belegt sind die Ereignisse an den beiden Stellen (Tabelle K1) und die Verarbeitung des Ereignisses.

## Was lief

Backend gezielt: `NotificationApiTest` (17), `NotificationContractTest`, `IdentityContractTest`, `PermissionsContractTest`, `ModuleStructureTest`, `DatabaseFoundationTest`, `IdentityApiTest`, `AdministrationRightsApiTest`, `IdentityPermissionsAdapterTest`, `AdminCommandTest`, `SlaApiTest`, `TicketsApiTest`, `HelpdeskApiTest`, `PortalConversationApiTest`, `ScriptedSmtpTest`. Frontend: `npm run verify` (Typen, 187 Tests, Build), Browser `notifications.test.mjs`, `accounts.test.mjs`, `navigation.test.mjs`, `jobs.test.mjs`. Python: `tests.test_demo_tool`.

Nicht gelaufen: die volle Backend und Browser Suite, `lifecycle-check.sh` (Anwendung aus dem Image), `ApplicationLifecycleTest`, die Demo gegen einen laufenden Server. Das übernimmt CI.
