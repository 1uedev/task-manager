"""TASK-168 (DEC-198): the success rule and the load model of the T15 measurement after the reviews of TASK-134.

Each test names the finding it closes. They run against the pure functions of tools/demo/demo.py; the run against a
running installation is the workflow "Reference measurement"."""

from pathlib import Path
from types import SimpleNamespace
import datetime
import random
import sys
import time
import unittest
from unittest import mock

ROOT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(ROOT / "tools" / "demo"))
import demo  # noqa: E402

NAN = float("nan")
UTC = datetime.timezone.utc


def samples_of(kind, outcomes, ms=10.0, session="s1"):
    return [demo.Sample(kind, ms if outcome in ("ok", "rejected") else NAN, outcome, None, session) for outcome in outcomes]


class OutcomeTests(unittest.TestCase):
    """F2 of the Codex review: a wrong right is no expected refusal."""

    def test_only_the_conflict_statuses_of_the_changing_classes_are_rejections(self):
        """The tool always sends If-Match: a 428 (precondition missing) is a fault of the tool, no conflict of the business (H2)."""
        for kind in ("Ticketänderung Speichern", "Ticketänderung", "Wiki bearbeiten"):
            self.assertEqual(demo.outcome_of(kind, 428), "error")
            for status in (409, 412):
                with self.subTest(kind=kind, status=status):
                    self.assertEqual(demo.outcome_of(kind, status), "rejected")

    def test_every_other_status_of_every_class_is_an_error(self):
        kinds = list(demo.T15_MIX) + list(demo.PORTAL_MIX) + ["Ticketänderung Speichern", "Mailverarbeitung"]
        for kind in kinds:
            for status in (400, 401, 403, 404, 500, 502, 503):
                with self.subTest(kind=kind, status=status):
                    self.assertEqual(demo.outcome_of(kind, status), "error")
        for kind in kinds:
            if kind in ("Ticketänderung", "Ticketänderung Speichern", "Wiki bearbeiten"):
                continue
            for status in (409, 412, 428):
                with self.subTest(kind=kind, status=status):
                    self.assertEqual(demo.outcome_of(kind, status), "error", "no conflict is expected from a reading class")

    def test_success_statuses_are_ok(self):
        for status in (200, 201, 204):
            self.assertEqual(demo.outcome_of("Ticketliste", status), "ok")


class ViewTests(unittest.TestCase):
    """F2: an empty answer of a view that must show something is no valid value."""

    def test_empty_lists_and_missing_objects_are_empty_views(self):
        self.assertEqual(demo.classify_view("Ticketliste", [{"number": 1}]), "ok")
        for body in ([], None, {}, "text"):
            with self.subTest(body=body):
                self.assertEqual(demo.classify_view("Ticketliste", body), "empty")
                self.assertEqual(demo.classify_view("Portal Liste", body), "empty")
        self.assertEqual(demo.classify_view("Ticketdetail", {"number": 7}, expected=7), "ok")
        self.assertEqual(demo.classify_view("Ticketdetail", {"number": 8}, expected=7), "empty")
        self.assertEqual(demo.classify_view("Ticketdetail", {}, expected=7), "empty")
        self.assertEqual(demo.classify_view("Wikiseite lesen", {}), "empty")

    def test_a_portal_detail_is_the_request_with_its_conversation(self):
        """A request without an entry has an empty conversation, which is a valid answer; the request itself must be the asked one."""
        self.assertEqual(demo.classify_portal_detail({"number": 7}, [], expected=7), "ok")
        self.assertEqual(demo.classify_portal_detail({"number": 7}, [{"id": "a"}], expected=7), "ok")
        for detail, conversation in (({}, []), (None, []), ({"number": 8}, []), ({"number": 7}, None), ({"number": 7}, {}), ({"number": 7}, "x")):
            with self.subTest(detail=detail, conversation=conversation):
                self.assertEqual(demo.classify_portal_detail(detail, conversation, expected=7), "empty")

    def test_searches_that_must_find_something_need_a_hit(self):
        for kind in demo.MUST_FIND - demo.IDENTITY:
            with self.subTest(kind=kind):
                self.assertEqual(demo.classify_view(kind, {"total": 0}, hits=0), "empty")
                self.assertEqual(demo.classify_view(kind, {"total": 3}, hits=3), "ok")
                self.assertEqual(demo.classify_view(kind, None, hits=None), "empty")

    # TASK-169, H7: a search for a key is valid only when the hit is the object that was asked for.
    def test_a_search_for_a_key_needs_the_sought_object_not_any_hit(self):
        ticket = {"total": 2, "items": [{"key": "PLAT-7"}, {"key": "PLAT-70"}]}
        self.assertEqual(demo.classify_view("Suche Kennung", ticket, hits=2, wanted="PLAT-7"), "ok")
        self.assertEqual(demo.classify_view("Suche Kennung", ticket, hits=2, wanted="PLAT-1"), "empty")
        self.assertEqual(demo.classify_view("Suche Kennung", {"total": 1, "items": [{"key": "PLAT-70"}]}, hits=1, wanted="PLAT-7"), "empty")
        requirement = {"total": 1, "items": [{"projectKey": "PLAT", "key": "ANF-3"}]}
        self.assertEqual(demo.classify_view("Anforderung Kennung", requirement, hits=1, wanted="PLAT ANF-3"), "ok")
        self.assertEqual(demo.classify_view("Anforderung Kennung", requirement, hits=1, wanted="PLAT ANF-30"), "empty")
        self.assertEqual(demo.classify_view("Anforderung Kennung", requirement, hits=1, wanted="HELP ANF-3"), "empty")
        self.assertEqual(demo.classify_view("Schnellsuche mit Kennung", {"direct": {"key": "PLAT-7"}}, hits=1, wanted="PLAT-7"), "ok")
        self.assertEqual(demo.classify_view("Schnellsuche mit Kennung", {"direct": {"key": "PLAT-8"}}, hits=1, wanted="PLAT-7"), "empty")
        self.assertEqual(demo.classify_view("Schnellsuche mit Kennung", {"direct": None}, hits=0, wanted="PLAT-7"), "empty")

    def test_the_identity_classes_are_exactly_the_searches_for_a_key_and_each_needs_what_it_asked_for(self):
        self.assertEqual(demo.IDENTITY, frozenset({"Suche Kennung", "Anforderung Kennung", "Schnellsuche mit Kennung"}))
        self.assertLessEqual(demo.IDENTITY, demo.MUST_FIND)
        for kind in demo.IDENTITY:
            with self.subTest(kind=kind):
                # A class that forgets to say what was asked for must not pass unchecked.
                with self.assertRaises(ValueError):
                    demo.classify_view(kind, {"total": 3, "items": [{"key": "PLAT-7"}]}, hits=3)
                for malformed in (None, [], "x", {"items": "x"}, {"items": [None, 3, "x"]}, {"direct": "x"}, {"direct": {}}):
                    self.assertEqual(demo.classify_view(kind, malformed, hits=1, wanted="PLAT-7"), "empty", malformed)

    # TASK-169, H7: the activity of the portal and the tag suggestion are views of their own.
    def test_the_portal_activity_is_a_list_of_rows_and_is_not_empty_once_the_person_answered(self):
        row = {"number": 1, "unread": False, "lastActivityAt": None}
        self.assertEqual(demo.classify_view("Portal Aktivität", [row], expected=1), "ok")
        self.assertEqual(demo.classify_view("Portal Aktivität", [], expected=1), "empty")
        self.assertEqual(demo.classify_view("Portal Aktivität", [], expected=0), "ok", "before any entry exists the list is empty and valid")
        self.assertEqual(demo.classify_view("Portal Aktivität", [], expected=None), "ok")
        for body in (None, {}, "x", {"number": 1, "unread": False}, [{}], [{"number": 1}], [{"number": "1", "unread": False}], [{"number": 1, "unread": "no"}], [row, None]):
            with self.subTest(body=body):
                self.assertEqual(demo.classify_view("Portal Aktivität", body, expected=0), "empty")

    def test_the_tag_suggestion_must_suggest_a_tag(self):
        self.assertEqual(demo.classify_view("Tagvorschlag", [{"name": "bereich 0001"}]), "ok")
        for body in ([], None, {}, "x", [{}], [{"name": ""}], [{"name": 3}], [None]):
            with self.subTest(body=body):
                self.assertEqual(demo.classify_view("Tagvorschlag", body), "empty")

    def test_every_typed_query_of_the_tag_suggestion_finds_a_tag_of_the_reference_stock(self):
        # The stock names its company tags "bereich 0001" and so on; a query that cannot match would be an empty view every time.
        for query in demo.TAG_QUERIES:
            self.assertTrue(any(f"bereich {number:04d}".startswith(query) or query in f"bereich {number:04d}" for number in range(1, 101)), query)

    def test_the_class_without_hits_must_have_none(self):
        self.assertEqual(demo.classify_view("Suche ohne Treffer", {"total": 0}, hits=0), "ok")
        self.assertEqual(demo.classify_view("Suche ohne Treffer", {"total": 2}, hits=2), "error")

    def test_free_searches_may_find_nothing(self):
        for kind in ("Suche ein Wort", "Suche zwei Wörter", "Komplexe Suche selektiv", "Wiki ein Wort", "Anforderung ein Wort"):
            with self.subTest(kind=kind):
                self.assertEqual(demo.classify_view(kind, {"total": 0}, hits=0), "ok")

    def test_every_class_that_must_find_is_a_class_of_the_profile(self):
        for kind in demo.MUST_FIND | demo.MUST_NOT_FIND:
            self.assertIn(kind, demo.T15_MIX)


