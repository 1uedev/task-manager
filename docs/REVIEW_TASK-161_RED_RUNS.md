# Rote Läufe von TASK-161 auf dem vorigen Stand

Die neuen Tests wurden zuerst gegen den Stand ohne die jeweilige Behebung ausgeführt (PostgreSQL 16.15, gezielte Klasse). Gekürzt um die Zeilen der Aufrufkette.

## F1: abgewiesene Ausführung, `HeldStatementsRejectedExecutionTest` auf dem Stand von TASK-160 (main 2d11fe9)

```
-------------------------------------------------------------------------------
Test set: taskmanager.assist.HeldStatementsRejectedExecutionTest
-------------------------------------------------------------------------------
Tests run: 4, Failures: 3, Errors: 0, Skipped: 0, Time elapsed: 0.755 s <<< FAILURE! -- in taskmanager.assist.HeldStatementsRejectedExecutionTest
taskmanager.assist.HeldStatementsRejectedExecutionTest.theCursorOfAPreparedStatementSurvivesTheRejectionOfExecuteQueryWithAText -- Time elapsed: 0.121 s <<< FAILURE!
org.opentest4j.AssertionFailedError: statement.getResultSet after the rejected executeQuery(String): next ==> Expected java.lang.IllegalStateException to be thrown, but nothing was thrown.

taskmanager.assist.HeldStatementsRejectedExecutionTest.theKeysOfAnExecutionBeforeTheRecordingSurviveTheRejectionToo -- Time elapsed: 0.041 s <<< FAILURE!
org.opentest4j.AssertionFailedError: statement.getGeneratedKeys after the rejected executeUpdate(String): next ==> Expected java.lang.IllegalStateException to be thrown, but nothing was thrown.

taskmanager.assist.HeldStatementsRejectedExecutionTest.everyRejectedOverloadOfEveryExecutionMethodLeavesTheOpeningOfTheCursorAsItWas -- Time elapsed: 0.033 s <<< FAILURE!
org.opentest4j.AssertionFailedError: PreparedStatement.execute(String), cursor opened before any recording: getResultSet: next ==> Expected java.lang.IllegalStateException to be thrown, but nothing was thrown.

```

## C1 der getrennten Prüfung: vom Treiber ausgeführter und danach abgewiesener Aufruf, `HeldStatementsRejectionOnTheWireTest` auf der ersten Fassung der Behebung (nur nach Rückkehr ohne Ausnahme übernommen)

```
-------------------------------------------------------------------------------
Test set: taskmanager.assist.HeldStatementsRejectionOnTheWireTest
-------------------------------------------------------------------------------
Tests run: 6, Failures: 2, Errors: 0, Skipped: 0, Time elapsed: 0.968 s <<< FAILURE! -- in taskmanager.assist.HeldStatementsRejectionOnTheWireTest
taskmanager.assist.HeldStatementsRejectionOnTheWireTest.aTextOfTwoStatementsThatTheDriverRunsAndThenRejectsHandsOutTheCursorOfThatExecution -- Time elapsed: 0.061 s <<< FAILURE!
org.opentest4j.AssertionFailedError: Statement, two statements, getResultSet: an Execute no recording holds: [Message[type=E, text=select g from generate_series(1, 4) g, function=0, target=C_1]] ==> expected: <true> but was: <false>

taskmanager.assist.HeldStatementsRejectionOnTheWireTest.thePreparedStatementOfTwoStatementsDoesTheSame -- Time elapsed: 0.028 s <<< FAILURE!
org.opentest4j.AssertionFailedError: PreparedStatement, two statements, getResultSet: an Execute no recording holds: [Message[type=E, text=select g from generate_series(1, 4) g, function=0, target=C_1]] ==> expected: <true> but was: <false>

```

## F3: Beschreibung nur für die benannte Anweisung

Auf dem Stand von TASK-160 scheiterte `JdbcSurfaceTest.aDescribeIsGrantedOnlyForTheStatementItsParseNamesAndOnlyWhenTheDescribeFollowsTheParse` an zwei Stellen: `P(S_2), D(S_1)` mit gleichem Text wurde nicht als Verstoß gezählt, und ein einzelnes `D` mit dem Text `UNKNOWN` neben einem `P` zählte einen statt zwei Verstöße.
