# TASK-162: rote Läufe vor der Behebung

Dieses Dokument enthält die Läufe, die nach TASK-162 Regel 1 vor der Behebung rot sein müssen, mit der vollständigen Ausgabe je Test. Die Zeilen `Picked up JAVA_TOOL_OPTIONS` der Laufumgebung sind entfernt, sonst nichts gekürzt. Die Läufe liefen in einem sauberen Arbeitsbaum auf dem Stand von `main` nach dem Claim (Commit 77fbfbf).

## F3: Beschreibung gebunden an die Parse Instanz derselben Verbindung

Aufruf: `./mvnw -Dtest=DescribeFlowTest test` auf `main` mit der neuen Testklasse `DescribeFlowTest` und der einen Sichtbarkeitsänderung an `JdbcSurfaceTest` (`account` und `Accounted` paketweit sichtbar), sonst unverändertem Code. Die Testklasse baut die Abläufe aus echten Nachrichten des `WireTap`. Ergebnis: 6 Tests, 4 rot (die Klasse hatte zu dem Zeitpunkt sechs Tests). Die beiden grünen Tests sind die Kontrollen (`theFlowThatIsADescribeIsGrantedOnceAndNothingElseInThatConnectionIsNeeded` und `aSimpleQueryDestroysTheUnnamedStatementSoALaterDescribeResolvesToNothing`). Der siebte Test der Klasse (Semikolon im Literal) kam erst danach hinzu und gehört nicht zu diesem Lauf.

```
[ERROR] Tests run: 6, Failures: 4, Errors: 0, Skipped: 0, Time elapsed: 0.679 s <<< FAILURE! -- in taskmanager.assist.DescribeFlowTest
[ERROR] taskmanager.assist.DescribeFlowTest.theUnnamedStatementTheNextParseReplacedIsNotTheOneTheDescribeResolvesTo -- Time elapsed: 0.007 s <<< FAILURE!
org.opentest4j.AssertionFailedError: one describe is granted, to the parse that is still the statement ==> expected: <1> but was: <2>
	at org.junit.jupiter.api.AssertionFailureBuilder.build(AssertionFailureBuilder.java:158)
	at org.junit.jupiter.api.AssertionFailureBuilder.buildAndThrow(AssertionFailureBuilder.java:139)
	at org.junit.jupiter.api.AssertEquals.failNotEqual(AssertEquals.java:201)
	at org.junit.jupiter.api.AssertEquals.assertEquals(AssertEquals.java:152)
	at org.junit.jupiter.api.Assertions.assertEquals(Assertions.java:590)
	at taskmanager.assist.DescribeFlowTest.theUnnamedStatementTheNextParseReplacedIsNotTheOneTheDescribeResolvesTo(DescribeFlowTest.java:114)

[ERROR] taskmanager.assist.DescribeFlowTest.theSameNameAndTextOnAnotherConnectionIsNotTheSameStatement -- Time elapsed: 0.009 s <<< FAILURE!
org.opentest4j.AssertionFailedError: a D of another connection describes nothing of this parse: [Message[type=P, text=select $1::int, $2::text, function=0, target=S_1], Message[type=D, text=select $1::int, $2::text, function=0, target=S:S_1]] ==> expected: <0> but was: <1>
	at org.junit.jupiter.api.AssertionFailureBuilder.build(AssertionFailureBuilder.java:158)
	at org.junit.jupiter.api.AssertionFailureBuilder.buildAndThrow(AssertionFailureBuilder.java:139)
	at org.junit.jupiter.api.AssertEquals.failNotEqual(AssertEquals.java:201)
	at org.junit.jupiter.api.AssertEquals.assertEquals(AssertEquals.java:152)
	at org.junit.jupiter.api.Assertions.assertEquals(Assertions.java:590)
	at taskmanager.assist.DescribeFlowTest.theSameNameAndTextOnAnotherConnectionIsNotTheSameStatement(DescribeFlowTest.java:160)

[ERROR] taskmanager.assist.DescribeFlowTest.aNameClosedAndParsedAgainIsAnotherStatement -- Time elapsed: 0.002 s <<< FAILURE!
org.opentest4j.AssertionFailedError: expected: <1> but was: <2>
	at org.junit.jupiter.api.AssertionFailureBuilder.build(AssertionFailureBuilder.java:158)
	at org.junit.jupiter.api.AssertionFailureBuilder.buildAndThrow(AssertionFailureBuilder.java:139)
	at org.junit.jupiter.api.AssertEquals.failNotEqual(AssertEquals.java:201)
	at org.junit.jupiter.api.AssertEquals.assertEquals(AssertEquals.java:152)
	at org.junit.jupiter.api.AssertEquals.assertEquals(AssertEquals.java:147)
	at org.junit.jupiter.api.Assertions.assertEquals(Assertions.java:558)
	at taskmanager.assist.DescribeFlowTest.aNameClosedAndParsedAgainIsAnotherStatement(DescribeFlowTest.java:127)

[ERROR] taskmanager.assist.DescribeFlowTest.theDriverParsesAndDescribesEachStatementOfATextWithSeveralStatementsOnItsOwn -- Time elapsed: 0.051 s <<< FAILURE!
org.opentest4j.AssertionFailedError: each part is granted as its own describe: [Message[type=P, text=select $1::int, function=0, target=S_1], Message[type=D, text=select $1::int, function=0, target=S:S_1], Message[type=P, text= select $1::text, function=0, target=S_2], Message[type=D, text= select $1::text, function=0, target=S:S_2]] ==> expected: <[]> but was: <[the SQL P select $1::int, the SQL P select $1::text]>
	at org.junit.jupiter.api.AssertionFailureBuilder.build(AssertionFailureBuilder.java:158)
	at org.junit.jupiter.api.AssertionFailureBuilder.buildAndThrow(AssertionFailureBuilder.java:139)
	at org.junit.jupiter.api.AssertEquals.failNotEqual(AssertEquals.java:201)
	at org.junit.jupiter.api.AssertEquals.assertEquals(AssertEquals.java:184)
	at org.junit.jupiter.api.Assertions.assertEquals(Assertions.java:1199)
	at taskmanager.assist.DescribeFlowTest.theDriverParsesAndDescribesEachStatementOfATextWithSeveralStatementsOnItsOwn(DescribeFlowTest.java:182)

[ERROR] Failures:
[ERROR]   DescribeFlowTest.aNameClosedAndParsedAgainIsAnotherStatement:127 expected: <1> but was: <2>
[ERROR]   DescribeFlowTest.theDriverParsesAndDescribesEachStatementOfATextWithSeveralStatementsOnItsOwn:182 each part is granted as its own describe: [Message[type=P, text=select $1::int, function=0, target=S_1], Message[type=D, text=select $1::int, function=0, target=S:S_1], Message[type=P, text= select $1::text, function=0, target=S_2], Message[type=D, text= select $1::text, function=0, target=S:S_2]] ==> expected: <[]> but was: <[the SQL P select $1::int, the SQL P select $1::text]>
[ERROR]   DescribeFlowTest.theSameNameAndTextOnAnotherConnectionIsNotTheSameStatement:160 a D of another connection describes nothing of this parse: [Message[type=P, text=select $1::int, $2::text, function=0, target=S_1], Message[type=D, text=select $1::int, $2::text, function=0, target=S:S_1]] ==> expected: <0> but was: <1>
[ERROR]   DescribeFlowTest.theUnnamedStatementTheNextParseReplacedIsNotTheOneTheDescribeResolvesTo:114 one describe is granted, to the parse that is still the statement ==> expected: <1> but was: <2>
[ERROR] Tests run: 6, Failures: 4, Errors: 0, Skipped: 0
[ERROR] Failed to execute goal org.apache.maven.plugins:maven-surefire-plugin:3.5.6:test (default-test) on project task-manager-backend: There are test failures.
[ERROR]
[ERROR] See target/surefire-reports for the individual test results.
[ERROR] See dump files (if any exist) [date].dump, [date]-jvmRun[N].dump and [date].dumpstream.
[ERROR] -> [Help 1]
[ERROR]
[ERROR] To see the full stack trace of the errors, re-run Maven with the -e switch.
[ERROR] Re-run Maven using the -X switch to enable full debug logging.
[ERROR]
[ERROR] For more information about the errors and possible solutions, please read the following articles:
[ERROR] [Help 1] http://cwiki.apache.org/confluence/display/MAVEN/MojoFailureException
```