class ClassListTests(unittest.TestCase):
    """TASK-169, H1: the classes a run must measure are a fixed list written in the test, not the list the tool builds itself.
    A class that is deleted from the tool (and with it from its targets) must fail here, not pass by comparing a list with itself."""

    TICKETS = ["Ticketliste", "Ticketdetail", "Ticketänderung Speichern", "Ticketänderung gesamt"]
    SEARCHES = ["Suche Kennung", "Suche ein Wort", "Suche zwei Wörter", "Suche häufiger Begriff", "Suche kurzer Präfix", "Suche ohne Treffer",
                "Suche mit Filtern", "Komplexe Suche mit Treffern", "Komplexe Suche selektiv", "Tagvorschlag", "Wikiseite lesen",
                "Wiki ein Wort", "Wiki Entwürfe", "Anforderung ein Wort", "Anforderung Kennung", "Anforderung mit Filtern", "Übersicht Alle",
                "Schnellsuche mit Kennung"]
    T15_ONLY = ["Zeitbuchung", "Wiki bearbeiten", "Portal Liste", "Portal Detail", "Portal Aktivität", "Portal Antwort", "Mailverarbeitung",
                "SLA Eskalation"]

    def test_the_classes_with_a_target_are_exactly_these(self):
        self.assertEqual(sorted(demo.TARGETS_MS), sorted(self.TICKETS + self.SEARCHES))
        self.assertEqual(sorted(demo.TARGETS_T15), sorted(self.T15_ONLY))

    def test_the_classes_of_the_mixes_are_exactly_these(self):
        self.assertEqual(sorted(demo.MIX), sorted(set(self.TICKETS + self.SEARCHES) - {"Ticketänderung Speichern", "Ticketänderung gesamt"} | {"Ticketänderung"}))
        self.assertEqual(sorted(demo.PORTAL_MIX), ["Portal Aktivität", "Portal Antwort", "Portal Detail", "Portal Liste"])
        self.assertEqual(sorted(demo.T15_EXTRA_MIX), ["Wiki bearbeiten", "Zeitbuchung"])

    def test_every_class_with_a_view_check_is_a_class_of_the_profile(self):
        for kind in demo.MUST_FIND | demo.MUST_NOT_FIND | demo.IDENTITY | {"Portal Aktivität", "Tagvorschlag"}:
            self.assertTrue(kind in demo.TARGETS_MS or kind in demo.TARGETS_T15, kind)


