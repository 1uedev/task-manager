package taskmanager.assist;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * TASK-155, F2 (Codex report): the check of the reads proves what it claims. Recordings are built by hand, so each way the report
 * could miss a read has its own case that must fail: a table nobody declared, a second transaction that reads only the
 * authentication tables after the snapshot began, a second snapshot, a decision table read outside the snapshot and a snapshot
 * without the rights.
 */
class ReadsReportTest {
    private static final Set<String> SOURCES = Set.of("ticket");

    private static HeldStatements.Read read(String table, String isolation, String transaction) {
        return new HeldStatements.Read("select * from " + table + " where x = ?", isolation, transaction);
    }

    private static List<HeldStatements.Read> whole() {
        List<HeldStatements.Read> reads = new ArrayList<>();
        reads.add(read("identity_session", "read committed", "1/1"));
        reads.add(read("permissions_revision", "read committed", "2/1"));
        reads.add(read("permissions_revision", "repeatable read", "3/1"));
        reads.add(read("ai_assignment", "repeatable read", "3/1"));
        reads.add(read("ticket", "repeatable read", "3/1"));
        reads.add(read("ai_limit", "read committed", "4/1"));
        reads.add(read("ai_run", "read committed", "4/1"));
        return reads;
    }

    @Test
    void aCompleteRecordingPasses() {
        assertEquals(List.of(), ReadsReport.decided("whole", whole(), SOURCES, true));
    }

    @Test
    void aTableNobodyDeclaredFailsEvenInsideTheSnapshot() {
        List<HeldStatements.Read> reads = whole();
        reads.add(3, read("wiki_page", "repeatable read", "3/1"));
        String failure = String.join("|", ReadsReport.decided("undeclared", reads, SOURCES, true));
        assertTrue(failure.contains("wiki_page"), failure);
    }

    @Test
    void aLateTransactionThatReadsOnlyTheAuthenticationTablesFails() {
        List<HeldStatements.Read> reads = whole();
        reads.add(read("identity_account", "read committed", "5/1"));
        List<String> failures = ReadsReport.decided("late", reads, SOURCES, true);
        assertEquals(1, failures.size(), failures.toString());
        assertTrue(failures.getFirst().contains("after the snapshot"), failures.getFirst());
    }

    @Test
    void aSecondSnapshotFails() {
        List<HeldStatements.Read> reads = whole();
        reads.add(read("ticket", "repeatable read", "6/1"));
        List<String> failures = ReadsReport.decided("second", reads, SOURCES, true);
        assertEquals(1, failures.size(), failures.toString());
        assertTrue(failures.getFirst().contains("2 snapshots, not one"), failures.getFirst());
    }

    @Test
    void aDecisionTableReadOutsideTheSnapshotFails() {
        List<HeldStatements.Read> reads = whole();
        reads.add(read("ticket", "read committed", "7/1"));
        assertTrue(!ReadsReport.decided("outside", reads, SOURCES, true).isEmpty());
    }

    @Test
    void aSnapshotWithoutTheRightsFails() {
        List<HeldStatements.Read> reads = new ArrayList<>(whole());
        reads.remove(2);
        assertTrue(ReadsReport.decided("norights", reads, SOURCES, true).toString().contains("rights are not read"));
    }

    @Test
    void aWriteInsideTheSnapshotFailsButASetLocalAndALockingReadDoNot() {
        List<HeldStatements.Read> reads = whole();
        reads.add(3, new HeldStatements.Read("set local lock_timeout = 1000", "repeatable read", "3/1"));
        reads.add(3, new HeldStatements.Read("select * from permissions_revision for share", "repeatable read", "3/1"));
        assertEquals(List.of(), ReadsReport.decided("allowed", reads, SOURCES, true));
        for (String statement : List.of("insert into ai_run (id) values (?)", "update ai_run set state = ?", "delete from ai_run",
                "  UPDATE ai_run set x = 1", "call something()")) {
            List<HeldStatements.Read> written = whole();
            written.add(3, new HeldStatements.Read(statement, "repeatable read", "3/1"));
            List<String> failures = ReadsReport.decided("write", written, SOURCES, true);
            assertEquals(1, failures.size(), statement + " " + failures);
            assertTrue(failures.getFirst().contains("a snapshot writes"), failures.getFirst());
        }
    }
}