Lesart der vier roten Tests: der Zähler von `main` rechnet eine Beschreibung einem Parse an, der längst ersetzt, geschlossen oder von einer anderen Verbindung ist (Fall 1 bis 3 des Befunds), und er erkennt die Teile eines vom Treiber zerlegten Textes nicht (Fall 4, Hinweis zum mehrteiligen Text).

## F1: der alte Drahtnachweis lässt eine ausgelassene Positionsmethode zu

Der Befund F1 sagt, der Nachweis von TASK-161 prüfe nur, ob irgendeine Aufzeichnung besteht, und ordne keinem Weg eine Verweigerung zu. Die Probe: auf `main` wird `isLast` aus der Menge `POSITIONING` in `JdbcSurface` genommen (die Aufzeichnung verweigert `isLast` auf einem alten Cursor dann nicht mehr), und die Klasse `HeldStatementsRejectionOnTheWireTest` von `main` läuft. Erwartung nach dem Befund: sie bleibt grün. Gemessen:

```
-------------------------------------------------------------------------------
Test set: taskmanager.assist.HeldStatementsRejectionOnTheWireTest
-------------------------------------------------------------------------------
Tests run: 6, Failures: 0, Errors: 0, Skipped: 0, Time elapsed: 0.948 s -- in taskmanager.assist.HeldStatementsRejectionOnTheWireTest
```

Dieselbe Änderung am Stand dieser Aufgabe (Gegenprobe `T162-F1-positioning-without-isLast`) macht `HeldStatementsRejectionOnTheWireTest#aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution` rot, weil der neue Test jede Positionsmethode für sich als eigenen Zug prüft (`next`, `isLast` nach der ersten Zeile, `isLast` ohne die erste Zeile). Die Gegenprobe `T162-F1-unheld-any-recording-suffices` stellt die Schwäche von TASK-161 wieder her (jedes Execute gilt als gehalten, sobald irgendeine Aufzeichnung besteht) und wird von `theComparisonOfAnExecuteWithTheRecordingRefusesAForeignStatementAndAcceptsTheNamedRewriteOnly` erkannt. Beide Ergebnisse stehen in der Ergebnisliste der Selbstprüfung.

## F2 und H1 bis H5

F2 ist eine Klasse ungeprüfter Wege. Ein rotes Vorlauf Ergebnis gibt es dafür nicht, weil `main` für diese Wege keine Tests hat; der Nachweis sind die Tabellen der neuen Tests und die Gegenproben `T162-F2-*` der Selbstprüfung. Die Hinweise sind Texte und Zählungen; ihre Belege stehen in der Selbstprüfung.