class SummaryRuleTests(unittest.TestCase):
    """F2: one fast value does not meet a target."""

    def rules(self, **changes):
        return demo.Rules(**changes)

    def row(self, kind, outcomes, ms=10.0, rules=None, targets=None, expected=None):
        rows = demo.summarize(samples_of(kind, outcomes, ms), targets or {kind: 500}, rules or self.rules(), expected)
        return rows[0]

    def test_one_valid_value_with_one_error_and_four_rejections_is_no_met_target(self):
        # The counter probe of the review, exactly: it gave met = true.
        row = self.row("Ticketänderung", ["ok", "error"] + ["rejected"] * 4)
        self.assertFalse(row["met"])
        self.assertEqual(row["status"], "failed")

    def test_too_few_valid_values_are_insufficient(self):
        row = self.row("Ticketliste", ["ok", "ok"], rules=self.rules(min_values=5))
        self.assertEqual(row["status"], "insufficient")
        self.assertFalse(row["met"])
        self.assertEqual(row["min_values"], 5)

    def test_the_minimum_follows_the_expected_count(self):
        rules = self.rules(min_values=3, min_share=0.3)
        row = self.row("Ticketliste", ["ok"] * 20, rules=rules, expected={"Ticketliste": 100.0})
        self.assertEqual(row["min_values"], 30)
        self.assertEqual(row["status"], "insufficient")
        row = self.row("Ticketliste", ["ok"] * 30, rules=rules, expected={"Ticketliste": 100.0})
        self.assertEqual(row["status"], "met")
        row = self.row("Ticketliste", ["ok"] * 3, rules=rules, expected={"Ticketliste": 2.0})
        self.assertEqual(row["min_values"], 3, "the floor holds for a class that is rare by plan")

    def test_empty_views_are_errors_and_counted_apart(self):
        row = self.row("Ticketliste", ["ok"] * 50 + ["empty"] * 10)
        self.assertEqual(row["empty"], 10)
        self.assertEqual(row["status"], "failed")
        self.assertFalse(row["met"])

    def test_a_class_with_many_errors_fails_even_when_the_rest_is_fast(self):
        row = self.row("Ticketliste", ["ok"] * 90 + ["error"] * 10)
        self.assertEqual(row["status"], "failed")

    def test_a_few_errors_are_left_to_the_global_rate(self):
        row = self.row("Ticketliste", ["ok"] * 99 + ["error"])
        self.assertEqual(row["status"], "met")
        self.assertEqual(row["errors"], 1)

    def test_too_many_rejections_fail_the_class(self):
        row = self.row("Ticketänderung", ["ok"] * 80 + ["rejected"] * 20)
        self.assertEqual(row["status"], "failed")
        row = self.row("Ticketänderung", ["ok"] * 95 + ["rejected"] * 5)
        self.assertEqual(row["status"], "met")
        self.assertEqual(row["rejected"], 5)

    def test_a_slow_class_misses_its_target(self):
        row = self.row("Ticketliste", ["ok"] * 100, ms=900.0)
        self.assertEqual(row["status"], "target_missed")
        self.assertFalse(row["met"])

    def test_a_class_without_values_is_no_values_not_met(self):
        row = self.row("Ticketliste", [])
        self.assertEqual(row["status"], "no_values")
        self.assertFalse(row["met"])

    def test_a_class_the_plan_hardly_expects_may_have_no_values_only_when_the_profile_says_so(self):
        """A short run (the smoke profile) expects a rare class less than once; the full run never loosens this (default 0)."""
        default = self.row("Wiki bearbeiten", [], expected={"Wiki bearbeiten": 0.4})
        self.assertEqual(default["status"], "no_values", "the defaults of the full run judge a class without values")
        loose = self.rules(no_values_below=2.0)
        self.assertEqual(self.row("Wiki bearbeiten", [], rules=loose, expected={"Wiki bearbeiten": 0.4})["status"], "not_expected")
        self.assertEqual(self.row("Wiki bearbeiten", [], rules=loose, expected={"Wiki bearbeiten": 2.0})["status"], "no_values")
        self.assertEqual(self.row("Wiki bearbeiten", [], rules=loose, expected={})["status"], "no_values")
        row = self.row("Wiki bearbeiten", ["error"] * 3, rules=loose, expected={"Wiki bearbeiten": 0.4})
        self.assertEqual(row["status"], "failed", "an error is never excused by the expectation")
        self.assertFalse(self.row("Wiki bearbeiten", [], rules=loose, expected={"Wiki bearbeiten": 0.4})["met"])

    def test_a_class_that_is_not_expected_is_no_problem_and_is_shown_as_such(self):
        rows = demo.summarize([], {"Wiki bearbeiten": 500}, self.rules(no_values_below=2.0), {"Wiki bearbeiten": 0.4})
        self.assertEqual(demo.problems_of(rows), [])
        self.assertEqual(demo.STATUS_TEXT["not_expected"], "in diesem Lauf nicht erwartet")

    def test_the_derived_class_is_not_judged(self):
        row = self.row("Ticketänderung gesamt", ["ok"] * 10, targets={"Ticketänderung gesamt": None})
        self.assertIsNone(row["met"])
        self.assertEqual(row["status"], "no_target")

    def test_a_met_class_says_so(self):
        row = self.row("Ticketliste", ["ok"] * 100)
        self.assertTrue(row["met"])
        self.assertEqual(row["status"], "met")
        self.assertEqual(row["valid"], 100)

    def test_the_global_rate_counts_actions_only_and_names_refusals_apart(self):
        rows = demo.summarize(
            samples_of("Ticketliste", ["ok"] * 98 + ["error"] * 2) + samples_of("Ticketänderung Speichern", ["ok"] * 8 + ["rejected"] * 2)
            + samples_of("Ticketänderung gesamt", ["ok"] * 8 + ["rejected"] * 2) + samples_of("Mailverarbeitung", ["error"] * 5 + ["ok"] * 5),
            {"Ticketliste": 500, "Ticketänderung Speichern": 1000, "Ticketänderung gesamt": None, "Mailverarbeitung": 60000}, self.rules())
        rates = demo.global_rates(rows)
        self.assertEqual(rates["actions"], 110)
        self.assertEqual(rates["technical"], 2)
        self.assertEqual(rates["rejected"], 2)
        self.assertAlmostEqual(rates["error_rate"], 2 / 110, places=5)
        self.assertAlmostEqual(rates["rejected_rate"], 2 / 110, places=5)

    def test_every_class_of_the_profile_gets_a_row_with_a_status(self):
        rows = demo.summarize([], demo.TARGETS_MS | demo.TARGETS_T15, self.rules())
        self.assertTrue(rows and all("status" in row for row in rows))


class ProblemTests(unittest.TestCase):
    """F2: target violations and failures are visible in the result, not only in the table."""

    def met_rows(self):
        samples = samples_of("Ticketliste", ["ok"] * 50)
        return demo.summarize(samples, {"Ticketliste": 500}, demo.Rules())

    def test_a_clean_run_has_no_problem(self):
        self.assertEqual(demo.problems_of(self.met_rows()), [])

    def test_a_missed_target_a_gap_and_a_failed_thread_are_problems(self):
        slow = demo.summarize(samples_of("Ticketliste", ["ok"] * 50, ms=900.0), {"Ticketliste": 500}, demo.Rules())
        self.assertTrue(any("Ticketliste" in p for p in demo.problems_of(slow)))
        self.assertTrue(any("thread" in p for p in demo.problems_of(self.met_rows(), failures=[("user 3", "KeyError: 'x'")])))
        self.assertTrue(any("ref001" in p for p in demo.problems_of(self.met_rows(), gaps=[("ref001", "Ticketdetail", 20.0)])))

    def test_the_global_error_rate_above_the_limit_is_a_problem(self):
        rows = demo.summarize(samples_of("Ticketliste", ["ok"] * 98 + ["error"] * 2), {"Ticketliste": 500}, demo.Rules())
        self.assertTrue(any("Fehlerquote" in p or "error rate" in p for p in demo.problems_of(rows, rates=demo.global_rates(rows))))

    def test_mix_deviation_mail_and_sla_problems_are_listed(self):
        problems = demo.problems_of(self.met_rows(), mix_deviations=[("Lesen", 55.1, 45.0)],
                                    mail={"problems": ["2 SMTP errors"]}, sla={"problems": ["3 planned stages missing"]})
        text = " ".join(problems)
        self.assertIn("Lesen", text)
        self.assertIn("SMTP", text)
        self.assertIn("planned stages", text)


class GuardTests(unittest.TestCase):
    """F2: an unexpected end of a thread is a failure of the measurement."""

    def test_a_raising_thread_body_is_recorded(self):
        failures = []
        demo.run_guarded("user 3", lambda: 1 / 0, failures)
        self.assertEqual(len(failures), 1)
        self.assertEqual(failures[0][0], "user 3")
        self.assertIn("ZeroDivisionError", failures[0][1])

    def test_a_quiet_body_records_nothing(self):
        failures = []
        demo.run_guarded("user 3", lambda: None, failures)
        self.assertEqual(failures, [])


class CategoryTests(unittest.TestCase):
    """F1: the five shares of OPERATIONS.md, all classes assigned."""

    def test_every_class_of_both_mixes_has_a_category(self):
        for kind in list(demo.T15_MIX) + list(demo.PORTAL_MIX):
            self.assertIn(demo.category_of(kind), demo.CATEGORY_TARGETS, kind)

    def test_the_targets_are_those_of_the_operations_document(self):
        self.assertEqual(demo.CATEGORY_TARGETS, {"read": 45.0, "search": 25.0, "change": 15.0, "time": 10.0, "wiki": 5.0})

    def test_assignment_of_the_named_classes(self):
        expected = {"Ticketliste": "read", "Ticketdetail": "read", "Wikiseite lesen": "read", "Portal Liste": "read",
                    "Portal Detail": "read", "Portal Aktivität": "read", "Suche ein Wort": "search", "Tagvorschlag": "search",
                    "Übersicht Alle": "search", "Schnellsuche mit Kennung": "search", "Anforderung Kennung": "search",
                    "Ticketänderung": "change", "Portal Antwort": "change", "Zeitbuchung": "time", "Wiki bearbeiten": "wiki"}
        for kind, category in expected.items():
            self.assertEqual(demo.category_of(kind), category, kind)


def population(internal=12, no_edit=4, no_wiki_edit=8, no_time=3):
    """Eligible classes of internal sessions: the third without write rights, most without wiki rights, a few without time."""
    sessions = []
    for index in range(internal):
        eligible = set(demo.T15_MIX)
        if index < no_edit:
            eligible.discard("Ticketänderung")
        if index < no_wiki_edit:
            eligible.discard("Wiki bearbeiten")
        if index >= internal - no_time:
            eligible.discard("Zeitbuchung")
        sessions.append(eligible)
    return sessions


class MixTests(unittest.TestCase):
    """F1: the achieved mix hits the shares of the profile, portal sessions included."""

    def test_internal_targets_leave_the_portal_share_to_the_portal_sessions(self):
        targets = demo.internal_targets(demo.CATEGORY_TARGETS, internal=12, portal=3)
        self.assertAlmostEqual(sum(targets.values()), 100.0, places=6)
        total = {c: (targets[c] * 12 + demo.portal_shares()[c] * 3) / 15 for c in demo.CATEGORY_TARGETS}
        for category, share in demo.CATEGORY_TARGETS.items():
            self.assertAlmostEqual(total[category], share, places=6)

    def test_fitted_weights_reach_the_targets_for_the_review_population(self):
        eligible = population()
        targets = demo.internal_targets(demo.CATEGORY_TARGETS, internal=12, portal=3)
        weights, achieved = demo.fit_weights(demo.T15_MIX, eligible, targets)
        self.assertEqual(len(weights), 12)
        for category, share in targets.items():
            self.assertAlmostEqual(achieved[category], share, delta=0.2, msg=category)
        for session, own in zip(eligible, weights):
            for kind, weight in own.items():
                if kind not in session:
                    self.assertEqual(weight, 0.0, kind)

    def test_the_classes_of_one_category_keep_their_proportions(self):
        eligible = population(no_edit=0, no_wiki_edit=0, no_time=0)
        weights, _ = demo.fit_weights(demo.T15_MIX, eligible, demo.internal_targets(demo.CATEGORY_TARGETS, 12, 3))
        searches = [k for k in demo.T15_MIX if demo.category_of(k) == "search"]
        ratio = weights[0]["Suche ein Wort"] / demo.T15_MIX["Suche ein Wort"]
        for kind in searches:
            self.assertAlmostEqual(weights[0][kind] / demo.T15_MIX[kind], ratio, places=6)

    def test_simulated_actions_land_within_the_tolerance_in_every_population(self):
        rng = random.Random(168)
        for name, eligible in (("review", population()), ("all rights", population(12, 0, 0, 0)), ("few writers", population(12, 9, 10, 6)),
                               ("nobody books", population(12, 4, 8, 12))):
            if name == "nobody books":
                continue  # infeasible by design, tested below
            with self.subTest(population=name):
                targets = demo.internal_targets(demo.CATEGORY_TARGETS, internal=len(eligible), portal=3)
                weights, _ = demo.fit_weights(demo.T15_MIX, eligible, targets)
                samples = []
                for index, own in enumerate(weights):
                    kinds = list(own)
                    for _ in range(450):
                        kind = rng.choices(kinds, [own[k] for k in kinds])[0]
                        samples.append(demo.Sample(kind if kind != "Ticketänderung" else "Ticketänderung Speichern", 5.0, "ok", None, f"ref{index}"))
                portal = list(demo.PORTAL_MIX)
                for index in range(3):
                    for _ in range(450):
                        samples.append(demo.Sample(rng.choices(portal, [demo.PORTAL_MIX[k] for k in portal])[0], 5.0, "ok", None, f"portal{index}"))
                mix = demo.mix_of(samples)
                self.assertEqual(demo.mix_deviations(mix, tolerance=0.2), [], mix)

    def test_a_category_nobody_can_do_is_reported_not_hidden(self):
        eligible = population(12, 4, 8, 12)
        targets = demo.internal_targets(demo.CATEGORY_TARGETS, internal=12, portal=3)
        weights, achieved = demo.fit_weights(demo.T15_MIX, eligible, targets)
        self.assertEqual(achieved["time"], 0.0)
        self.assertTrue(all(own["Zeitbuchung"] == 0.0 for own in weights))

    def test_the_review_numbers_are_a_deviation(self):
        # Codex F1: 55.1 / 24.4 / 10.4 / 7.6 / 2.5 percent against 45 / 25 / 15 / 10 / 5.
        mix = {"counts": {}, "shares": {"read": 55.1, "search": 24.4, "change": 10.4, "time": 7.6, "wiki": 2.5}, "actions": 5444}
        found = demo.mix_deviations(mix, tolerance=0.2)
        self.assertEqual(sorted(name for name, *_ in found), ["change", "read", "time", "wiki"])

    def test_mix_counts_each_action_once_and_includes_refusals(self):
        samples = [demo.Sample("Ticketänderung Speichern", 5.0, "ok"), demo.Sample("Ticketänderung gesamt", 9.0, "ok"),
                   demo.Sample("Ticketliste", 5.0, "ok"), demo.Sample("Ticketliste", NAN, "error"),
                   demo.Sample("Portal Antwort", 5.0, "rejected"), demo.Sample("Mailverarbeitung", 5.0, "ok"),
                   demo.Sample("SLA Eskalation", 5.0, "ok")]
        mix = demo.mix_of(samples)
        self.assertEqual(mix["actions"], 4)
        self.assertEqual(mix["counts"]["read"], 2)
        self.assertEqual(mix["counts"]["change"], 2)

    def test_internal_and_portal_sessions_are_shown_apart(self):
        samples = [demo.Sample("Ticketliste", 5.0, "ok", None, "ref001"), demo.Sample("Portal Liste", 5.0, "ok", None, "portal001")]
        mix = demo.mix_of(samples)
        self.assertEqual(mix["internal"]["actions"], 1)
        self.assertEqual(mix["portal"]["actions"], 1)


class CoverageTests(unittest.TestCase):
    """F2: a minimum of valid values per class and session."""

    def test_a_session_without_any_valid_value_of_a_class_it_should_do_often_is_a_gap(self):
        plan = {"ref001": {"Ticketdetail": 40.0, "Zeitbuchung": 5.0}, "ref002": {"Ticketdetail": 40.0}}
        samples = samples_of("Ticketdetail", ["error"] * 40, session="ref001") + samples_of("Ticketdetail", ["ok"] * 40, session="ref002")
        gaps = demo.coverage_gaps(samples, plan, minimum_expected=12.0)
        self.assertEqual(gaps, [("ref001", "Ticketdetail", 40.0)])

    def test_rare_classes_are_not_required_of_every_session(self):
        plan = {"ref001": {"Wiki Entwürfe": 1.0}}
        self.assertEqual(demo.coverage_gaps([], plan, minimum_expected=12.0), [])

    def test_rejections_do_not_cover_a_class(self):
        plan = {"ref001": {"Ticketänderung": 30.0}}
        samples = samples_of("Ticketänderung Speichern", ["rejected"] * 30, session="ref001")
        self.assertEqual(demo.coverage_gaps(samples, plan, minimum_expected=12.0), [("ref001", "Ticketänderung", 30.0)])

    def test_the_plan_follows_the_weights_and_the_run_length(self):
        plan = demo.session_plan({"a": {"Ticketliste": 3.0, "Ticketdetail": 1.0, "Zeitbuchung": 0.0}}, duration=1800, think=5.0)
        self.assertAlmostEqual(plan["a"]["Ticketliste"], 360 * 0.75 * 0.8, places=3)
        self.assertNotIn("Zeitbuchung", plan["a"])


class SlaTests(unittest.TestCase):
    """F1: stages that fall due inside the measuring window, kept, counted, with a class of their own."""

    def test_the_two_stages_of_a_budget_must_lie_a_watch_cycle_apart(self):
        """sla.watch runs once a minute and after an outage stores only the highest due stage; stages less than 72 seconds apart
        (a budget under 6 minutes at 80 and 100 percent) can fall into one run, and then the lower one is never stored."""
        for minutes in (0, 1, 2, 5, -3):
            with self.subTest(minutes=minutes):
                self.assertIsNotNone(demo.sla_budget_problem(minutes))
        for minutes in (6, 7, 8, 9, 11, 13):
            with self.subTest(minutes=minutes):
                self.assertIsNone(demo.sla_budget_problem(minutes))

    def test_a_budget_whose_stages_lie_whole_watch_cycles_apart_counts_each_probe_once(self):
        """Review F3: at 10 minutes the stages lie 120 seconds apart, two cycles of the watch: both are stored in the same phase
        with the same delay (the full run showed 20, 20 and 11, 12 and 48, 47 seconds), so 20 values are 10 observations."""
        for minutes in (10, 15, 20, 480):
            with self.subTest(minutes=minutes):
                problem = demo.sla_budget_problem(minutes)
                self.assertIsNotNone(problem)
                self.assertIn("same delay", problem)
        self.assertIsNone(demo.sla_budget_problem(7), "84 seconds apart: different phases")

    def test_a_budget_that_passes_the_rule_still_gives_one_observation_per_probe_and_the_text_says_so(self):
        """TASK-169, F3: the rule only keeps the two delays of a probe from being equal. The second follows from the first (the
        watch runs on a fixed grid, the stage lies 84 seconds later: delay2 = (delay1 - 24) mod 60), so a probe is one observation
        whatever the budget, and the message must not promise otherwise."""
        grid = 60.0
        for first in (0.0, 5.0, 24.0, 30.0, 59.5):
            due1 = 1000.0 + 0.25 * first
            reached1 = grid * (-(-due1 // grid)) + 0.0
            due2 = due1 + 84.0
            reached2 = grid * (-(-due2 // grid))
            delay1, delay2 = reached1 - due1, reached2 - due2
            self.assertAlmostEqual(delay2, (delay1 - 24.0) % grid, places=6)
        for minutes in (10, 20):
            problem = demo.sla_budget_problem(minutes)
            self.assertIn("one observation per probe", problem)
            self.assertNotIn("20 observations", problem)
        # And the message of a budget that is too short names the minimum.
        self.assertIn("6 minutes", demo.sla_budget_problem(5))

    def test_the_default_number_of_probes_gives_twenty_independent_observations_in_a_full_run(self):
        """TASK-169, F3: ten probes are ten observations, which a p95 can hardly bear; twenty at the standard budget are enough
        for a rough statement, and they fit the window of the full profile."""
        with mock.patch.object(sys, "argv", ["demo.py", "measure"]), mock.patch.object(demo, "measure", return_value=[]) as run:
            demo.main(["measure"])
        self.assertEqual(run.call_args.args[0].sla_probes, 20)
        starts = demo.sla_schedule(20, 7, 600.0, 2400.0, seed=168)
        self.assertEqual(len(starts), 20)

    def test_the_default_budget_of_the_setup_passes_the_rule(self):
        with mock.patch.object(sys, "argv", ["demo.py", "t15-setup"]), mock.patch.object(demo, "t15_setup") as setup:
            demo.main(["t15-setup"])
        self.assertIsNone(demo.sla_budget_problem(setup.call_args.args[0].sla_minutes))

    def test_the_schedule_puts_both_stages_of_every_probe_into_the_window(self):
        for seed in range(25):
            starts = demo.sla_schedule(count=10, budget_minutes=10, measure_from=1000.0, stop_at=2800.0, seed=seed, margin=5.0)
            self.assertEqual(len(starts), 10)
            for created in starts:
                self.assertGreaterEqual(created + 0.8 * 600, 1000.0, seed)
                self.assertLessEqual(created + 600, 2800.0 - 5.0, seed)
            self.assertEqual(starts, sorted(starts))

    def test_the_schedule_spreads_over_the_window(self):
        starts = demo.sla_schedule(count=12, budget_minutes=10, measure_from=0.0, stop_at=1800.0, seed=3, margin=5.0)
        due = [created + 600 for created in starts]
        for quarter in range(4):
            low = 600 + quarter * 300
            self.assertTrue(any(low <= d < low + 300 for d in due), f"nothing falls due in the quarter {quarter}")

    def test_the_schedule_of_the_smoke_window_exists(self):
        starts = demo.sla_schedule(count=3, budget_minutes=1, measure_from=30.0, stop_at=150.0, seed=1, margin=5.0)
        self.assertEqual(len(starts), 3)
        self.assertTrue(all(30.0 <= s + 48.0 and s + 60.0 <= 145.0 for s in starts))

    def test_a_window_too_short_for_the_budget_is_refused(self):
        with self.assertRaises(ValueError):
            demo.sla_schedule(count=3, budget_minutes=60, measure_from=0.0, stop_at=600.0, seed=1, margin=5.0)

    def item(self, number, percent, threshold, reached, kind="first_response", group="g1", cycle=1, key="R01"):
        return {"projectKey": key, "number": number, "cycleNumber": cycle, "kind": kind, "percent": percent, "groupId": group,
                "thresholdAt": threshold, "reachedAt": reached}

    def test_delays_are_the_time_from_the_threshold_to_the_stored_stage(self):
        window = (datetime.datetime(2026, 12, 20, 10, 0, tzinfo=UTC), datetime.datetime(2026, 12, 20, 10, 30, tzinfo=UTC))
        items = [self.item(1, 80, "2026-12-20T10:05:00Z", "2026-12-20T10:05:31.500Z"),
                 self.item(1, 100, "2026-12-20T10:07:00Z", "2026-12-20T10:07:42Z", group="g2")]
        samples, report = demo.sla_samples(items, [], window)
        self.assertEqual([round(s.ms) for s in samples], [31500, 42000])
        self.assertTrue(all(s.kind == "SLA Eskalation" and s.outcome == "ok" for s in samples))
        self.assertEqual(report["observed"], 2)

    def test_duplicates_other_clocks_and_stages_outside_the_window_are_not_counted(self):
        window = (datetime.datetime(2026, 12, 20, 10, 0, tzinfo=UTC), datetime.datetime(2026, 12, 20, 10, 30, tzinfo=UTC))
        items = [self.item(1, 80, "2026-12-20T10:05:00Z", "2026-12-20T10:05:30Z"),
                 self.item(1, 80, "2026-12-20T10:05:00Z", "2026-12-20T10:05:30Z"),  # the same stage seen again
                 self.item(1, 80, "2026-12-20T10:05:00Z", "2026-12-20T10:05:30Z", kind="resolution"),
                 self.item(2, 80, "2026-12-20T09:59:59Z", "2026-12-20T10:00:20Z"),
                 self.item(3, 80, "2026-12-20T10:30:01Z", "2026-12-20T10:30:20Z")]
        samples, report = demo.sla_samples(items, [], window)
        self.assertEqual(len(samples), 1)
        self.assertEqual(report["outside_window"], 2)

    def test_with_probes_only_the_planned_stages_are_the_class_and_the_others_are_reported_apart(self):
        """Tickets that the set up creates in one burst have stages that fall due within seconds of each other and are stored by
        the same run of the watch; they are not independent values. They are counted and described, not mixed into the class."""
        window = (datetime.datetime(2026, 12, 20, 10, 0, tzinfo=UTC), datetime.datetime(2026, 12, 20, 10, 30, tzinfo=UTC))
        planned = [{"number": 5, "percent": 80, "due": datetime.datetime(2026, 12, 20, 10, 8, tzinfo=UTC)}]
        items = [self.item(5, 80, "2026-12-20T10:08:00Z", "2026-12-20T10:08:20Z")]
        items += [self.item(n, 80, "2026-12-20T10:10:00Z", "2026-12-20T10:10:01Z") for n in range(100, 110)]
        samples, report = demo.sla_samples(items, planned, window, only_planned=True)
        self.assertEqual([round(s.ms) for s in samples], [20000])
        self.assertEqual(report["observed"], 1)
        self.assertEqual(report["others"]["count"], 10)
        self.assertEqual(report["others"]["delayMs"], {"min": 1000, "median": 1000, "max": 1000})
        every, _ = demo.sla_samples(items, planned, window)
        self.assertEqual(len(every), 11, "without the option every stage in the window counts")

    def test_a_planned_stage_that_never_arrives_is_an_error_value(self):
        window = (datetime.datetime(2026, 12, 20, 10, 0, tzinfo=UTC), datetime.datetime(2026, 12, 20, 10, 30, tzinfo=UTC))
        planned = [{"number": 5, "percent": 80, "due": datetime.datetime(2026, 12, 20, 10, 8, tzinfo=UTC)},
                   {"number": 5, "percent": 100, "due": datetime.datetime(2026, 12, 20, 10, 10, tzinfo=UTC)}]
        items = [self.item(5, 80, "2026-12-20T10:08:00Z", "2026-12-20T10:08:20Z")]
        samples, report = demo.sla_samples(items, planned, window)
        self.assertEqual([s.outcome for s in samples], ["ok", "error"])
        self.assertEqual(report["planned"], 2)
        self.assertEqual(report["missing"], [{"number": 5, "percent": 100}])
        self.assertTrue(report["problems"])

    def test_nothing_due_in_the_window_is_a_problem_not_a_pass(self):
        window = (datetime.datetime(2026, 12, 20, 10, 0, tzinfo=UTC), datetime.datetime(2026, 12, 20, 10, 30, tzinfo=UTC))
        samples, report = demo.sla_samples([], [], window)
        self.assertEqual(samples, [])
        self.assertTrue(any("no stage" in p for p in report["problems"]))

    def test_a_stage_stored_before_it_fell_due_counts_as_no_delay(self):
        """A clock that is a little ahead must not give a negative delay (it would pull the percentiles down)."""
        window = (datetime.datetime(2026, 12, 20, 10, 0, tzinfo=UTC), datetime.datetime(2026, 12, 20, 10, 30, tzinfo=UTC))
        samples, _ = demo.sla_samples([self.item(1, 80, "2026-12-20T10:05:00Z", "2026-12-20T10:04:58Z")], [], window)
        self.assertEqual([s.ms for s in samples], [0.0])

    def test_a_planned_stage_that_fell_due_outside_the_window_is_a_problem(self):
        """Review H7: a probe stage that vanishes from the class because its due time lies outside the window (a clock that
        differs, a late probe) must not leave the run green; the stages of other tickets outside the window stay no problem."""
        window = (datetime.datetime(2026, 12, 20, 10, 0, tzinfo=UTC), datetime.datetime(2026, 12, 20, 10, 30, tzinfo=UTC))
        planned = [{"number": 5, "percent": 80, "due": datetime.datetime(2026, 12, 20, 10, 8, tzinfo=UTC)}]
        late = self.item(5, 80, "2026-12-20T10:31:00Z", "2026-12-20T10:31:20Z")
        other = self.item(9, 80, "2026-12-20T09:00:00Z", "2026-12-20T09:00:20Z")
        samples, report = demo.sla_samples([late, other], planned, window, only_planned=True)
        self.assertTrue(any("outside the measuring window" in p for p in report["problems"]), report["problems"])
        self.assertEqual(report["planned_outside_window"][0]["number"], 5)
        _, quiet = demo.sla_samples([other], [], window, only_planned=True)
        self.assertFalse(any("outside the measuring window" in p for p in quiet["problems"]))

    def test_a_window_start_is_taken_from_the_server_clock(self):
        offset = demo.clock_offset("Sun, 20 Dec 2026 10:00:30 GMT", client_now=datetime.datetime(2026, 12, 20, 10, 0, 0, tzinfo=UTC))
        self.assertEqual(offset, datetime.timedelta(seconds=30))


class MailTests(unittest.TestCase):
    """F3: random phases, the real acceptance time, and the balance of planned, accepted and processed mails."""

    def test_the_schedule_keeps_the_rate_and_varies_the_phase(self):
        for seed in (1, 2, 3):
            times = demo.mail_schedule(2.0, 100.0, 1900.0, seed)
            self.assertEqual(len(times), 60)
            self.assertTrue(all(100.0 <= t < 1900.0 for t in times))
            self.assertEqual(times, sorted(times))
            phases = [(t - 100.0) % 60.0 for t in times]
            for quarter in range(4):
                self.assertTrue(any(15 * quarter <= p < 15 * (quarter + 1) for p in phases), f"seed {seed}, quarter {quarter}")
            self.assertGreater(max(phases) - min(phases), 40.0)

    def test_one_mail_per_slot_so_the_mean_rate_is_exact(self):
        times = demo.mail_schedule(2.0, 0.0, 600.0, 7)
        for slot in range(20):
            self.assertEqual(sum(1 for t in times if slot * 30 <= t < (slot + 1) * 30), 1, slot)

    def test_two_seeds_give_different_phases(self):
        self.assertNotEqual(demo.mail_schedule(2.0, 0.0, 1800.0, 1), demo.mail_schedule(2.0, 0.0, 1800.0, 2))

    def feeder(self):
        args = SimpleNamespace(smtp_host="127.0.0.1", smtp_port=1, mail_from="kontakt-a@messkunde-a.example",
                               mailbox_address="helpdesk@mess.example", mails_per_minute=2.0, admin="admin", url="http://127.0.0.1:1")
        return demo.MailFeeder(args, None)

    def test_the_acceptance_time_is_taken_before_the_connection_is_closed(self):
        class Slow:
            sent = []

            def __init__(self, *a, **k):
                pass

            def __enter__(self):
                return self

            def __exit__(self, *a):
                time.sleep(0.3)  # QUIT and closing
                return False

            def sendmail(self, sender, recipients, message):
                Slow.sent.append((sender, recipients, message))

        feeder = self.feeder()
        record = demo.MailRecord(serial=1, marker="tm1n1", planned=0.0)
        with mock.patch.object(demo.smtplib, "SMTP", Slow):
            feeder.send(record)
        self.assertIsNotNone(record.accepted)
        self.assertIsNone(record.smtp_error)
        self.assertLess(record.accepted - record.submitted, 0.2, "the acceptance is the answer to the mail, not the end of the connection")
        self.assertEqual(len(Slow.sent), 1)

    def test_a_smtp_error_is_recorded_and_not_hidden(self):
        class Refusing:
            def __init__(self, *a, **k):
                pass

            def __enter__(self):
                return self

            def __exit__(self, *a):
                return False

            def sendmail(self, *a):
                raise demo.smtplib.SMTPException("452 mailbox full")

        feeder = self.feeder()
        record = demo.MailRecord(serial=2, marker="tm1n2", planned=0.0)
        with mock.patch.object(demo.smtplib, "SMTP", Refusing):
            feeder.send(record)
        self.assertIsNone(record.accepted)
        self.assertIn("452", record.smtp_error)
        self.assertEqual(feeder.errors, 1)

    def records(self):
        return [demo.MailRecord(1, "a", 0.0, submitted=99.0, accepted=100.0, found=120.0),
                demo.MailRecord(2, "b", 30.0, submitted=129.0, accepted=130.0, found=185.0),
                demo.MailRecord(3, "c", 60.0, submitted=159.0, accepted=160.0, found=None),
                demo.MailRecord(4, "d", 170.0, smtp_error="452 full"),
                demo.MailRecord(5, "e", 5.0, submitted=4.0, accepted=5.0, found=25.0)]  # before the window

    def test_samples_cover_the_window_and_count_every_failure(self):
        samples = demo.mail_samples(self.records(), measure_from=100.0)
        self.assertEqual([(s.outcome, round(s.ms)) for s in samples if s.outcome == "ok"], [(("ok"), 20000), ("ok", 55000)])
        self.assertEqual(sum(1 for s in samples if s.outcome == "error"), 2, "one unfinished mail and one SMTP error")
        self.assertTrue(all(s.kind == "Mailverarbeitung" for s in samples))
        self.assertEqual(len(samples), 4)

    def test_reconciliation_names_planned_accepted_processed_and_missing(self):
        report = demo.reconcile_mails(self.records(), {"ticket": 3, "review": 0, "automatic": 0}, measure_from=100.0)
        self.assertEqual((report["planned"], report["accepted"], report["smtp_errors"], report["processed"], report["unfinished"]),
                         (5, 4, 1, 3, 1))
        self.assertEqual(report["in_window"], 3)
        self.assertTrue(any("SMTP" in p for p in report["problems"]))
        self.assertTrue(any("unfinished" in p for p in report["problems"]))

    def test_a_mail_in_the_review_queue_is_a_problem(self):
        records = [demo.MailRecord(1, "a", 0.0, submitted=0.0, accepted=1.0, found=20.0)]
        report = demo.reconcile_mails(records, {"ticket": 0, "review": 1, "automatic": 0}, measure_from=0.0)
        self.assertTrue(any("review" in p for p in report["problems"]))

    def test_a_clean_balance_has_no_problem(self):
        records = [demo.MailRecord(1, "a", 0.0, submitted=0.0, accepted=1.0, found=20.0)]
        report = demo.reconcile_mails(records, {"ticket": 1, "review": 0, "automatic": 0}, measure_from=0.0)
        self.assertEqual(report["problems"], [])

    def test_the_raw_values_are_kept_per_mail(self):
        raw = demo.mail_raw(self.records(), start=90.0)
        self.assertEqual(len(raw), 5)
        self.assertEqual(raw[0]["marker"], "a")
        self.assertEqual(raw[0]["acceptedAtSeconds"], 10.0)
        self.assertEqual(raw[0]["processedAfterMs"], 20000.0)
        self.assertIsNone(raw[2]["processedAfterMs"])
        self.assertEqual(raw[3]["smtpError"], "452 full")


if __name__ == "__main__":
    unittest.main()


def passing_run(**changes):
    """The arguments of evaluate() for a small run that passes: 40 valid actions of one class by one session."""
    run = dict(samples=samples_of("Ticketliste", ["ok"] * 40), plan={"s1": {"Ticketliste": 40.0}}, targets={"Ticketliste": 1000},
               rules=demo.Rules(), expected={"Ticketliste": 40.0}, failures=[], feeder_failures=[], mail=None, sla=None, t15=False)
    run.update(changes)
    return run


class VerdictTests(unittest.TestCase):
    """Review F2: the wiring from the samples to the exit status. Every case is a run that must end red."""

    def test_a_good_run_has_no_problem(self):
        self.assertEqual(demo.evaluate(**passing_run())["problems"], [])

    def test_a_thread_that_ended_with_an_error_is_a_problem(self):
        verdict = demo.evaluate(**passing_run(failures=[("user ref001", "KeyError: 'x'")]))
        self.assertEqual(verdict["problems"], ["thread user ref001 ended with KeyError: 'x'"])

    def test_the_failures_of_the_mail_feeder_are_taken_over(self):
        verdict = demo.evaluate(**passing_run(feeder_failures=[("mail poll", "OSError: down")]))
        self.assertTrue(any("mail poll" in p for p in verdict["problems"]))
        self.assertEqual(verdict["failures"], [("mail poll", "OSError: down")])

    def test_a_run_with_technical_errors_is_a_problem(self):
        samples = samples_of("Ticketliste", ["ok"] * 30 + ["error"] * 10)
        verdict = demo.evaluate(**passing_run(samples=samples))
        self.assertTrue(any("Ticketliste" in p for p in verdict["problems"]))
        self.assertTrue(any("error rate" in p for p in verdict["problems"]))

    def test_the_class_of_the_escalation_stages_without_a_value_is_judged_and_fails(self):
        run = passing_run(targets={"Ticketliste": 1000, demo.SLA_CLASS: 60000}, expected={"Ticketliste": 40.0, demo.SLA_CLASS: 20.0})
        verdict = demo.evaluate(**run)
        self.assertTrue(any(demo.SLA_CLASS in p for p in verdict["problems"]), verdict["problems"])

    def test_a_class_that_misses_its_target_is_a_problem(self):
        verdict = demo.evaluate(**passing_run(samples=samples_of("Ticketliste", ["ok"] * 40, ms=2000.0)))
        self.assertTrue(any("Ziel verfehlt" in p for p in verdict["problems"]))

    def test_a_mix_outside_the_tolerance_is_a_problem_in_the_t15_profile_only(self):
        samples = samples_of("Ticketliste", ["ok"] * 40)
        run = passing_run(samples=samples, t15=True)
        self.assertTrue(any(p.startswith("mix ") for p in demo.evaluate(**run)["problems"]))
        self.assertFalse(any(p.startswith("mix ") for p in demo.evaluate(**passing_run(samples=samples))["problems"]))

    def test_a_session_without_a_valid_value_of_a_class_it_should_have_done_is_a_problem(self):
        run = passing_run(plan={"s1": {"Ticketliste": 40.0}, "s2": {"Ticketliste": 40.0}})
        verdict = demo.evaluate(**run)
        self.assertEqual(verdict["gaps"], [("s2", "Ticketliste", 40.0)])
        self.assertTrue(any("s2 had no valid value" in p for p in verdict["problems"]))

    def test_the_problems_of_the_mail_balance_and_of_the_probe_are_carried(self):
        verdict = demo.evaluate(**passing_run(mail={"problems": ["2 mails never arrived"]}, sla={"problems": ["1 stage missing"]}))
        self.assertEqual(verdict["problems"], ["2 mails never arrived", "1 stage missing"])

    def test_the_input_lists_are_not_changed(self):
        failures, feeder = [("a", "b")], [("c", "d")]
        demo.evaluate(**passing_run(failures=failures, feeder_failures=feeder))
        self.assertEqual((failures, feeder), ([("a", "b")], [("c", "d")]))

    def test_the_targets_of_a_run_hold_the_classes_it_feeds(self):
        def args(**changes):
            return SimpleNamespace(**({"t15": True, "sla_probes": 10, "mails_per_minute": 2.0} | changes))
        both = demo.targets_for(args())
        self.assertIn(demo.SLA_CLASS, both)
        self.assertIn("Mailverarbeitung", both)
        self.assertNotIn(demo.SLA_CLASS, demo.targets_for(args(sla_probes=0)))
        self.assertNotIn("Mailverarbeitung", demo.targets_for(args(mails_per_minute=0)))
        plain = demo.targets_for(args(t15=False))
        self.assertNotIn(demo.SLA_CLASS, plain)
        self.assertNotIn("Mailverarbeitung", plain)

    def test_the_exit_status_follows_the_problems(self):
        demo.finish([])
        with self.assertRaises(SystemExit) as raised:
            demo.finish(["a class failed"])
        self.assertIn("the measurement did not pass", str(raised.exception))
        self.assertIn("a class failed", str(raised.exception))

    def test_the_command_ends_with_a_status_when_the_measurement_has_problems(self):
        with mock.patch.object(demo, "measure", return_value=["a class failed"]):
            with self.assertRaises(SystemExit):
                demo.main(["measure"])
        with mock.patch.object(demo, "measure", return_value=[]) as measured:
            demo.main(["measure"])
        measured.assert_called_once()


class ThreadAndPollTests(unittest.TestCase):
    """Review H5: a measuring thread that ends by SystemExit (a login that must change its password) is seen."""

    def test_a_thread_that_stops_the_program_is_recorded(self):
        failures = []

        def body():
            raise SystemExit("must change the password first")
        demo.run_guarded("mail poll", body, failures)
        self.assertEqual(len(failures), 1)
        self.assertIn("SystemExit", failures[0][1])

    def test_a_mail_that_is_not_found_after_300_seconds_is_given_up(self):
        """Review F2: without it the poller waits for the deadline of the whole run for a mail that never arrives."""
        args = SimpleNamespace(smtp_host="127.0.0.1", smtp_port=1, mail_from="a@b.example", mailbox_address="h@m.example", mails_per_minute=2.0,
                               admin="admin", url="http://127.0.0.1:1")
        feeder = demo.MailFeeder(args, None)
        now = time.monotonic()
        feeder.records = [demo.MailRecord(1, "tok1", now - 500, submitted=now - 401, accepted=now - 400),
                          demo.MailRecord(2, "tok2", now - 500, submitted=now - 21, accepted=now - 20)]

        class Poller:
            def login(self, *a):
                pass

            def call(self, *a, **k):
                return SimpleNamespace(status=200, body={"total": 0})

            def close(self):
                pass
        done = demo.threading.Event()
        done.set()
        with mock.patch.object(demo, "Client", return_value=Poller()), mock.patch.object(demo, "inbox_counts", return_value={}), \
                mock.patch.object(demo, "demo_password", return_value="x" * 14), mock.patch.object(demo.time, "sleep"):
            feeder.poll(done, time.monotonic() + 1.0)
        self.assertTrue(feeder.records[0].gave_up)
        self.assertFalse(feeder.records[1].gave_up, "a mail of 20 seconds ago is still awaited")


class FreeSearchTests(unittest.TestCase):
    """Review H4: free searches may find nothing now and then, not nearly always."""

    def rows(self, hit_counts, kind="Wiki ein Wort"):
        samples = [demo.Sample(kind, 10.0, "ok", hits) for hits in hit_counts]
        return demo.summarize(samples, {kind: 1000}, demo.Rules(min_values=1, min_share=0))[0]

    def test_a_class_in_which_most_answers_are_empty_fails(self):
        self.assertEqual(self.rows([0] * 8 + [3] * 2)["status"], "failed")
        self.assertEqual(self.rows([0] * 10)["status"], "failed")

    def test_a_class_that_finds_something_in_most_answers_meets_its_target(self):
        self.assertEqual(self.rows([0] * 2 + [3] * 8)["status"], "met")
        self.assertEqual(self.rows([0] * 5 + [3] * 5)["status"], "met", "exactly the share is enough")

    def test_the_share_is_a_rule_that_the_profile_can_loosen(self):
        samples = [demo.Sample("Wiki ein Wort", 10.0, "ok", 0) for _ in range(10)]
        rules = demo.Rules(min_values=1, min_share=0, free_hit_share=0.0)
        self.assertEqual(demo.summarize(samples, {"Wiki ein Wort": 1000}, rules)[0]["status"], "met")

    def test_other_classes_keep_their_own_rule(self):
        samples = [demo.Sample("Komplexe Suche selektiv", 10.0, "ok", 0) for _ in range(10)]
        self.assertEqual(demo.summarize(samples, {"Komplexe Suche selektiv": 1000}, demo.Rules(min_values=1, min_share=0))[0]["status"], "met")


class SeedLoginTests(unittest.TestCase):
    """The reference seeding of the browser job failed with a 500 when eight workers logged in as the same account at once:
    the application locks the account row at each login and a waiting login ran into the lock timeout of the database.
    The tool starts its worker sessions one after another; that fault of the application is reported as a finding of its own."""

    def test_worker_sessions_of_one_account_are_opened_one_after_another(self):
        import concurrent.futures
        import threading

        running = 0
        most = 0
        guard = threading.Lock()

        class FakeClient:
            def __init__(self, base):
                self.scheme, self.host, self.port = "http", "h", 1

            def login(self, *credentials):
                nonlocal running, most
                with guard:
                    running += 1
                    most = max(most, running)
                time.sleep(0.05)
                with guard:
                    running -= 1

        admin = SimpleNamespace(scheme="http", host="h", port=1)
        builder = demo.Builder(admin, 8)
        builder.credentials = ("admin", "secret")
        with mock.patch.object(demo, "Client", FakeClient):
            with concurrent.futures.ThreadPoolExecutor(8) as pool:
                clients = list(pool.map(lambda _: builder.worker(), range(8)))
        self.assertEqual(most, 1)
        self.assertEqual(len(set(map(id, clients))), 8)
