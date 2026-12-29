#!/usr/bin/env python3
"""Synthetic demonstration data and the search measurement of TASK-031 (DEC-071).

Everything goes through the public HTTP API of a running task manager, with the same rights checks, history and
search projection as the web interface. Only the Python standard library is used, so the tool runs in the plain
python image of the compose file or on any machine with Python 3.11 or newer.

    seed --profile demo        small presentation data set with four people of different rights
    seed --profile reference   reference stock from OPERATIONS.md: 20 projects, 90,000 tickets, 100 accounts
    measure                    15 concurrent users with the action mix from OPERATIONS.md, p50/p95 per class
    fill-files                 attaches incompressible files to tickets of one project (reduced file stock of the restore proof)
    t15-setup                  prepares the reference set for the full T15 profile (portal, time rights, mailbox, deadlines)
    measure --t15              the full T15 profile of TASK-134 with portal sessions and mails in the background
    verify                     checks rights, conflicts, search and the session on the presentation data set

All names, texts and accounts are synthetic. The password of every demo account comes from the environment
variable TASK_MANAGER_DEMO_PASSWORD; the tool never writes it anywhere.
"""

from __future__ import annotations

import argparse
import concurrent.futures
import datetime
import hashlib
import http.client
import json
import math
import os
import platform
import random
import smtplib
import statistics
import sys
import threading
import time
import urllib.parse
from dataclasses import dataclass, field

API = "/api/v1"


class ApiError(Exception):
    def __init__(self, method: str, path: str, status: int, body: object):
        code = body.get("code") if isinstance(body, dict) else None
        super().__init__(f"{method} {path} answered {status} {code or ''}".strip())
        self.status = status
        self.code = code
        self.body = body


class UnclearOutcome(Exception):
    """A change was sent but its answer was lost; the server may or may not have carried it out.

    Such a request is never sent a second time: creating a ticket or a tag twice would change the data set, so the
    caller has to look at the current state instead of guessing."""

    def __init__(self, method: str, path: str, cause: BaseException):
        super().__init__(f"{method} {path}: answer lost ({cause.__class__.__name__}); the change may or may not have been saved")
        self.method = method
        self.path = path


# Only these requests change nothing on the server and may be repeated after a lost answer.
SAFE_METHODS = ("GET", "HEAD")
# A kept-alive connection idle for longer is opened anew before a change, so that a connection the server closed in
# the meantime does not cost an answer. The server keeps idle connections for far longer than this.
IDLE_RECONNECT_SECONDS = 5.0


@dataclass
class Response:
    status: int
    headers: dict[str, str]
    body: object
    seconds: float


class Client:
    """One browser-like session: keeps its cookies and CSRF token, reuses one connection, never shares it between threads."""

    def __init__(self, base_url: str, timeout: float = 60.0):
        parsed = urllib.parse.urlsplit(base_url)
        if parsed.scheme not in ("http", "https") or not parsed.hostname:
            raise SystemExit(f"invalid server address: {base_url}")
        self.scheme = parsed.scheme
        self.host = parsed.hostname
        self.port = parsed.port or (443 if parsed.scheme == "https" else 80)
        self.timeout = timeout
        self.connection: http.client.HTTPConnection | None = None
        self.last_used = 0.0
        self.cookies: dict[str, str] = {}
        self.csrf: str | None = None
        self.username: str | None = None

    def _connect(self) -> http.client.HTTPConnection:
        if self.connection is None:
            kind = http.client.HTTPSConnection if self.scheme == "https" else http.client.HTTPConnection
            self.connection = kind(self.host, self.port, timeout=self.timeout)
        return self.connection

    def close(self) -> None:
        if self.connection is not None:
            self.connection.close()
            self.connection = None

    def call(self, method: str, path: str, body: object = None, query: dict | list | None = None,
             headers: dict[str, str] | None = None, expect: tuple[int, ...] | None = (200, 201, 204),
             content: bytes | None = None, as_bytes: bool = False) -> Response:
        """`content` is sent as it is (an upload); `as_bytes` returns the answer as bytes instead of reading it as JSON (a download)."""
        target = API + path
        if query:
            target += "?" + urllib.parse.urlencode(query, doseq=True)
        sent = {"Accept": "application/json"}
        if self.cookies:
            sent["Cookie"] = "; ".join(f"{k}={v}" for k, v in self.cookies.items())
        if method not in ("GET", "HEAD") and self.csrf:
            sent["X-CSRF-Token"] = self.csrf
        data = None
        if body is not None:
            data = json.dumps(body).encode()
            sent["Content-Type"] = "application/json"
        if content is not None:
            data = content
        sent.update(headers or {})
        safe = method in SAFE_METHODS
        if not safe and self.connection is not None and time.monotonic() - self.last_used > IDLE_RECONNECT_SECONDS:
            self.close()
        for attempt in (1, 2):
            started = time.perf_counter()
            connection = self._connect()
            if connection.sock is None:
                # Opening the connection sends nothing; if it fails, the outcome is certain and the error stays as it is.
                try:
                    connection.connect()
                except OSError:
                    self.close()
                    raise
            try:
                connection.request(method, target, body=data, headers=sent)
                raw = connection.getresponse()
                payload = raw.read()
                seconds = time.perf_counter() - started
                self.last_used = time.monotonic()
                break
            except (OSError, http.client.HTTPException) as error:
                # Usually a kept-alive connection the server already closed, but also a cut off answer or a timeout. A
                # reading request on a closed connection is tried once more on a fresh one. A change is never sent again:
                # once it may have left, the server may have saved it, whatever went wrong afterwards.
                self.close()
                if not safe:
                    raise UnclearOutcome(method, path, error) from error
                retry = isinstance(error, (http.client.RemoteDisconnected, ConnectionResetError, BrokenPipeError,
                                           http.client.CannotSendRequest))
                if attempt == 2 or not retry:
                    raise
        received = {k.lower(): v for k, v in raw.getheaders()}
        for name, value in raw.getheaders():
            if name.lower() == "set-cookie":
                self._cookie(value)
        parsed: object = None
        if as_bytes:
            parsed = payload
        elif payload:
            try:
                parsed = json.loads(payload)
            except ValueError:
                parsed = payload.decode(errors="replace")
        if isinstance(parsed, dict) and isinstance(parsed.get("csrfToken"), str):
            self.csrf = parsed["csrfToken"]
        response = Response(raw.status, received, parsed, seconds)
        if expect is not None and raw.status not in expect:
            raise ApiError(method, path, raw.status, parsed)
        return response

    def _cookie(self, header: str) -> None:
        first, _, attributes = header.partition(";")
        name, _, value = first.strip().partition("=")
        expired = "max-age=0" in attributes.lower().replace(" ", "")
        if expired or value == "":
            self.cookies.pop(name, None)
        else:
            self.cookies[name] = value

    # ------------------------------------------------------------------ session

    def login(self, username: str, password: str, new_password: str | None = None) -> dict:
        self.cookies.clear()
        self.csrf = None
        self.call("GET", "/session")
        session = self.call("POST", "/session", {"username": username, "password": password}).body
        if isinstance(session, dict) and session.get("passwordChangeBy"):
            if new_password is None:
                raise SystemExit(f"{username} must change the password first")
            session = self.call("POST", "/session/password", {"currentPassword": password, "newPassword": new_password}).body
        self.username = username
        return session if isinstance(session, dict) else {}


def demo_password() -> str:
    value = os.environ.get("TASK_MANAGER_DEMO_PASSWORD", "")
    if len(value) < 12:
        raise SystemExit("TASK_MANAGER_DEMO_PASSWORD must be set to a password of at least 12 characters")
    return value


def admin_client(args) -> Client:
    """The administrator from bootstrap-admin. With the one time password the first login sets the demo password. It comes
    from TASK_MANAGER_ONE_TIME_PASSWORD, which keeps it out of the process arguments (hint H2 of the review of TASK-131),
    or from --one-time-password for a person at the console."""
    password = demo_password()
    one_time = getattr(args, "one_time_password", None) or os.environ.get("TASK_MANAGER_ONE_TIME_PASSWORD") or None
    client = Client(args.url)
    try:
        client.login(args.admin, password)
    except ApiError as error:
        if error.status != 401 or not one_time:
            raise SystemExit(f"login of {args.admin} failed ({error}); set TASK_MANAGER_ONE_TIME_PASSWORD or pass "
                             "--one-time-password from bootstrap-admin, or set TASK_MANAGER_DEMO_PASSWORD to the "
                             "administrator's password")
        client.login(args.admin, one_time, new_password=password)
        print(f"{args.admin}: one time password replaced by TASK_MANAGER_DEMO_PASSWORD")
    return client


# ---------------------------------------------------------------------- data building blocks

ALL_FIELDS = ["title", "description", "type", "status", "assignee", "tags", "attachments", "customer", "contact", "priority", "git", "comments", "relations"]
PROJECT_ACTIONS_FULL = ["project.read", "project.manage", "ticket.read", "ticket.create", "ticket.edit", "ticket.comment", "tag.create"]
PROJECT_ACTIONS_EDIT = ["project.read", "ticket.read", "ticket.create", "ticket.edit", "ticket.comment", "tag.create"]
PROJECT_ACTIONS_READ = ["project.read", "ticket.read"]
# The wiki of the demo projects (TASK-093, TASK-094): project leads publish, development edits, everybody else reads.
WIKI_ACTIONS_FULL = ["wiki.read", "wiki.edit", "wiki.publish"]
WIKI_ACTIONS_EDIT = ["wiki.read", "wiki.edit"]
WIKI_ACTIONS_READ = ["wiki.read"]


@dataclass
class GroupSpec:
    name: str
    actions: list[str]
    read: list[str]
    write: list[str]
    resource: str = "ticket"


class Builder:
    def __init__(self, admin: Client, workers: int):
        self.admin = admin
        self.workers = workers
        self.local = threading.local()
        self.credentials: tuple[str, str] | None = None
        # The application locks the account row at every login. Eight sessions of one account started at once let the
        # waiting ones run into the lock timeout of the database (answer 500), so the sessions are opened one by one.
        self.login_lock = threading.Lock()

    def worker(self) -> Client:
        """Each thread works in its own administrator session, like several open browser windows."""
        client = getattr(self.local, "client", None)
        if client is None:
            client = Client(f"{self.admin.scheme}://{self.admin.host}:{self.admin.port}")
            assert self.credentials is not None
            with self.login_lock:
                client.login(*self.credentials)
            self.local.client = client
        return client

    def group(self, spec: GroupSpec, members: list[str]) -> str:
        group = self.admin.call("POST", "/permissions/groups", {"name": spec.name}).body["id"]
        for action in spec.actions:
            self.admin.call("PUT", f"/permissions/groups/{group}/actions", {"action": action, "projectId": None, "enabled": True})
        for operation, fields in (("read", spec.read), ("write", spec.write)):
            for name in fields:
                self.admin.call("PUT", f"/permissions/groups/{group}/fields",
                                {"resourceType": spec.resource, "field": name, "projectId": None, "operation": operation, "effect": "allow"})
        for account in members:
            self.admin.call("PUT", f"/permissions/groups/{group}/members/{account}")
        return group

    def account(self, username: str, display: str, password: str) -> str:
        issued = self.worker().call("POST", "/accounts", {"username": username, "displayName": display}).body
        person = Client(f"{self.admin.scheme}://{self.admin.host}:{self.admin.port}")
        person.login(username, issued["oneTimePassword"], new_password=password)
        person.call("DELETE", "/session")
        person.close()
        return issued["account"]["id"]

    def project(self, key: str, name: str, description: str, members: list[str]) -> str:
        created = self.admin.call("POST", "/projects", {"key": key, "name": name, "description": description})
        project = created.body["id"]
        etag = created.headers.get("etag")
        for account in members:
            etag = self.admin.call("PUT", f"/projects/{project}/members/{account}", headers={"If-Match": etag}).headers.get("etag", etag)
        return project

    def company_tag(self, name: str) -> str:
        return self.admin.call("POST", "/tags", {"name": name}).body["id"]

    def project_tag(self, project: str, name: str) -> str:
        return self.admin.call("POST", f"/projects/{project}/catalog/tags", {"name": name}).body["id"]

    def ticket(self, project: str, draft: dict, status: str, tags: list[str]) -> int:
        client = self.worker()
        created = client.call("POST", f"/projects/{project}/tickets", draft)
        number = created.body["number"]
        etag = created.headers.get("etag")
        path = f"/projects/{project}/tickets/{number}"
        steps = {"new": [], "in_progress": ["in_progress"], "done": ["in_progress", "done"]}[status]
        for step in steps:
            etag = client.call("PATCH", path, {"status": step}, headers={"If-Match": etag}).headers.get("etag")
        for tag in tags:
            client.call("POST", f"{path}/tags", {"tagId": tag})
        return number

    def tickets(self, jobs: list[tuple[str, dict, str, list[str]]], label: str) -> None:
        started = time.monotonic()
        done = 0
        failures = 0
        with concurrent.futures.ThreadPoolExecutor(self.workers) as pool:
            for future in concurrent.futures.as_completed(pool.submit(self.ticket, *job) for job in jobs):
                try:
                    future.result()
                except (ApiError, UnclearOutcome) as error:
                    failures += 1
                    if failures <= 5:
                        print(f"  ticket failed: {error}", file=sys.stderr)
                done += 1
                if done % 2000 == 0 or done == len(jobs):
                    rate = done / max(time.monotonic() - started, 0.001)
                    print(f"  {label}: {done}/{len(jobs)} tickets, {rate:.0f} per second", flush=True)
        if failures:
            raise SystemExit(f"{failures} tickets could not be created")


def account_id(client: Client, username: str) -> str:
    for entry in client.call("GET", "/directory/accounts").body:
        if entry["username"] == username:
            return entry["id"]
    raise SystemExit(f"account {username} not found")


def refuse_second_run(admin: Client, keys: set[str], usernames: set[str]) -> None:
    existing = {item["key"] for item in admin.call("GET", "/projects").body}
    existing |= {entry["username"] for entry in admin.call("GET", "/directory/accounts").body}
    taken = sorted((keys | usernames) & existing)
    if taken:
        raise SystemExit(f"{', '.join(taken[:5])} already exist; the data set was created before. "
                         "Start with an empty database (docker compose down -v) to create it again.")


# ---------------------------------------------------------------------- presentation data set

DEMO_PEOPLE = [
    # username, display name, group, projects
    ("anna", "Anna Albers", "Projektleitung", ["WEB", "APP", "HELP"]),
    ("ben", "Ben Becker", "Entwicklung", ["WEB", "APP"]),
    ("carla", "Carla Cordes", "Lesen ohne Beschreibung", ["WEB"]),
    ("david", "David Dorn", "Entwicklung", ["HELP"]),
]

DEMO_PROJECTS = [
    ("WEB", "Webportal Relaunch", "Neues Kundenportal mit überarbeiteter Startseite, Formularen und Suche.",
     ["Startseite", "Formular", "Suchmaschine"],
     ["Startseite lädt auf Mobilgeräten zu langsam", "Kontaktformular verliert Eingaben nach Fehler",
      "Navigation für Tastaturbedienung verbessern", "Neue Bildergalerie für Referenzen", "Cookie Hinweis überarbeiten",
      "Fehlerseite 404 gestalten", "Suchfeld schlägt keine Begriffe vor", "Impressum und Datenschutz aktualisieren",
      "Kontrast der Schaltflächen prüfen", "Login Formular zeigt keine Fehlermeldung", "Newsletter Anmeldung doppelt bestätigen",
      "Ladeanimation entfernen", "Übersetzung der Produktseiten ins Englische", "Metadaten für Suchmaschinen ergänzen",
      "Bilder im Webformat ausliefern", "Footer Links prüfen"]),
    ("APP", "Mobile App", "Begleit App für Außendienst mit Offline Modus.",
     ["iOS", "Android", "Offline"],
     ["Absturz beim Öffnen der Kamera", "Offline Modus synchronisiert nicht", "Push Mitteilungen für neue Aufträge",
      "Anmeldung mit Fingerabdruck", "Dunkle Darstellung für alle Ansichten", "Kartenansicht zeigt falschen Standort",
      "Fotos vor dem Hochladen verkleinern", "Speicherverbrauch im Hintergrund senken", "Formular für Arbeitsbericht",
      "Unterschrift des Kunden erfassen", "Akkuverbrauch der Standortabfrage", "Liste der Aufträge sortieren"]),
    ("HELP", "Interner Helpdesk", "Anfragen der Kolleginnen und Kollegen zu Arbeitsplatz und Software.",
     ["Hardware", "Zugang", "Drucker"],
     ["Drucker im zweiten Stock druckt nicht", "Neuer Laptop für Einarbeitung", "Zugang zum Projektlaufwerk fehlt",
      "Bildschirm flackert", "Passwort für Testsystem zurücksetzen", "Headset knackt in Videokonferenzen",
      "Software für Bildbearbeitung installieren", "VPN trennt nach wenigen Minuten", "Tastatur mit Schweizer Belegung"]),
    ("INF", "Infrastruktur", "Server, Netz und Betrieb der internen Dienste.",
     ["Netzwerk", "Monitoring"],
     ["Zertifikat des Testservers erneuern", "Speicherplatz der Datenbank überwachen", "Firewall Regeln dokumentieren",
      "Neuen Switch im Lager einbinden", "Protokolle zentral sammeln", "Notstrom Test planen"]),
]

DEMO_COMPANY_TAGS = ["Sicherheit", "Performance", "Barrierefreiheit", "Dokumentation", "Kundenwunsch"]

DEMO_DESCRIPTIONS = [
    "Gemeldet aus der Abstimmung am Montag. Bitte mit dem Fachbereich klären.",
    "Tritt nur unter bestimmten Bedingungen auf. Schritte zum Nachstellen stehen im Kommentar der Meldung.",
    "Kleiner Umfang, kann zusammen mit verwandten Aufgaben erledigt werden.",
    "Abhängig von der Freigabe durch die Projektleitung.",
    None,
]


def seed_demo(args) -> None:
    password = demo_password()
    admin = admin_client(args)
    refuse_second_run(admin, {key for key, *_ in DEMO_PROJECTS}, {name for name, *_ in DEMO_PEOPLE} | {name for name, *_ in DEMO_PORTAL})
    builder = Builder(admin, workers=4)
    builder.credentials = (args.admin, password)
    rng = random.Random(31)
    admin_id = account_id(admin, args.admin)

    print("accounts")
    people = {username: builder.account(username, display, password) for username, display, _, _ in DEMO_PEOPLE}
    # Mail addresses of the notifications (TASK-194): synthetic, never delivered, because the demo sets no sender mailbox.
    for username, person in people.items():
        admin.call("PUT", f"/accounts/{person}/email", {"email": f"{username}@demo.example"})
    print("groups and rights")
    specs = {
        "Projektleitung": GroupSpec("Projektleitung", PROJECT_ACTIONS_FULL + WIKI_ACTIONS_FULL, ALL_FIELDS, ALL_FIELDS),
        "Entwicklung": GroupSpec("Entwicklung", PROJECT_ACTIONS_EDIT + WIKI_ACTIONS_EDIT, ALL_FIELDS,
                                 ["title", "description", "status", "assignee", "tags", "attachments", "git", "comments"]),
        "Lesen ohne Beschreibung": GroupSpec("Lesen ohne Beschreibung", PROJECT_ACTIONS_READ + WIKI_ACTIONS_READ, ["title", "type", "status", "tags"], []),
    }
    builder.group(GroupSpec("Verwaltung Demo", PROJECT_ACTIONS_FULL + WIKI_ACTIONS_FULL, ALL_FIELDS, ALL_FIELDS), [admin_id])
    for name, spec in specs.items():
        builder.group(spec, [people[u] for u, _, group, _ in DEMO_PEOPLE if group == name])

    print("tags")
    company = [builder.company_tag(name) for name in DEMO_COMPANY_TAGS]
    print("projects and tickets")
    jobs = []
    project_ids: dict[str, str] = {}
    for key, name, description, local_tags, titles in DEMO_PROJECTS:
        members = [admin_id] + [people[u] for u, _, _, projects in DEMO_PEOPLE if key in projects]
        project = builder.project(key, name, description, members)
        project_ids[key] = project
        local = [builder.project_tag(project, tag) for tag in local_tags]
        assignable = [people[u] for u, _, group, projects in DEMO_PEOPLE if key in projects and group != "Lesen ohne Beschreibung"]
        for title in titles:
            draft = {"type": rng.choice(["task", "task", "bug"]), "title": title}
            text = rng.choice(DEMO_DESCRIPTIONS)
            if text:
                draft["description"] = text
            if assignable and rng.random() < 0.7:
                draft["assignee"] = rng.choice(assignable)
            status = rng.choices(["new", "in_progress", "done"], [5, 3, 2])[0]
            tags = rng.sample(local + company, k=rng.choice([0, 1, 1, 2, 3]))
            jobs.append((project, draft, status, tags))
    builder.tickets(jobs, "demo")
    nordwerk = seed_deadlines(admin, project_ids["HELP"])
    seed_portal(admin, project_ids["HELP"], nordwerk, password)
    seed_mail_template(admin)
    seed_notes(admin, project_ids["HELP"])
    seed_logo(admin)
    page = seed_wiki(admin, project_ids["HELP"])
    leads = [admin_id] + [people[u] for u, _, group, _ in DEMO_PEOPLE if group == "Projektleitung"]
    seed_requirements(admin, project_ids["HELP"], page, leads, [people["david"]])
    seed_relations(admin, project_ids["HELP"], page)
    seed_git(admin)
    print(f"done: {len(DEMO_PEOPLE)} accounts, {len(DEMO_PORTAL)} portal accounts, {len(DEMO_PROJECTS)} projects, {len(jobs)} tickets. "
          "Every demo account uses TASK_MANAGER_DEMO_PASSWORD.")
    print("Example Git links: docker compose exec -T db psql -U taskmanager -d taskmanager -v ON_ERROR_STOP=1 < tools/demo/git-examples.sql")


def _wiki_doc(*blocks: tuple[str, str]) -> dict:
    """A wiki document of headings ("h") and paragraphs ("p")."""
    content = []
    for kind, text in blocks:
        node = {"type": "paragraph", "content": [{"type": "text", "text": text}]}
        if kind == "h":
            node = {"type": "heading", "attrs": {"level": 2}, "content": [{"type": "text", "text": text}]}
        content.append(node)
    return {"type": "doc", "content": content}


WIKI_HANDBOOK = _wiki_doc(("p", "Wie wir Anfragen im internen Helpdesk annehmen, ergänzen und beantworten."))
WIKI_REQUEST_DE = _wiki_doc(
    ("h", "Was fehlt oft?"),
    ("p", "Kunde, Kontakt und Priorität. Ohne Kunde läuft keine Servicefrist."),
    ("h", "So geht es"),
    ("p", "Ticket öffnen, Kunde und Kontakt wählen, Priorität setzen und speichern."),
)
WIKI_REQUEST_EN = _wiki_doc(
    ("h", "What is often missing?"),
    ("p", "Customer, contact and priority. Without a customer no service deadline runs."),
    ("h", "How to do it"),
    ("p", "Open the ticket, choose customer and contact, set the priority and save."),
)


def seed_wiki(admin: Client, project: str) -> str:
    """A small page tree in the helpdesk project (TASK-094): "Helpdesk Handbuch" with the page "Serviceanfrage ergänzen",
    both published in German; the second page has an English draft that readers do not see. Returns the second page."""
    print("wiki")
    handbook = admin.call("POST", f"/wiki/projects/{project}/pages",
                          {"title": "Helpdesk Handbuch", "parentId": None, "content": WIKI_HANDBOOK, "language": "de"}).body["id"]
    admin.call("POST", f"/wiki/pages/{handbook}/publish", {"revision": 1}, headers={"If-Match": '"1"'})
    request = admin.call("POST", f"/wiki/projects/{project}/pages",
                         {"title": "Serviceanfrage ergänzen", "parentId": handbook, "content": WIKI_REQUEST_DE, "language": "de"}).body["id"]
    admin.call("POST", f"/wiki/pages/{request}/publish", {"revision": 1}, headers={"If-Match": '"1"'})
    added = admin.call("POST", f"/wiki/pages/{request}/languages", {"language": "en"})
    admin.call("PUT", f"/wiki/pages/{request}/draft", {"title": "Complete a service request", "content": WIKI_REQUEST_EN},
               query={"language": "en"}, headers={"If-Match": added.headers.get("etag")})
    return request


REQUIREMENT_ACTIONS = ["requirement.read", "requirement.edit", "requirement.approve"]
REQUIREMENT_FIELDS = ["title", "description", "criteria", "priority", "owner", "git"]
# The custom fields of requirements in the helpdesk project (TASK-098): a required choice and a whole number.
REQUIREMENT_CUSTOM_FIELDS = [
    {"key": "bereich", "name": "Bereich", "type": "select", "required": True, "active": True,
     "options": [{"key": "portal", "name": "Kundenportal", "active": True}, {"key": "intern", "name": "Interne Bearbeitung", "active": True}]},
    {"key": "aufwand", "name": "Aufwand in Tagen", "type": "integer", "required": False, "active": True, "options": []},
]
REQUIREMENT_EXAMPLE = {
    "title": "Kunden sehen den Stand ihrer freigegebenen Supportanfragen",
    "priority": "high",
    "description": _wiki_doc(("p", "Im Kundenportal sehen berechtigte Kunden den Bearbeitungsstand ihrer Anfragen, ohne nachfragen zu müssen.")),
    "criteria": [{"id": None, "text": "Die Portalliste zeigt den Status jeder freigegebenen Anfrage der eigenen Organisation."},
                 {"id": None, "text": "Anfragen anderer Organisationen erscheinen weder in der Liste noch in der Suche."},
                 {"id": None, "text": "Ein Statuswechsel im Ticket ist nach dem Neuladen der Portalseite sichtbar."}],
    "customFields": {"bereich": "portal", "aufwand": 3},
}


def seed_requirements(admin: Client, project: str, page: str, members: list[str], readers: list[str]) -> None:
    """The example requirement in the helpdesk project (TASK-098): two custom fields, three criteria, revision 1 approved and
    linked with ticket 1 and the wiki page "Serviceanfrage ergänzen", then a changed effort that opens revision 2 as draft, so
    that the ticket shows the hint on the newer revision. The readers read requirements without the field git (TASK-115,
    F5): david in HELP shows the limit of the field apart from a person who cannot see the project at all."""
    print("requirements")
    current = admin.call("GET", f"/projects/{project}")
    configuration = current.body["configuration"]
    configuration["requirementFields"] = REQUIREMENT_CUSTOM_FIELDS
    admin.call("PUT", f"/projects/{project}/configuration", configuration, headers={"If-Match": current.headers.get("etag")})
    group = admin.call("POST", "/permissions/groups", {"name": "Anforderungen"}).body["id"]
    for action in REQUIREMENT_ACTIONS:
        admin.call("PUT", f"/permissions/groups/{group}/actions", {"action": action, "projectId": None, "enabled": True})
    rules = [(name, None) for name in REQUIREMENT_FIELDS] + [(f"custom.{field['key']}", project) for field in REQUIREMENT_CUSTOM_FIELDS]
    for operation in ("read", "write"):
        for name, scope in rules:
            admin.call("PUT", f"/permissions/groups/{group}/fields",
                       {"resourceType": "requirement", "field": name, "projectId": scope, "operation": operation, "effect": "allow"})
    for account in members:
        admin.call("PUT", f"/permissions/groups/{group}/members/{account}")
    reading = admin.call("POST", "/permissions/groups", {"name": "Anforderungen lesen"}).body["id"]
    admin.call("PUT", f"/permissions/groups/{reading}/actions", {"action": "requirement.read", "projectId": None, "enabled": True})
    for name, scope in rules:
        if name != "git":
            admin.call("PUT", f"/permissions/groups/{reading}/fields",
                       {"resourceType": "requirement", "field": name, "projectId": scope, "operation": "read", "effect": "allow"})
    for account in readers:
        admin.call("PUT", f"/permissions/groups/{reading}/members/{account}")
    created = admin.call("POST", f"/requirements/projects/{project}/requirements", REQUIREMENT_EXAMPLE)
    requirement = created.body["id"]
    path = f"/requirements/{requirement}"
    submitted = admin.call("POST", f"{path}/submit", headers={"If-Match": created.headers.get("etag")})
    approved = admin.call("POST", f"{path}/approve", {"revision": 1}, headers={"If-Match": submitted.headers.get("etag")})
    admin.call("POST", f"{path}/tickets", {"number": 1})
    admin.call("POST", f"{path}/pages", {"pageId": page})
    admin.call("PATCH", path, {"customFields": {"aufwand": 5}}, headers={"If-Match": approved.headers.get("etag")})


def seed_relations(admin: Client, project: str, page: str) -> None:
    """The relations of tickets in the helpdesk project (TASK-193): ticket 1 blocks ticket 2, ticket 3 is related to ticket 1 and
    ticket 1 is linked with the wiki page "Serviceanfrage ergänzen". Ticket 2 shows the blocker, the list marks it as long as
    ticket 1 is not done."""
    print("relations")
    ids = {number: admin.call("GET", f"/projects/{project}/tickets/{number}").body["id"] for number in (2, 3)}
    base = f"/relations/projects/{project}/tickets/1"
    admin.call("POST", base, {"kind": "blocks", "ticketId": ids[2]})
    admin.call("POST", base, {"kind": "related", "ticketId": ids[3]})
    admin.call("POST", f"{base}/pages", {"pageId": page})


# The Git instances of the demonstration (TASK-113, rule 3): GitHub.com and GitLab.com without a registered application.
# The administration shows them and "Git Konto verbinden" answers git.provider_incomplete until the identifier and secret of
# a GitHub App and a GitLab.com application are entered (docs/GIT_MIGRATION.md, "Einrichtung für die Vorführung").
GIT_INSTANCES = [("github", "GitHub.com"), ("gitlab_com", "GitLab.com")]
GIT_CLIENT_PLACEHOLDER = "noch-nicht-registriert"


def seed_git(admin: Client) -> None:
    print("git instances")
    for kind, name in GIT_INSTANCES:
        admin.call("POST", "/git/admin/providers", {"kind": kind, "name": name, "clientId": GIT_CLIENT_PLACEHOLDER})


# The example logo of the demonstration (TASK-152, DEC-183): orange letters "HG" as PNG next to this file. The demo tool
# sets it through the appearance endpoints, so application, login page, portal and the sample mail show it.
DEMO_LOGO = os.path.join(os.path.dirname(os.path.abspath(__file__)), "demo-logo.png")


def demo_logo() -> bytes:
    with open(DEMO_LOGO, "rb") as file:
        return file.read()


def seed_logo(admin: Client) -> None:
    """The example logo (TASK-152): replaces the logo with the PNG next to this file, accent color and name stay as they are."""
    print("example logo")
    current = admin.call("GET", "/appearance")
    admin.call("PUT", "/appearance/logo", content=demo_logo(),
               headers={"Content-Type": "image/png", "If-Match": current.headers.get("etag")})


def seed_mail_template(admin: Client) -> None:
    """The mail template of the replies (TASK-082): the built-in greeting and footer with a demo signature per language."""
    print("mail template")
    current = admin.call("GET", "/appearance/mail-template")
    texts = {code: {"greeting": current.body[code]["builtIn"]["greeting"], "signature": DEMO_SIGNATURE[code],
                    "footer": current.body[code]["builtIn"]["footer"]} for code in ("de", "en")}
    admin.call("PUT", "/appearance/mail-template", {"applicationUrl": None, **texts}, headers={"If-Match": current.headers.get("etag")})


DEMO_NOTES = [
    "Rückruf mit Lea Lang vereinbart, sie meldet sich morgen vormittag. Bis dahin nichts am Gerät ändern.",
    "Der Drucker wurde vor zwei Wochen schon einmal getauscht, bitte beim Hersteller nach der Garantie fragen.",
]


def seed_notes(admin: Client, project: str) -> None:
    """Two internal notes at the first ticket of HELP (TASK-192): only for staff, never shown to the customer in the portal."""
    for text in DEMO_NOTES:
        admin.call("POST", f"/projects/{project}/tickets/1/comments", {"body": text})


def seed_deadlines(admin: Client, project: str) -> str:
    """Service deadlines in the helpdesk project (TASK-068): office hours, one rule with 120 and 480 business minutes for
    every priority and two escalation stages per clock (TASK-070), "Erledigt" as the solved status, and a customer on three
    tickets so that their clocks run."""
    print("service deadlines")
    current = admin.call("GET", f"/projects/{project}")
    configuration = current.body["configuration"]
    for status in configuration["statuses"]:
        if status["key"] == "done":
            status["sla"] = "resolved"
    admin.call("PUT", f"/projects/{project}/configuration", configuration, headers={"If-Match": current.headers.get("etag")})
    customer = admin.call("POST", "/helpdesk/customers", {"name": "Nordwerk Maschinenbau", "projects": [project]}).body["id"]
    office = [{"from": "08:00", "to": "17:00"}]
    calendar = admin.call("POST", "/sla/calendars", {
        "name": "Bürozeiten", "timeZone": "Europe/Berlin", "week": [{"day": day, "hours": office} for day in range(1, 6)],
        "exceptions": [{"date": "2026-12-24", "hours": [{"from": "08:00", "to": "12:00"}]}, {"date": "2026-12-25", "hours": []},
                       {"date": "2026-12-26", "hours": []}],
    }).body["id"]
    budgets = {priority: {"firstResponse": 120, "resolution": 480} for priority in ("low", "normal", "high", "critical")}
    # Escalation stages (TASK-070): a warning at 80 % for the project leads, the due stage at 100 % for the administration.
    groups = {group["name"]: group["id"] for group in admin.call("GET", "/permissions/groups").body}
    stages = [{"clock": clock, "percent": percent, "groupId": groups[name]}
              for clock in ("first_response", "resolution") for percent, name in ((80, "Projektleitung"), (100, "Verwaltung Demo"))]
    admin.call("POST", "/sla/rules", {"name": "Helpdesk Standard", "projectId": project, "calendarId": calendar, "budgets": budgets,
                                      "escalations": stages})
    for number in (1, 2, 3):
        admin.call("PUT", f"/projects/{project}/tickets/{number}/helpdesk/customer", {"customerId": customer, "contactId": None})
    admin.call("PUT", f"/projects/{project}/tickets/1/sla/priority", {"priority": "high"})
    return customer


# Portal accounts of two synthetic customers (TASK-076): username, display name, contact address, language of the mails
# (TASK-082): the contact of Südtechnik reads English, so both languages of the mail template can be shown.
DEMO_PORTAL = [
    ("lea.nordwerk", "Lea Lang", "lea@nordwerk.example", "de"),
    ("tom.suedtechnik", "Tom Tal", "tom@suedtechnik.example", "en"),
]

# The mail template "Antwort an Kunden" of the demonstration (TASK-082): an own signature in both languages, the built-in
# greeting and footer.
DEMO_SIGNATURE = {
    "de": "Viele Grüße\n{{sender.name}}\nSupport {{company.name}}\nTelefon 0000 000000 (Beispiel)",
    "en": "Kind regards\n{{sender.name}}\n{{company.name}} support\nPhone +00 0000 000000 (example)",
}


def seed_portal(admin: Client, project: str, nordwerk: str, password: str) -> None:
    """The customer portal (TASK-076): the type "task" of the helpdesk project offered in the portal, a second customer
    Südtechnik, one portal account with contact for each customer, a request of Südtechnik, and on the first request of
    Nordwerk an answer of the support through the portal and a post of the customer."""
    print("customer portal")
    current = admin.call("GET", f"/projects/{project}")
    configuration = current.body["configuration"]
    for ticket_type in configuration["ticketTypes"]:
        ticket_type["portal"] = ticket_type["key"] == "task"
    admin.call("PUT", f"/projects/{project}/configuration", configuration, headers={"If-Match": current.headers.get("etag")})
    suedtechnik = admin.call("POST", "/helpdesk/customers", {"name": "Südtechnik", "projects": [project]}).body["id"]
    base = f"{admin.scheme}://{admin.host}:{admin.port}"
    for (username, display, address, language), customer in zip(DEMO_PORTAL, (nordwerk, suedtechnik)):
        contact = admin.call("POST", "/helpdesk/contacts", {"customerId": customer, "name": display, "addresses": [address],
                                                            "language": language}).body["id"]
        issued = admin.call("POST", "/portal-accounts", {"username": username, "displayName": display, "organizationId": customer,
                                                         "contactId": contact, "projectIds": [project]}).body
        person = Client(base)
        person.login(username, issued["oneTimePassword"], new_password=password)
        person.call("DELETE", "/session")
        person.close()
    admin.call("PUT", f"/projects/{project}/tickets/4/helpdesk/customer", {"customerId": suedtechnik, "contactId": None})
    # The administration answers as support: helpdesk.reply with the read rule of the mails in its group.
    group = next(item["id"] for item in admin.call("GET", "/permissions/groups").body if item["name"] == "Verwaltung Demo")
    admin.call("PUT", f"/permissions/groups/{group}/actions", {"action": "helpdesk.reply", "projectId": None, "enabled": True})
    admin.call("PUT", f"/permissions/groups/{group}/fields",
               {"resourceType": "ticket", "field": "mail", "projectId": None, "operation": "read", "effect": "allow"})
    admin.call("POST", f"/projects/{project}/tickets/1/helpdesk/portal-posts",
               {"body": "Danke für die Meldung. Ein Techniker sieht sich den Drucker heute Nachmittag an."})
    lea = Client(base)
    lea.login(DEMO_PORTAL[0][0], password)
    lea.call("POST", f"/portal/projects/{project}/tickets/1/conversation", {"body": "Vielen Dank, wir sind bis 16 Uhr im Büro."})
    lea.call("DELETE", "/session")
    lea.close()

# ---------------------------------------------------------------------- reference data set

# Synthetic vocabulary. The weights make some words very common and most rare, like real ticket text.
COMMON_WORDS = ["system", "fehler", "kunde", "anzeige", "daten"]
TOPIC_WORDS = [
    "abrechnung", "anmeldung", "archiv", "auftrag", "auswertung", "bericht", "bestellung", "datenbank", "dokument",
    "drucker", "export", "filter", "formular", "freigabe", "import", "kalender", "kasse", "katalog", "konto", "lager",
    "liste", "mahnung", "maske", "menue", "nachricht", "oberflaeche", "planung", "portal", "protokoll", "rechnung",
    "rechte", "schnittstelle", "server", "sicherung", "sortierung", "speicher", "statistik", "suche", "tabelle",
    "termin", "upload", "vertrag", "vorlage", "warenkorb", "webseite", "zahlung", "zeitplan", "zugang", "zertifikat",
]
VERBS = ["zeigt", "speichert", "laedt", "berechnet", "meldet", "sortiert", "exportiert", "verliert", "blockiert", "aktualisiert"]
QUALIFIERS = ["falsch", "langsam", "doppelt", "nicht", "unvollstaendig", "verzoegert", "sporadisch", "nach dem update",
              "bei grossen mengen", "im englischen", "fuer neue kunden", "am monatsende"]


def zipf_word(rng: random.Random) -> str:
    rank = min(int(rng.paretovariate(1.1)), len(TOPIC_WORDS)) - 1
    return TOPIC_WORDS[rank % len(TOPIC_WORDS)]


def reference_text(rng: random.Random, serial: int) -> tuple[str, str]:
    title = f"{zipf_word(rng).capitalize()} {rng.choice(VERBS)} {rng.choice(QUALIFIERS)}"
    if rng.random() < 0.6:
        title += f" ({rng.choice(COMMON_WORDS)})"
    sentences = []
    for _ in range(rng.randint(1, 4)):
        sentences.append(f"Die {zipf_word(rng)} {rng.choice(VERBS)} {rng.choice(QUALIFIERS)}, betroffen ist {rng.choice(COMMON_WORDS)} {zipf_word(rng)}.")
    # A rare marker word per ticket, so that exact single hits exist as well.
    sentences.append(f"Merkmal m{serial:06d}.")
    return title[:200], " ".join(sentences)


def seed_reference(args) -> None:
    password = demo_password()
    admin = admin_client(args)
    projects_n, tickets_n, accounts_n = args.projects, args.tickets, args.accounts
    keys = [f"R{i:02d}" for i in range(1, projects_n + 1)]
    names = [f"ref{i:03d}" for i in range(1, accounts_n + 1)]
    refuse_second_run(admin, set(keys), set(names))
    builder = Builder(admin, workers=args.workers)
    builder.credentials = (args.admin, password)
    rng = random.Random(90000)
    admin_id = account_id(admin, args.admin)
    started = time.monotonic()

    print(f"{accounts_n} accounts")
    with concurrent.futures.ThreadPoolExecutor(min(args.workers, 8)) as pool:
        ids = list(pool.map(lambda n: builder.account(n, f"Referenz Person {n[3:]}", password), names))
    accounts = dict(zip(names, ids))

    # Three group sizes with different field rules: everyone in a project sees at least title and status.
    third = max(1, accounts_n // 3)
    full = ids[:third]
    edit = ids[third:2 * third]
    read = ids[2 * third:]
    print("groups and rights")
    builder.group(GroupSpec("Referenz Verwaltung", PROJECT_ACTIONS_FULL, ALL_FIELDS, ALL_FIELDS), [admin_id])
    builder.group(GroupSpec("Referenz Projektleitung", PROJECT_ACTIONS_FULL, ALL_FIELDS, ALL_FIELDS), full)
    builder.group(GroupSpec("Referenz Bearbeitung", PROJECT_ACTIONS_EDIT, ALL_FIELDS, ["title", "description", "status", "assignee", "tags", "attachments"]), edit)
    builder.group(GroupSpec("Referenz Lesen ohne Beschreibung", PROJECT_ACTIONS_READ, ["title", "type", "status", "tags"], []), read)

    print(f"{args.company_tags} company tags")
    company = [builder.company_tag(f"bereich {i:04d}") for i in range(1, args.company_tags + 1)]

    print(f"{projects_n} projects")
    project_ids: dict[str, str] = {}
    local_tags: dict[str, list[str]] = {}
    project_members: dict[str, list[str]] = {}
    for index, key in enumerate(keys):
        # Each account belongs to about five projects; membership decides what the search may show.
        members = [admin_id] + [aid for i, aid in enumerate(ids) if (i + index) % max(1, projects_n // 5) == 0]
        project_members[key] = members
        project = builder.project(key, f"Referenzprojekt {key}", f"Synthetisches Messprojekt {key} für TASK-031.", members)
        project_ids[key] = project
        local_tags[key] = [builder.project_tag(project, f"{key.lower()} thema {i:03d}") for i in range(1, args.project_tags + 1)]
        # Projects carry tags of the company catalog as well (ten each in TAGS_SEARCH.md).
        for tag in rng.sample(company, k=min(10, len(company))):
            admin.call("POST", f"/projects/{project}/tags", {"tagId": tag})

    print(f"{tickets_n} tickets")
    jobs = []
    for serial in range(tickets_n):
        key = keys[serial % projects_n]
        title, description = reference_text(rng, serial)
        assignable = [m for m in project_members[key] if m in set(full) | set(edit)]
        draft = {"type": "bug" if rng.random() < 0.35 else "task", "title": title, "description": description}
        if assignable and rng.random() < 0.8:
            draft["assignee"] = rng.choice(assignable)
        status = rng.choices(["new", "in_progress", "done"], [3, 2, 5])[0]
        count = round(rng.triangular(0, 2 * args.tags_per_ticket, args.tags_per_ticket))
        pool = local_tags[key] + company
        tags = rng.sample(pool, k=min(count, len(pool)))
        jobs.append((project_ids[key], draft, status, tags))
    builder.tickets(jobs, "reference")
    total_tags = sum(len(job[3]) for job in jobs)
    minutes = (time.monotonic() - started) / 60
    print(f"done in {minutes:.1f} minutes: {accounts_n} accounts, {projects_n} projects, {tickets_n} tickets, "
          f"{args.company_tags + projects_n * args.project_tags} tags, {total_tags} ticket tag assignments.")
    seed_reference_content(args, admin, builder)


# ---------------------------------------------------------------------- wiki pages and requirements of the reference set

WIKI_TITLE_WORDS = ["Leitfaden", "Anleitung", "Hinweise", "Checkliste", "Ablauf", "Uebersicht", "Regeln", "Notizen"]


def reference_doc(rng: random.Random, serial: int, marker: str, sentences: int) -> dict:
    """A wiki document of one to three short sections from the synthetic vocabulary and a rare marker word."""
    blocks = []
    for section in range(rng.randint(1, 3)):
        blocks.append(("h", f"{zipf_word(rng).capitalize()} {rng.choice(QUALIFIERS)}"))
        text = " ".join(f"Die {zipf_word(rng)} {rng.choice(VERBS)} {rng.choice(QUALIFIERS)}, betroffen ist {rng.choice(COMMON_WORDS)} {zipf_word(rng)}."
                        for _ in range(rng.randint(1, sentences)))
        if section == 0:
            text += f" Merkmal {marker}{serial:06d}."
        blocks.append(("p", text))
    return _wiki_doc(*blocks)


def wiki_title(rng: random.Random) -> str:
    return f"{rng.choice(WIKI_TITLE_WORDS)} {zipf_word(rng)} {rng.choice(QUALIFIERS)}"[:200]


class ContentBuilder:
    """Creates the wiki pages and requirements of the reference set through the public API, each project in one thread."""

    def __init__(self, builder: Builder):
        self.builder = builder
        self.counts = {"pages": 0, "english": 0, "drafts": 0, "unpublished": 0, "archived": 0,
                       "requirements": 0, "criteria": 0, "review": 0, "approved": 0, "revised": 0}
        self.lock = threading.Lock()

    def count(self, name: str, n: int = 1) -> None:
        with self.lock:
            self.counts[name] += n

    def wiki(self, key: str, project: str, pages: int, seed: int) -> None:
        """A page tree of at most four levels: ten roots, the other pages below an earlier one. About a third of the pages
        has a published English version, about one in eight an open draft after the publication, one in twenty was never
        published and one in twenty of the pages without children is archived at the end."""
        client = self.builder.worker()
        rng = random.Random(seed)
        depth: dict[str, int] = {}
        children: dict[str, int] = {}
        published: list[str] = []
        for index in range(pages):
            parents = [page for page in published if depth[page] < 4]
            parent = None if index < 10 or not parents else rng.choice(parents)
            serial = seed * 1000 + index
            created = client.call("POST", f"/wiki/projects/{project}/pages",
                                  {"title": wiki_title(rng), "parentId": parent, "content": reference_doc(rng, serial, "w", 4), "language": "de"})
            page = created.body["id"]
            depth[page] = 1 if parent is None else depth[parent] + 1
            children[page] = 0
            if parent is not None:
                children[parent] += 1
            self.count("pages")
            if index >= 10 and rng.random() < 0.05:
                self.count("unpublished")
                continue
            client.call("POST", f"/wiki/pages/{page}/publish", {"revision": 1}, headers={"If-Match": '"1"'})
            published.append(page)
            if rng.random() < 0.125:
                client.call("PUT", f"/wiki/pages/{page}/draft", {"title": wiki_title(rng), "content": reference_doc(rng, serial, "w", 4)},
                            query={"language": "de"}, headers={"If-Match": '"1"'})
                self.count("drafts")
            if rng.random() < 0.33:
                added = client.call("POST", f"/wiki/pages/{page}/languages", {"language": "en"})
                saved = client.call("PUT", f"/wiki/pages/{page}/draft",
                                    {"title": f"Guide {zipf_word(rng)} {rng.choice(['notes', 'steps', 'rules', 'checklist'])}",
                                     "content": reference_doc(rng, serial, "e", 3)},
                                    query={"language": "en"}, headers={"If-Match": added.headers.get("etag")})
                revision = saved.headers.get("etag")
                client.call("POST", f"/wiki/pages/{page}/publish", {"revision": int(revision.strip('W/"'))},
                            query={"language": "en"}, headers={"If-Match": revision})
                self.count("english")
        leaves = [page for page in published if children[page] == 0]
        for page in rng.sample(leaves, k=len(leaves) // 20):
            version = client.call("GET", f"/wiki/pages/{page}", query={"language": "de"}).body["version"]
            client.call("POST", f"/wiki/pages/{page}/archive", {"version": version}, query={"language": "de"})
            self.count("archived")

    def requirement(self, project: str, serial: int, seed: int) -> None:
        """One requirement with one to eight criteria. Three in ten are approved, a third of them changed again into a
        new revision; one in ten waits in review."""
        client = self.builder.worker()
        rng = random.Random(seed)
        title, _ = reference_text(rng, serial)
        criteria = [{"id": None, "text": f"Die {zipf_word(rng)} {rng.choice(VERBS)} {rng.choice(QUALIFIERS)} ({rng.choice(COMMON_WORDS)})."}
                    for _ in range(rng.randint(1, 8))]
        body = {"title": title, "priority": rng.choices(["low", "normal", "high", "critical"], [2, 5, 2, 1])[0],
                "description": reference_doc(rng, serial, "a", 2), "criteria": criteria}
        created = client.call("POST", f"/requirements/projects/{project}/requirements", body)
        path = f"/requirements/{created.body['id']}"
        self.count("requirements")
        self.count("criteria", len(criteria))
        roll = rng.random()
        if roll < 0.4:
            submitted = client.call("POST", f"{path}/submit", headers={"If-Match": created.headers.get("etag")})
            if roll < 0.1:
                self.count("review")
                return
            approved = client.call("POST", f"{path}/approve", {"revision": 1}, headers={"If-Match": submitted.headers.get("etag")})
            self.count("approved")
            if rng.random() < 1 / 3:
                again, _ = reference_text(rng, serial)
                client.call("PATCH", path, {"title": again}, headers={"If-Match": approved.headers.get("etag")})
                self.count("revised")


def seed_reference_content(args, admin: Client, builder: Builder) -> None:
    """Part of TASK-104 (DEC-134, rule 4): wiki pages and requirements in the reference projects, with the rights of the
    three reference groups. Runs after the tickets or alone on an existing reference set (profile reference-content)."""
    started = time.monotonic()
    names = [f"ref{i:03d}" for i in range(1, args.accounts + 1)]
    directory = {entry["username"]: entry["id"] for entry in admin.call("GET", "/directory/accounts").body}
    groups = {item["name"] for item in admin.call("GET", "/permissions/groups").body}
    if "Referenz Wiki Verwaltung" in groups:
        raise SystemExit("the wiki pages and requirements of the reference set exist already")
    ids = [directory[name] for name in names]
    third = max(1, len(ids) // 3)
    full, edit, read = ids[:third], ids[third:2 * third], ids[2 * third:]
    admin_id = directory[args.admin]
    print("wiki and requirement rights")
    everything = ["title", "description", "criteria", "priority", "owner"]
    builder.group(GroupSpec("Referenz Wiki Verwaltung", WIKI_ACTIONS_FULL, [], []), [admin_id] + full)
    builder.group(GroupSpec("Referenz Wiki Bearbeitung", WIKI_ACTIONS_EDIT, [], []), edit)
    builder.group(GroupSpec("Referenz Wiki Lesen", WIKI_ACTIONS_READ, [], []), read)
    builder.group(GroupSpec("Referenz Anforderungen Verwaltung", REQUIREMENT_ACTIONS, everything, everything, "requirement"), [admin_id] + full)
    builder.group(GroupSpec("Referenz Anforderungen Bearbeitung", ["requirement.read", "requirement.edit"], everything,
                            ["title", "description", "criteria", "priority"], "requirement"), edit)
    builder.group(GroupSpec("Referenz Anforderungen Lesen ohne Beschreibung", ["requirement.read"], ["title", "criteria", "priority", "owner"], [],
                            "requirement"), read)
    projects = sorted((item for item in admin.call("GET", "/projects").body if item["key"].startswith("R")), key=lambda item: item["key"])
    if not projects:
        raise SystemExit("no reference projects; create the reference set first")
    content = ContentBuilder(builder)
    pages_each = max(1, args.wiki_pages // len(projects))
    print(f"{pages_each * len(projects)} wiki pages")
    with concurrent.futures.ThreadPoolExecutor(builder.workers) as pool:
        for future in [pool.submit(content.wiki, item["key"], item["id"], pages_each, 104000 + index) for index, item in enumerate(projects)]:
            future.result()
    print(f"  {content.counts}")
    print(f"{args.requirements} requirements")
    with concurrent.futures.ThreadPoolExecutor(builder.workers) as pool:
        futures = [pool.submit(content.requirement, projects[serial % len(projects)]["id"], serial, 204000 + serial)
                   for serial in range(args.requirements)]
        for done, future in enumerate(concurrent.futures.as_completed(futures), start=1):
            future.result()
            if done % 2000 == 0:
                print(f"  {done}/{len(futures)} requirements", flush=True)
    minutes = (time.monotonic() - started) / 60
    print(f"wiki pages and requirements done in {minutes:.1f} minutes: {content.counts}")
    results = os.environ.get("TASK_MANAGER_RESULTS", "results")
    os.makedirs(results, exist_ok=True)
    with open(os.path.join(results, "reference-content.json"), "w") as out:
        json.dump({"minutes": round(minutes, 1), **content.counts}, out, indent=2)


# ---------------------------------------------------------------------- checks of the presentation data set

def parse_instant(text: str) -> datetime.datetime:
    """Reads an ISO 8601 instant from the API, for example 2026-10-22T06:35:12.123456789Z, as an aware UTC time.

    Python before 3.11 accepts neither the Z nor more than six fraction digits, so both are normalized first. Digits
    beyond microseconds are cut off; for a duration in hours they do not matter."""
    head, sep, tail = text.strip().partition(".")
    zone = ""
    if sep:
        digits = ""
        for position, char in enumerate(tail):
            if not char.isdigit():
                zone = tail[position:]
                break
            digits += char
        text = f"{head}.{digits[:6].ljust(6, '0')}{zone}"
    if text.endswith("Z"):
        text = text[:-1] + "+00:00"
    value = datetime.datetime.fromisoformat(text)
    if value.tzinfo is None:
        raise ValueError(f"instant without time zone: {text}")
    return value.astimezone(datetime.timezone.utc)


def hours_left(expires_at: str, now: datetime.datetime) -> float:
    """Remaining session time in hours, computed entirely in UTC so that the local zone and daylight saving play no role."""
    return (parse_instant(expires_at) - now).total_seconds() / 3600


def verify(args) -> None:
    """Checks the presentation data set the way a person would see it; used by the image check in CI.

    With --save the session of anna is kept in a file, with --resume that session is used again after a restart:
    it must still be valid and keep its fixed end."""
    password = demo_password()
    failures: list[str] = []

    def check(condition: bool, text: str) -> None:
        print(("ok      " if condition else "FAILED  ") + text)
        if not condition:
            failures.append(text)

    if args.resume:
        with open(args.resume) as saved:
            state = json.load(saved)
        anna = Client(args.url)
        anna.cookies, anna.csrf = state["cookies"], state["csrf"]
        session = anna.call("GET", "/session").body
        check(session.get("authenticated") is True, "session of anna is still valid after the restart")
        same = "expiresAt" in session and parse_instant(session["expiresAt"]) == parse_instant(state["expiresAt"])
        check(same, f"fixed end unchanged ({state['expiresAt']} before, {session.get('expiresAt')} after)")
        keys = sorted(p["key"] for p in anna.call("GET", "/projects").body)
        check(keys == ["APP", "HELP", "WEB"], f"data kept, anna sees {keys}")
        if "attachment" in state:
            kept = anna.call("GET", state["attachment"]["path"], as_bytes=True, expect=None)
            check(kept.status == 200 and hashlib.sha256(kept.body).hexdigest() == state["attachment"]["sha256"],
                  "the attachment is still there after the restart, byte for byte")
    else:
        # The example logo (TASK-152): before any login, the login page gets exactly the PNG of tools/demo/demo-logo.png.
        visitor = Client(args.url)
        public = visitor.call("GET", "/appearance/public", expect=None)
        logo_url = public.body.get("logoUrl") if public.status == 200 and isinstance(public.body, dict) else None
        check(isinstance(logo_url, str), f"the login page names a logo ({logo_url})")
        if isinstance(logo_url, str):
            shown = visitor.call("GET", "/appearance/public/logo", as_bytes=True, expect=None)
            check(shown.status == 200 and shown.body == demo_logo() and shown.headers.get("content-type", "").startswith("image/png"),
                  "the logo before the login is the example logo, byte for byte")
        anna = Client(args.url)
        session = anna.login("anna", password)
        hours = hours_left(session["expiresAt"], datetime.datetime.now(datetime.timezone.utc))
        check(23.5 < hours <= 24.01, f"session ends after the default of 24 hours ({hours:.2f} h left)")
        keys = sorted(p["key"] for p in anna.call("GET", "/projects").body)
        check(keys == ["APP", "HELP", "WEB"], f"anna sees her three projects {keys}")

        carla = Client(args.url)
        carla.login("carla", password)
        projects = carla.call("GET", "/projects").body
        check([p["key"] for p in projects] == ["WEB"], "carla sees only WEB")
        web = projects[0]["id"]
        ticket = carla.call("GET", f"/projects/{web}/tickets", query={"limit": 50}).body[0]
        check(sorted(ticket["fields"]) == ["status", "title", "type"], f"carla reads no description or assignee {sorted(ticket['fields'])}")
        check(ticket["writableFields"] == [], "carla may change no field")
        refused = carla.call("PATCH", f"/projects/{web}/tickets/{ticket['number']}", {"title": "Versuch"},
                             headers={"If-Match": f'"{ticket["version"]}"'}, expect=None)
        check(refused.status == 403, f"a change by carla is refused ({refused.status})")
        hits = carla.call("GET", "/search/tickets", query={"q": "Drucker"}).body
        check(hits["total"] == 0, "carla does not find the HELP ticket about the printer")

        david = Client(args.url)
        david.login("david", password)
        hits = david.call("GET", "/search/tickets", query={"q": "Drucker"}).body
        check(hits["total"] >= 1 and all(h["key"].startswith("HELP-") for h in hits["items"]), "david finds the printer ticket in HELP")
        hits = david.call("GET", "/search/tickets", query={"q": "Startseite"}).body
        check(hits["total"] == 0, "david finds nothing from WEB")

        ben = Client(args.url)
        ben.login("ben", password)
        first = ben.call("GET", "/projects").body[0]["id"]
        current = ben.call("GET", f"/projects/{first}/tickets", query={"limit": 1}).body[0]
        path = f"/projects/{first}/tickets/{current['number']}"
        etag = ben.call("GET", path).headers["etag"]
        changed = ben.call("PATCH", path, {"title": current["fields"]["title"] + " (geprüft)"}, headers={"If-Match": etag}, expect=None)
        check(changed.status == 200, "ben changes a ticket")
        stale = ben.call("PATCH", path, {"title": "Veraltete Fassung"}, headers={"If-Match": etag}, expect=None)
        check(stale.status in (409, 412), f"an outdated change is a conflict ({stale.status})")
        found = ben.call("GET", "/search/tickets", query={"q": "geprüft"}).body
        check(any(h["key"] == current["key"] for h in found["items"]), "the search finds the new title right away")

        # Attachments (TASK-051): the same bytes come back, programs are refused, a reader without the field is refused.
        content = ("Synthetischer Prüfbericht für die Vorführung.\n" * 50).encode()
        added = ben.call("POST", f"{path}/attachments", content=content, query={"name": "Prüfbericht.txt"},
                         headers={"Content-Type": "application/octet-stream"}, expect=None)
        check(added.status == 201, f"ben attaches a file ({added.status})")
        attachment = added.body if isinstance(added.body, dict) else {}
        digest = hashlib.sha256(content).hexdigest()
        check(attachment.get("sha256") == digest and attachment.get("size") == len(content), "the server names the size and checksum of the file")
        saved = ben.call("GET", f"{path}/attachments/{attachment.get('id')}", as_bytes=True, expect=None)
        check(saved.status == 200 and saved.body == content, "the download returns exactly the same bytes")
        check("attachment" in saved.headers.get("content-disposition", "") and saved.headers.get("x-content-type-options") == "nosniff",
              "the download is a file to save, never shown by the browser")
        blocked = ben.call("POST", f"{path}/attachments", content=b"MZ", query={"name": "tool.exe"},
                           headers={"Content-Type": "application/octet-stream"}, expect=None)
        check(blocked.status == 415, f"a program is refused ({blocked.status})")
        unseen = carla.call("GET", f"/projects/{web}/tickets/{ticket['number']}/attachments", expect=None)
        check(unseen.status == 403, f"carla has no read rule for attachments ({unseen.status})")

        # Internal notes (TASK-192): the author changes the own note, others see it unchanged, a person without the read rule of the
        # field and the portal account of the customer get the answer of an unknown ticket and never see the text.
        written = ben.call("POST", f"{path}/comments", {"body": "Prüfnotiz für die Vorführung"}, expect=None)
        check(written.status == 201 and isinstance(written.body, dict), f"ben writes an internal note ({written.status})")
        note = written.body if isinstance(written.body, dict) else {}
        edited = ben.call("PUT", f"{path}/comments/{note.get('id')}", {"body": "Prüfnotiz geändert"}, headers={"If-Match": '"1"'}, expect=None)
        check(edited.status == 200 and isinstance(edited.body, dict) and edited.body.get("edited") is True, f"the author changes the own note ({edited.status})")
        listed = ben.call("GET", f"{path}/comments").body
        check(isinstance(listed, dict) and listed.get("writable") is True and any(c["body"] == "Prüfnotiz geändert" and c["own"] for c in listed["comments"]),
              "the list shows the changed note as an own note")
        history = ben.call("GET", f"{path}/history").body
        check(not any("Prüfnotiz" in json.dumps(entry) for entry in history), "the ticket history never carries the text of a note")
        hidden = carla.call("GET", f"/projects/{web}/tickets/{ticket['number']}/comments", expect=None)
        check(hidden.status == 404, f"carla has no read rule for notes ({hidden.status})")
        help_project = next(p["id"] for p in anna.call("GET", "/projects").body if p["key"] == "HELP")
        seeded = anna.call("GET", f"/projects/{help_project}/tickets/1/comments").body
        check(isinstance(seeded, dict) and [c["body"] for c in seeded["comments"]] == DEMO_NOTES, "anna sees the two example notes at HELP-1")
        lea = Client(args.url)
        lea.login(DEMO_PORTAL[0][0], password)
        closed = lea.call("GET", f"/projects/{help_project}/tickets/1/comments", expect=None)
        check(closed.status == 404, f"the portal account of the customer cannot reach the notes ({closed.status})")
        conversation = lea.call("GET", f"/portal/projects/{help_project}/tickets/1/conversation", expect=None)
        check(conversation.status == 200 and not any(text[:30] in json.dumps(conversation.body) for text in DEMO_NOTES),
              "the portal conversation shows no text of a note")

        # Git (TASK-113, TASK-115 F5): the two instances without application, the example links of tools/demo/git-examples.sql
        # at WEB-1 and ANF-1 only with kind and reason as long as anna has no connection, their history entries with the
        # kind only, and nothing of them for carla, who cannot see HELP, nor for david, who reads ANF-1 without the field git.
        admin = admin_client(args)
        configured = sorted((p["kind"], p["name"], p["baseUrl"], p["clientId"], p["secretSet"])
                            for p in admin.call("GET", "/git/admin/providers").body)
        check(configured == [("github", "GitHub.com", "https://github.com", GIT_CLIENT_PLACEHOLDER, False),
                             ("gitlab_com", "GitLab.com", "https://gitlab.com", GIT_CLIENT_PLACEHOLDER, False)],
              f"the administration shows both instances with the placeholder and without secret {configured}")
        instances = anna.call("GET", "/git/providers").body
        check(sorted((i["kind"], i["name"], i["connection"]) for i in instances) == [("github", "GitHub.com", "none"), ("gitlab_com", "GitLab.com", "none")],
              f"anna sees the instances GitHub.com and GitLab.com without connection {[(i['name'], i['connection']) for i in instances]}")
        refused = [anna.call("POST", f"/git/providers/{i['id']}/connect", expect=None) for i in instances]
        check(len(refused) == 2 and all(r.status == 409 and isinstance(r.body, dict) and r.body.get("code") == "git.provider_incomplete" for r in refused),
              "connecting either instance waits for a registered application (git.provider_incomplete)")

        def placeholders(body: dict) -> bool:
            return all(not link["available"] and link["reason"] == "git.not_connected" and isinstance(link["key"], str)
                       and all(link[name] is None for name in ("providerId", "providerName", "providerKind", "linkedAt", "linkedBy",
                                                               "repository", "commit", "change", "url"))
                       for link in body["links"])

        def git_history(entries) -> list[str]:
            items = entries["items"] if isinstance(entries, dict) else entries
            return sorted(change["to"] or change["from"] for entry in items for change in entry.get("changes", []) if change.get("field") == "git")

        links = anna.call("GET", f"/projects/{web}/tickets/1/git").body
        shown = sorted(link["kind"] for link in links["links"])
        check(links["readable"] and len(links["links"]) == 3 and shown == ["commit", "pull_request", "repository"],
              f"WEB-1 has exactly the three example links {shown}")
        check(placeholders(links), "without a connection the links of WEB-1 show kind and reason only, no Git data")
        named = git_history(anna.call("GET", f"/projects/{web}/tickets/1/history").body)
        check(named == ["commit", "pull_request", "repository"], f"the history of WEB-1 names the three kinds only {named}")
        hidden = carla.call("GET", f"/projects/{web}/tickets/1/git").body
        check(not hidden["readable"] and hidden["links"] == [], "carla without the read rule for git sees no link at WEB-1")
        check(git_history(carla.call("GET", f"/projects/{web}/tickets/1/history").body) == [], "carla sees no Git entry in the history of WEB-1")

        help_id = next(p["id"] for p in anna.call("GET", "/projects").body if p["key"] == "HELP")
        # Relations (TASK-193): HELP-1 blocks HELP-2, is related to HELP-3 and linked with one wiki page; the other side shows the same,
        # and carla, who cannot see HELP, gets no answer about it.
        side = anna.call("GET", f"/relations/projects/{help_id}/tickets/1").body
        kinds = sorted((item["direction"], item["ticket"]["key"]) for item in side["relations"])
        check(side["read"] and kinds == [("blocks", "HELP-2"), ("related", "HELP-3")] and len(side["pages"]) == 1,
              f"HELP-1 blocks HELP-2, is related to HELP-3 and has one wiki page {kinds}")
        back = anna.call("GET", f"/relations/projects/{help_id}/tickets/2").body
        check([(item["direction"], item["ticket"]["key"]) for item in back["relations"]] == [("blocked_by", "HELP-1")],
              f"HELP-2 shows the blocker the other way round {[(item['direction'], item['ticket']['key']) for item in back['relations']]}")
        hidden_relations = carla.call("GET", f"/relations/projects/{help_id}/tickets/1", expect=None)
        check(hidden_relations.status == 404, f"carla cannot see the relations of HELP-1 ({hidden_relations.status})")
        listed = anna.call("GET", f"/requirements/projects/{help_id}/requirements").body
        first = next((item for item in (listed["items"] if isinstance(listed, dict) else listed) if item["number"] == 1), None)
        check(first is not None, "anna finds ANF-1 in HELP")
        if first is not None:
            requirement = f"/requirements/{first['id']}"
            links = anna.call("GET", f"{requirement}/git").body
            shown = sorted(link["kind"] for link in links["links"])
            check(links["readable"] and len(links["links"]) == 2 and shown == ["commit", "merge_request"],
                  f"ANF-1 has exactly the two example links {shown}")
            check(placeholders(links), "without a connection the links of ANF-1 show kind and reason only, no Git data")
            events = anna.call("GET", f"{requirement}/history").body["events"]
            named = sorted(e["to"] for e in events if e["kind"] == "git_linked")
            check(named == ["commit", "merge_request"], f"the history of ANF-1 names the two kinds only {named}")
            unseen = carla.call("GET", f"{requirement}/git", expect=None)
            check(unseen.status == 404, f"carla cannot reach ANF-1 in HELP ({unseen.status})")
            reader = david.call("GET", f"{requirement}/git").body
            check(not reader["readable"] and not reader["writable"] and reader["links"] == [],
                  "david reads ANF-1 without the field git and sees no link")
            events = david.call("GET", f"{requirement}/history").body["events"]
            check(not any(e["kind"] in ("git_linked", "git_unlinked") for e in events), "david sees no Git entry in the history of ANF-1")

        if args.save:
            with open(args.save, "w") as out:
                json.dump({"cookies": anna.cookies, "csrf": anna.csrf, "expiresAt": session["expiresAt"],
                           "attachment": {"path": f"{path}/attachments/{attachment.get('id')}", "sha256": digest}}, out)
    if failures:
        raise SystemExit(f"{len(failures)} checks failed")
    print("all checks passed")


# ---------------------------------------------------------------------- measurement

# Shares of OPERATIONS.md. Time booking (10) and wiki editing do not take part; the remaining shares are scaled up.
# The complex search is split: most cases are built from a ticket the person can see, so that text, projects, status,
# type and tags fit together and at least that ticket matches; the rest combines random filters and mostly finds
# nothing, which is the cheap selective case and is reported on its own.
# TASK-104 (DEC-134, rule 5) adds the wiki share of OPERATIONS.md (5) as reading of pages and the searches over wiki pages
# and requirements, the overview "Alle" and the quick search with a key; the classes of TASK-031 keep their shares.
MIX = {
    "Ticketliste": 20.0,
    "Ticketdetail": 25.0,
    "Ticketänderung": 15.0,
    "Suche Kennung": 3.0,
    "Suche ein Wort": 4.0,
    "Suche zwei Wörter": 3.0,
    "Suche häufiger Begriff": 3.0,
    "Suche kurzer Präfix": 2.0,
    "Suche ohne Treffer": 2.0,
    "Suche mit Filtern": 4.0,
    "Komplexe Suche mit Treffern": 1.5,
    "Komplexe Suche selektiv": 0.5,
    "Tagvorschlag": 2.0,
    "Wikiseite lesen": 5.0,
    "Wiki ein Wort": 1.5,
    "Wiki Entwürfe": 0.5,
    "Anforderung ein Wort": 1.0,
    "Anforderung Kennung": 0.5,
    "Anforderung mit Filtern": 0.5,
    "Übersicht Alle": 2.0,
    "Schnellsuche mit Kennung": 1.0,
}
# One ticket change yields two values: the save alone (the PATCH, compared with the 1 s for a regular save in
# OPERATIONS.md) and the whole action of reading the current version and saving, which has no target of its own.
# The search targets are those of TASK-104 rule 6 (part of OPEN-014): a key and suggestions at most 200 ms, a regular
# search with its first page at most 500 ms, a complex search and the overview at most 1 s, each as p95 on the server.
TARGETS_MS = {
    "Ticketliste": 500, "Ticketdetail": 500, "Ticketänderung Speichern": 1000, "Ticketänderung gesamt": None,
    "Suche Kennung": 200, "Suche ein Wort": 500, "Suche zwei Wörter": 500, "Suche häufiger Begriff": 500,
    "Suche kurzer Präfix": 500, "Suche ohne Treffer": 500, "Suche mit Filtern": 500,
    "Komplexe Suche mit Treffern": 1000, "Komplexe Suche selektiv": 1000, "Tagvorschlag": 200,
    "Wikiseite lesen": 500, "Wiki ein Wort": 500, "Wiki Entwürfe": 500, "Anforderung ein Wort": 500, "Anforderung Kennung": 200,
    "Anforderung mit Filtern": 500, "Übersicht Alle": 1000, "Schnellsuche mit Kennung": 200,
}

# The T15 profile (TASK-134, DEC-164) adds to the internal sessions the shares of OPERATIONS.md that the first measurement did
# not have: time booking (10) and wiki editing (5). The classes of MIX keep their relation to each other and share the other 85.
T15_EXTRA_MIX = {"Zeitbuchung": 10.0, "Wiki bearbeiten": 5.0}
T15_MIX = {kind: share * (100.0 - sum(T15_EXTRA_MIX.values())) / sum(MIX.values()) for kind, share in MIX.items()} | T15_EXTRA_MIX
# Portal sessions read the requests of their organization and answer in the conversation.
PORTAL_MIX = {"Portal Liste": 40.0, "Portal Detail": 30.0, "Portal Aktivität": 15.0, "Portal Antwort": 15.0}
# Targets: regular storing and the portal lists like the ticket classes; the mail share is the processing time of OPERATIONS.md
# (p95 up to 120 seconds from the mail on the server to the finished entry, polling of the fetch included).
# The escalation job is the stage that the recurring task sla.watch stores after its due time (OPERATIONS.md: p95 up to 120 seconds
# after the due time; the task runs once a minute, so its interval is part of what the value shows). Both targets were 60 seconds
# until Holger raised them on 22 December 2026 (TASK-169, decisions 16 and 17): the interval of 60 seconds alone puts the value at
# about 57 to 61 seconds, so the old target was met by chance (59.1, 53.8, 56.0 and, red, 60.2 seconds over four runs).
TARGETS_T15 = {"Zeitbuchung": 1000, "Wiki bearbeiten": 1000, "Portal Liste": 500, "Portal Detail": 500, "Portal Aktivität": 500,
               "Portal Antwort": 1000, "Mailverarbeitung": 120000, "SLA Eskalation": 120000}

# The five shares of the load profile in OPERATIONS.md ("Lastprofil"): reading and lists, search and filters, changes and answers,
# time booking, wiki editing. Every class of a mix belongs to exactly one of them; a class that is not named here is a search.
CATEGORY_TARGETS = {"read": 45.0, "search": 25.0, "change": 15.0, "time": 10.0, "wiki": 5.0}
CATEGORY_LABELS = {"read": "Lesen und Listen", "search": "Suche und Filter", "change": "Ändern und Antworten", "time": "Zeitbuchung",
                   "wiki": "Wiki bearbeiten"}
_CATEGORY_OF = {"Ticketliste": "read", "Ticketdetail": "read", "Wikiseite lesen": "read", "Portal Liste": "read",
                "Portal Detail": "read", "Portal Aktivität": "read", "Ticketänderung": "change", "Ticketänderung Speichern": "change",
                "Portal Antwort": "change", "Zeitbuchung": "time", "Wiki bearbeiten": "wiki"}
# Measured values that are no action of a session: the second value of a ticket change, the mails and the escalation stages.
NOT_AN_ACTION = ("Ticketänderung gesamt", "Mailverarbeitung", "SLA Eskalation")
# Classes whose answer must show something for the person (an empty view is no valid value) or, for the last one, nothing.
MUST_FIND = frozenset({"Suche Kennung", "Suche häufiger Begriff", "Suche kurzer Präfix", "Komplexe Suche mit Treffern",
                       "Anforderung Kennung", "Übersicht Alle", "Schnellsuche mit Kennung"})
MUST_NOT_FIND = frozenset({"Suche ohne Treffer"})
# Classes that search for one key: the hit must be that object, not any hit (TASK-169, H7).
IDENTITY = frozenset({"Suche Kennung", "Anforderung Kennung", "Schnellsuche mit Kennung"})
# The texts typed into the tag suggestion. The reference stock names its company tags "bereich 0001" and so on, so each of them
# matches a tag; a text that could never match would be an empty view in every answer (TASK-169, H7).
TAG_QUERIES = ("ber", "bere", "bereich 0", "bereich 00")
# Free searches may find nothing in one answer, but a class in which most answers are empty measures an empty projection
# (TASK-168, review H4): they must find something in at least Rules.free_hit_share of their valid answers.
FREE_SEARCH = frozenset({"Suche ein Wort", "Suche zwei Wörter", "Wiki ein Wort", "Wiki Entwürfe", "Anforderung ein Wort"})
# Classes in which a version conflict is an expected business refusal.
CONFLICT_KINDS = ("Ticketänderung", "Wiki bearbeiten")


@dataclass
class Sample:
    kind: str
    ms: float
    outcome: str  # ok, rejected (expected business refusal such as a version conflict), empty (200 without the expected content), unclear or error
    hits: int | None = None  # total of a search answer
    session: str | None = None  # the session that measured it: ref001, portal001; none for the mails and the escalation stages


@dataclass(frozen=True)
class Rules:
    """What makes a measurement pass (TASK-168, DEC-198, after F2 of the Codex review of TASK-134). The defaults are those of the
    full run; the smoke and medium profiles of the workflow loosen the counts and the mix, never the targets."""
    min_values: int = 3            # valid values per class, at least
    min_share: float = 0.3         # and this share of the count the plan expects for the class
    error_limit: float = 0.005     # technical errors of all actions (OPERATIONS.md: under 0.5 percent)
    class_error_limit: float = 0.05  # one class with more technical errors is broken, however few the others are
    rejected_limit: float = 0.10   # expected refusals (conflicts) of one class
    mix_tolerance: float = 0.2     # relative deviation of a share of the mix, with a floor of mix_floor percentage points
    mix_floor: float = 2.0
    coverage_expected: float = 12.0  # a session must show a valid value of every class it should have done about this often
    no_values_below: float = 0.0   # a class without any value is excused when the plan expects fewer actions (short runs only)
    free_hit_share: float = 0.5    # free searches: this share of the valid answers must show at least one hit


@dataclass
class UserState:
    client: Client
    projects: list[dict] = field(default_factory=list)
    tickets: dict[str, list[int]] = field(default_factory=dict)
    tags: list[str] = field(default_factory=list)
    cases: list[dict] = field(default_factory=list)
    can_edit: bool = False
    wiki: bool = False
    wiki_drafts: bool = False
    pages: list[str] = field(default_factory=list)
    requirements: dict[str, int] = field(default_factory=dict)
    time_projects: list[str] = field(default_factory=list)  # projects where the person may book time
    wiki_edit: bool = False


@dataclass
class PortalState:
    client: Client
    project: str = ""
    numbers: list[int] = field(default_factory=list)
    # The fewest rows the activity of the portal must show: 1 once the organization has an entry in a conversation (seen at the
    # start, or written by this session), else 0 (TASK-169, H7).
    activity_rows: int = 0


def prepare_user(base: str, username: str, password: str) -> UserState:
    client = Client(base)
    client.login(username, password)
    state = UserState(client)
    state.projects = client.call("GET", "/projects").body
    for project in state.projects:
        listed = client.call("GET", f"/projects/{project['id']}/tickets", query={"limit": 50}).body
        if not listed:
            raise SystemExit(f"{username} sees no ticket in the project {project['key']}; the reference stock is incomplete (TASK-168, F2)")
        state.tickets[project["id"]] = [t["number"] for t in listed]
        # The detail of a listed ticket must open in every project, not only in the first (F2): a project that answers
        # with an error would otherwise show up as errors in the middle of the run.
        probe = client.call("GET", f"/projects/{project['id']}/tickets/{listed[0]['number']}", expect=None)
        if probe.status != 200 or not isinstance(probe.body, dict) or probe.body.get("number") != listed[0]["number"]:
            raise SystemExit(f"{username} cannot open ticket {project['key']}-{listed[0]['number']} that the list shows (status {probe.status})")
        catalog = client.call("GET", f"/projects/{project['id']}/catalog/tags", query={"limit": 50}).body
        state.tags.extend(tag["id"] for tag in catalog)
        # Visible tickets with tags are the starting points of complex searches that must find something.
        offset = random.Random(username + project["id"]).randrange(0, 1000)
        found = client.call("GET", "/search/tickets", query={"project": [project["id"]], "limit": 50, "offset": offset}).body
        for hit in found["items"]:
            fields = hit.get("fields", {})
            if hit.get("tags") and fields.get("title") and fields.get("status") and fields.get("type"):
                state.cases.append({"project": hit["projectId"], "title": fields["title"], "status": fields["status"],
                                    "type": fields["type"], "tags": [tag["id"] for tag in hit["tags"]]})
    state.tags.extend(tag["id"] for tag in client.call("GET", "/tags", query={"limit": 50}).body)
    first = state.projects[0]["id"]
    sample = client.call("GET", f"/projects/{first}/tickets/{state.tickets[first][0]}").body
    state.can_edit = "title" in sample.get("writableFields", [])
    # The areas of the person come from the overview itself: an area without a right is null.
    overview = client.call("GET", "/search/all", query={"q": "xqprobe"}).body
    state.wiki = overview["wiki"] is not None
    if state.wiki:
        state.wiki_drafts = client.call("GET", "/search/wiki", query={"drafts": "true", "limit": 1}, expect=None).status == 200
        for word in TOPIC_WORDS[:5]:
            found = client.call("GET", "/search/wiki", query={"q": word, "limit": 50}).body
            state.pages.extend(hit["id"] for hit in found["items"])
    if overview["requirements"] is not None:
        # The highest number per project, from the list without text that starts with the newest.
        for project in state.projects:
            found = client.call("GET", "/search/requirements", query={"project": [project["id"]], "limit": 1}).body
            if found["items"]:
                state.requirements[project["id"]] = found["items"][0]["number"]
    state.time_projects = [entry["projectId"] for entry in client.call("GET", "/time/projects").body if entry["access"].get("book")]
    if state.pages:
        probe = client.call("GET", f"/wiki/pages/{state.pages[0]}", query={"language": "de"}, expect=None)
        state.wiki_edit = probe.status == 200 and bool(probe.body.get("access", {}).get("edit"))
    return state


def prepare_portal(base: str, username: str, password: str) -> PortalState:
    client = Client(base)
    client.login(username, password)
    projects = client.call("GET", "/portal/projects").body
    state = PortalState(client, project=projects[0]["id"])
    listed = client.call("GET", f"/portal/projects/{state.project}/tickets", query={"limit": 50}).body
    state.numbers = [ticket["number"] for ticket in listed]
    if not state.numbers:
        raise SystemExit(f"{username} sees no request of the organization; run t15-setup first")
    seen = client.call("GET", f"/portal/projects/{state.project}/activity", expect=None)
    state.activity_rows = 1 if seen.status == 200 and isinstance(seen.body, list) and seen.body else 0
    return state


def run_portal_action(state: PortalState, kind: str, rng: random.Random) -> list[Sample]:
    client = state.client
    number = rng.choice(state.numbers)
    base = f"/portal/projects/{state.project}"
    if kind == "Portal Liste":
        response = client.call("GET", f"{base}/tickets", query={"limit": 50}, expect=None)
    elif kind == "Portal Detail":
        # The page of a request loads the request and its conversation; the value is the time of both.
        detail = client.call("GET", f"{base}/tickets/{number}", expect=None)
        conversation = client.call("GET", f"{base}/tickets/{number}/conversation", expect=None)
        seconds = detail.seconds + conversation.seconds
        for answer in (detail, conversation):
            if outcome_of(kind, answer.status) != "ok":
                return [Sample(kind, seconds * 1000, outcome_of(kind, answer.status))]
        return [Sample(kind, seconds * 1000, classify_portal_detail(detail.body, conversation.body, number))]
    elif kind == "Portal Aktivität":
        response = client.call("GET", f"{base}/activity", expect=None)
    else:
        response = client.call("POST", f"{base}/tickets/{number}/conversation",
                               {"body": f"{zipf_word(rng).capitalize()} {rng.choice(VERBS)} {rng.choice(QUALIFIERS)}."}, expect=None)
    outcome = outcome_of(kind, response.status)
    if outcome == "ok":
        outcome = classify_view(kind, response.body, expected=state.activity_rows if kind == "Portal Aktivität" else None)
    if kind == "Portal Antwort" and outcome == "ok":
        state.activity_rows = 1
    return [Sample(kind, response.seconds * 1000, outcome)]


def complex_case(state: UserState, rng: random.Random) -> dict:
    """Search parameters that fit one visible ticket: a word of its title, its project among up to three, its status
    and type among others, and a part of its own tags. The tags of one ticket come from its project catalog and the
    company catalog only, so every combination is one that exists in the data."""
    case = rng.choice(state.cases)
    others = [p["id"] for p in state.projects if p["id"] != case["project"]]
    projects = [case["project"]] + rng.sample(others, k=min(rng.randint(0, 2), len(others)))
    statuses = sorted({case["status"], rng.choice(["new", "in_progress", "done"])})
    types = sorted({case["type"], rng.choice(["bug", "task"])})
    tags = rng.sample(case["tags"], k=rng.randint(1, min(10, len(case["tags"]))))
    word = case["title"].split()[0].lower()
    return {"q": word, "project": projects, "status": statuses, "type": types, "tag": tags}


def selective_case(state: UserState, rng: random.Random) -> dict:
    """Random projects and up to ten random visible tags; such combinations rarely exist and mostly find nothing."""
    search: dict = {"q": zipf_word(rng),
                    "project": [p["id"] for p in rng.sample(state.projects, k=min(3, len(state.projects)))],
                    "status": ["new", "in_progress"], "type": ["bug", "task"]}
    if state.tags:
        search["tag"] = rng.sample(state.tags, k=min(rng.randint(1, 10), len(state.tags)))
    return search


def outcome_of(kind: str, status: int) -> str:
    """ok, a refusal that the class expects (a version conflict of a changing class) or an error. A right that is missing (403)
    is an error everywhere: the person was chosen because the right is there (TASK-168, F2)."""
    if status in (200, 201, 204):
        return "ok"
    if status in (409, 412) and kind.startswith(CONFLICT_KINDS):
        return "rejected"
    return "error"


def _sought(kind: str, body: object, wanted: str) -> bool:
    """Whether the answer of a search for a key holds exactly the object that was asked for (TASK-169, H7)."""
    if not isinstance(body, dict):
        return False
    if kind == "Schnellsuche mit Kennung":
        direct = body.get("direct")
        return isinstance(direct, dict) and direct.get("key") == wanted
    items = body.get("items")
    if not isinstance(items, list):
        return False
    for item in items:
        if not isinstance(item, dict):
            continue
        if kind == "Suche Kennung" and item.get("key") == wanted:
            return True
        if kind == "Anforderung Kennung" and f"{item.get('projectKey')} {item.get('key')}" == wanted:
            return True
    return False


def classify_view(kind: str, body: object, expected: int | None = None, hits: int | None = None, wanted: str | None = None) -> str:
    """Whether an answer with a success status shows what the class is about: "ok", "empty" (nothing where something must be, a
    value that is no measure of the view) or "error" (a hit where none can be). TASK-168, F2: HTTP 200 with an empty list is
    no valid value. `expected` is the number of the ticket of a detail, or the fewest rows the activity of the portal must
    show; `wanted` is the key a search for a key asked for (TASK-169, H7)."""
    if kind in ("Ticketliste", "Portal Liste"):
        return "ok" if isinstance(body, list) and body else "empty"
    if kind == "Ticketdetail":
        return "ok" if isinstance(body, dict) and body and (expected is None or body.get("number") == expected) else "empty"
    if kind == "Wikiseite lesen":
        return "ok" if isinstance(body, dict) and body else "empty"
    if kind == "Portal Aktivität":
        # Before the person wrote an entry the list may be empty; afterwards it holds that request. Every row names its request.
        if not isinstance(body, list) or len(body) < (expected or 0):
            return "empty"
        well_formed = all(isinstance(row, dict) and isinstance(row.get("number"), int) and not isinstance(row.get("number"), bool)
                          and isinstance(row.get("unread"), bool) for row in body)
        return "ok" if well_formed else "empty"
    if kind == "Tagvorschlag":
        named = isinstance(body, list) and body and all(isinstance(tag, dict) and isinstance(tag.get("name"), str) and tag["name"] for tag in body)
        return "ok" if named else "empty"
    if kind in IDENTITY:
        if wanted is None:
            raise ValueError(f"{kind} is a search for a key: say which key was asked for")
        return "ok" if hits and _sought(kind, body, wanted) else "empty"
    if kind in MUST_FIND:
        return "ok" if hits else "empty"
    if kind in MUST_NOT_FIND:
        return "ok" if hits == 0 else "error"
    return "ok"


def classify_portal_detail(detail: object, conversation: object, expected: int) -> str:
    """The detail of a request in the portal is the request and its conversation. The request must be the asked one; a request
    without an entry has an empty list, which is a valid conversation (TASK-168, F2)."""
    if not (isinstance(detail, dict) and detail.get("number") == expected):
        return "empty"
    return "ok" if isinstance(conversation, list) else "empty"


def run_action(state: UserState, kind: str, rng: random.Random) -> list[Sample]:
    """Runs one action of the mix and returns its measured values; a ticket change yields two."""
    client = state.client
    project = rng.choice(state.projects)
    pid = project["id"]
    number = rng.choice(state.tickets[pid])
    search = None
    if kind == "Ticketliste":
        response = client.call("GET", f"/projects/{pid}/tickets", query={"limit": 50}, expect=None)
    elif kind == "Ticketdetail":
        response = client.call("GET", f"/projects/{pid}/tickets/{number}", expect=None)
    elif kind == "Ticketänderung":
        started = time.perf_counter()
        current = client.call("GET", f"/projects/{pid}/tickets/{number}", expect=None)
        if current.status != 200:
            # Nothing was saved; both values of the action count as failed.
            return [Sample("Ticketänderung Speichern", float("nan"), "error"), Sample("Ticketänderung gesamt", current.seconds * 1000, "error")]
        title = f"{zipf_word(rng).capitalize()} {rng.choice(VERBS)} {rng.choice(QUALIFIERS)}"
        saved = client.call("PATCH", f"/projects/{pid}/tickets/{number}", {"title": title},
                            headers={"If-Match": current.headers.get("etag", "")}, expect=None)
        whole = (time.perf_counter() - started) * 1000
        outcome = outcome_of(kind, saved.status)
        return [Sample("Ticketänderung Speichern", saved.seconds * 1000, outcome), Sample("Ticketänderung gesamt", whole, outcome)]
    elif kind == "Zeitbuchung":
        booked = rng.choice(state.time_projects)
        # A day in the past in UTC: the server refuses the future (date.future) and counts the day in UTC (DEC-122).
        day = (datetime.datetime.now(datetime.timezone.utc) - datetime.timedelta(days=rng.randint(1, 5))).date().isoformat()
        body = {"date": day, "minutes": rng.choice([15, 30, 45, 60, 90]),
                "description": f"{zipf_word(rng).capitalize()} {rng.choice(VERBS)} {rng.choice(QUALIFIERS)}"}
        numbers = state.tickets.get(booked)
        if numbers and rng.random() < 0.8:
            body["ticketNumber"] = rng.choice(numbers)
        response = client.call("POST", f"/time/projects/{booked}/entries", body, expect=None)
    elif kind == "Wiki bearbeiten":
        page = rng.choice(state.pages)
        current = client.call("GET", f"/wiki/pages/{page}", query={"language": "de"}, expect=None)
        if current.status != 200 or not isinstance(current.body.get("draft"), dict):
            return [Sample(kind, float("nan"), "error")]
        draft = current.body["draft"]
        response = client.call("PUT", f"/wiki/pages/{page}/draft",
                               {"title": draft["title"], "content": reference_doc(rng, rng.randrange(10**9), "w", 2)},
                               query={"language": "de"}, headers={"If-Match": current.headers.get("etag", "")}, expect=None)
    elif kind == "Tagvorschlag":
        response = client.call("GET", "/tags", query={"q": rng.choice(TAG_QUERIES), "limit": 10}, expect=None)
    elif kind == "Wikiseite lesen":
        response = client.call("GET", f"/wiki/pages/{rng.choice(state.pages)}", query={"language": rng.choice(["de", "en"])}, expect=None)
    elif kind in ("Wiki ein Wort", "Wiki Entwürfe"):
        search = {"q": zipf_word(rng), "limit": 20, "preferred": "de"}
        if kind == "Wiki Entwürfe":
            search["drafts"] = "true"
        response = client.call("GET", "/search/wiki", query=search, expect=None)
    elif kind.startswith("Anforderung"):
        search = {"limit": 20}
        if kind == "Anforderung Kennung":
            rpid = rng.choice(list(state.requirements))
            key = next(p["key"] for p in state.projects if p["id"] == rpid)
            search["q"] = f"{key} ANF-{rng.randint(1, state.requirements[rpid])}"
        else:
            search["q"] = zipf_word(rng)
        if kind == "Anforderung mit Filtern":
            search["project"] = [rng.choice(list(state.requirements))]
            search["status"] = [rng.choice(["draft", "review", "approved"])]
            search["priority"] = rng.sample(["low", "normal", "high", "critical"], k=2)
        response = client.call("GET", "/search/requirements", query=search, expect=None)
    elif kind == "Übersicht Alle":
        search = {"q": rng.choice([zipf_word(rng), f"{zipf_word(rng)} {rng.choice(VERBS)}", rng.choice(COMMON_WORDS)]), "preferred": "de"}
        response = client.call("GET", "/search/all", query=search, expect=None)
    elif kind == "Schnellsuche mit Kennung":
        # A ticket key or, where the person reads requirements, a requirement key; the answer names the object in "direct".
        search = {"q": f"{project['key']}-{number}", "preferred": "de"}
        if state.requirements and rng.random() < 0.3:
            rpid = rng.choice(list(state.requirements))
            key = next(p["key"] for p in state.projects if p["id"] == rpid)
            search["q"] = f"{key} ANF-{rng.randint(1, state.requirements[rpid])}"
        response = client.call("GET", "/search/all", query=search, expect=None)
    else:
        search = {"limit": 20}
        if kind == "Suche Kennung":
            search["q"] = f"{project['key']}-{number}"
        elif kind == "Suche ein Wort":
            search["q"] = zipf_word(rng)
        elif kind == "Suche zwei Wörter":
            search["q"] = f"{zipf_word(rng)} {rng.choice(VERBS)}"
        elif kind == "Suche häufiger Begriff":
            search["q"] = rng.choice(COMMON_WORDS)
        elif kind == "Suche kurzer Präfix":
            search["q"] = rng.choice(TOPIC_WORDS)[:2]
        elif kind == "Suche ohne Treffer":
            search["q"] = f"xq{rng.randrange(10**6)}"
        elif kind == "Suche mit Filtern":
            search["q"] = zipf_word(rng)
            search["project"] = [pid]
            search["status"] = [rng.choice(["new", "in_progress", "done"])]
        elif kind == "Komplexe Suche mit Treffern":
            search.update(complex_case(state, rng))
        elif kind == "Komplexe Suche selektiv":
            search.update(selective_case(state, rng))
        response = client.call("GET", "/search/tickets", query=search, expect=None)
    hits = None
    outcome = outcome_of(kind, response.status)
    if search is not None and response.status == 200 and isinstance(response.body, dict):
        if kind == "Übersicht Alle":
            hits = sum(area["total"] for area in response.body.values() if isinstance(area, dict) and "total" in area)
        elif kind == "Schnellsuche mit Kennung":
            # The class succeeds only with the direct hit (TASK-104, rule 5); an answer without it is no valid value (TASK-110, H4).
            hits = 0 if response.body.get("direct") is None else 1
        else:
            hits = response.body.get("total")
    if outcome == "ok":
        outcome = classify_view(kind, response.body, expected=number if kind == "Ticketdetail" else None, hits=hits,
                                wanted=search["q"] if kind in IDENTITY else None)
    return [Sample(kind, response.seconds * 1000, outcome, hits)]


def percentile(values: list[float], share: float) -> float:
    ordered = sorted(values)
    if not ordered:
        return float("nan")
    rank = max(0, math.ceil(share * len(ordered)) - 1)
    return ordered[rank]


def machine() -> dict:
    memory = None
    try:
        with open("/proc/meminfo") as info:
            for line in info:
                if line.startswith("MemTotal:"):
                    memory = round(int(line.split()[1]) / 1024 / 1024, 1)
    except OSError:
        pass
    cpu = None
    try:
        with open("/proc/cpuinfo") as info:
            cpu = next((line.split(":", 1)[1].strip() for line in info if line.startswith("model name")), None)
    except OSError:
        pass
    return {"cpus": os.cpu_count(), "cpu": cpu, "memory_gb": memory, "system": platform.platform(), "python": platform.python_version()}


def unavailable_classes(state: UserState) -> dict[str, bool]:
    """The classes a session cannot do for lack of rights or data: a person without write rights does not try to change tickets,
    one who sees no ticket with tags has no complex search with hits, and so on for the wiki, the requirements and time booking."""
    return {"Ticketänderung": not state.can_edit, "Komplexe Suche mit Treffern": not state.cases,
            "Wikiseite lesen": not state.pages, "Wiki ein Wort": not state.wiki, "Wiki Entwürfe": not state.wiki_drafts,
            "Anforderung ein Wort": not state.requirements, "Anforderung Kennung": not state.requirements,
            "Anforderung mit Filtern": not state.requirements, "Zeitbuchung": not state.time_projects,
            "Wiki bearbeiten": not (state.wiki_edit and state.pages)}


def measure(args) -> list[str]:
    """Runs the measurement and writes its result. Returns the problems that stop it from passing (an empty list when it passes);
    the caller turns them into the exit status (TASK-168, F2)."""
    password = demo_password()
    if args.portal_users and not args.t15:
        raise SystemExit("--portal-users belongs to the T15 profile; add --t15")
    rules = Rules(min_values=args.min_values, min_share=args.min_share, mix_tolerance=args.mix_tolerance, coverage_expected=args.coverage_expected,
                  no_values_below=args.no_values_below, free_hit_share=args.min_hit_share)
    mix = T15_MIX if args.t15 else MIX
    targets = targets_for(args)
    internal = args.users - args.portal_users
    # Spread over the whole account list, so that all three reference groups and their field rules take part.
    users = [f"ref{1 + i * args.accounts // internal:03d}" for i in range(internal)]
    portal_names = [f"portal{i + 1:03d}" for i in range(args.portal_users)]
    print(f"preparing {internal} internal and {args.portal_users} portal sessions")
    with concurrent.futures.ThreadPoolExecutor(args.users) as pool:
        futures = [pool.submit(prepare_user, args.url, name, password) for name in users]
        portal_futures = [pool.submit(prepare_portal, args.url, name, password) for name in portal_names]
        states = [future.result() for future in futures]
        portal_states = [future.result() for future in portal_futures]
    admin = Client(args.url)
    admin.login(args.admin, password)
    stock = admin.call("GET", "/search/tickets", query={"limit": 1}).body["total"]
    projects = len(admin.call("GET", "/projects").body)
    accounts = len(admin.call("GET", "/accounts").body)
    pages = admin.call("GET", "/search/wiki", query={"limit": 1}).body["total"]
    drafts = admin.call("GET", "/search/wiki", query={"limit": 1, "drafts": "true"}).body["total"]
    requirements = admin.call("GET", "/search/requirements", query={"limit": 1}).body["total"]
    print(f"stock visible to {args.admin}: {projects} projects, {stock} tickets, {accounts} accounts, {pages} published and "
          f"{drafts} draft wiki versions, {requirements} requirements")

    # The weights of every session: the classes of the profile in their proportions, a session without the right for a class
    # does not do it, and the sessions together reach the five shares of OPERATIONS.md (TASK-168, F1).
    kinds = list(mix)
    eligible = [set(kinds) - {k for k, missing in unavailable_classes(state).items() if missing} for state in states]
    if args.t15:
        wanted = internal_targets(CATEGORY_TARGETS, internal, args.portal_users)
        own_weights, fitted = fit_weights(mix, eligible, wanted)
        print("internal sessions reach " + ", ".join(f"{CATEGORY_LABELS[c]} {fitted[c]:.1f}" for c in CATEGORY_TARGETS) + " percent")
    else:
        wanted = fitted = None
        own_weights = [{k: (mix[k] if k in able else 0.0) for k in kinds} for able in eligible]
    weights_by_session = dict(zip(users, own_weights)) | {name: dict(PORTAL_MIX) for name in portal_names}
    plan = session_plan(weights_by_session, args.duration, args.think)
    expected: dict[str, float] = {}
    for classes in plan.values():
        for kind, count in classes.items():
            expected[kind] = expected.get(kind, 0.0) + count
    expected["Ticketänderung Speichern"] = expected.get("Ticketänderung", 0.0)
    expected["Ticketänderung gesamt"] = expected.get("Ticketänderung", 0.0)

    samples: list[Sample] = []
    actions = [0]
    failures: list[tuple[str, str]] = []
    lock = threading.Lock()
    begin = time.monotonic()
    measure_from = begin + args.warmup
    stop_at = measure_from + args.duration

    def user_loop(index: int, state: UserState) -> None:
        rng = random.Random(1000 + index)
        name = users[index]
        own = [own_weights[index][k] for k in kinds]
        while True:
            pause = rng.expovariate(1 / args.think) if args.think > 0 else 0
            if time.monotonic() + pause >= stop_at:
                return
            time.sleep(pause)
            kind = rng.choices(kinds, own)[0]
            try:
                measured = run_action(state, kind, rng)
            except UnclearOutcome as error:
                measured = [Sample("Ticketänderung Speichern" if kind == "Ticketänderung" else kind, float("nan"), "unclear")]
                print(f"  {kind}: {error}", file=sys.stderr)
            except (OSError, http.client.HTTPException) as error:
                measured = [Sample("Ticketänderung Speichern" if kind == "Ticketänderung" else kind, float("nan"), "error")]
                print(f"  {kind}: {error}", file=sys.stderr)
            if time.monotonic() >= measure_from:
                for sample in measured:
                    sample.session = name
                with lock:
                    samples.extend(measured)
                    actions[0] += 1

    def portal_loop(index: int, state: PortalState) -> None:
        rng = random.Random(5000 + index)
        portal_kinds = list(PORTAL_MIX)
        portal_weights = [PORTAL_MIX[k] for k in portal_kinds]
        while True:
            pause = rng.expovariate(1 / args.think) if args.think > 0 else 0
            if time.monotonic() + pause >= stop_at:
                return
            time.sleep(pause)
            kind = rng.choices(portal_kinds, portal_weights)[0]
            try:
                measured = run_portal_action(state, kind, rng)
            except (UnclearOutcome, OSError, http.client.HTTPException) as error:
                measured = [Sample(kind, float("nan"), "unclear" if isinstance(error, UnclearOutcome) else "error")]
                print(f"  {kind}: {error}", file=sys.stderr)
            if time.monotonic() >= measure_from:
                for sample in measured:
                    sample.session = portal_names[index]
                with lock:
                    samples.extend(measured)
                    actions[0] += 1

    background = {}
    feeder = probe = None
    if args.t15 and args.mails_per_minute > 0:
        feeder = MailFeeder(args, admin)
        expected["Mailverarbeitung"] = max(0.0, (stop_at - measure_from) / 60.0 * args.mails_per_minute)
    if args.t15 and args.sla_probes > 0:
        probe = SlaProbe(args, admin, measure_from, stop_at)
        probe.prepare()
        expected[SLA_CLASS] = 2.0 * args.sla_probes
    print(f"warm up {args.warmup} s, measure {args.duration} s, {args.users} users ({args.portal_users} of them portal), "
          f"think time {args.think} s" + (f", {args.mails_per_minute} mails per minute" if feeder else "")
          + (f", {args.sla_probes} escalation probes" if probe else ""))
    if args.t15:
        background["before"] = background_state(admin)
    bodies = [(f"user {users[i]}", (lambda i=i, s=s: user_loop(i, s))) for i, s in enumerate(states)]
    bodies += [(f"portal {portal_names[i]}", (lambda i=i, s=s: portal_loop(i, s))) for i, s in enumerate(portal_states)]
    if feeder:
        bodies.append(("mail feeder", lambda: feeder.run(stop_at)))
    if probe:
        bodies.append(("escalation probe", probe.run))
    threads = [threading.Thread(target=run_guarded, args=(name, body, failures), daemon=True) for name, body in bodies]
    for thread in threads:
        thread.start()
    for thread in threads:
        thread.join()
    mail = sla = None
    if args.t15:
        background["after"] = background_state(admin)
    if feeder:
        samples.extend(feeder.samples(measure_from))
        mail = feeder.summary(measure_from)
        background["mails"] = {k: v for k, v in mail.items() if k != "raw"}
    if probe:
        sla_values, sla = probe.result()
        samples.extend(sla_values)

    verdict = evaluate(samples, plan=plan, targets=targets, rules=rules, expected=expected, failures=failures,
                       feeder_failures=feeder.failures if feeder else [], mail=mail, sla=sla, t15=args.t15)
    rows, rates, mix_result, gaps, problems = verdict["rows"], verdict["rates"], verdict["mix"], verdict["gaps"], verdict["problems"]
    failures = verdict["failures"]
    total = rates["actions"]
    if args.t15:
        print(f"background: {json.dumps(background, ensure_ascii=False)}")
    result = {
        "started": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime(time.time() - args.duration - args.warmup)),
        "users": args.users, "portal_users": args.portal_users, "profile": "T15" if args.t15 else "TASK-031",
        "mails_per_minute": args.mails_per_minute if args.t15 else None, "background": background or None,
        "think_seconds": args.think, "warmup_seconds": args.warmup, "duration_seconds": args.duration,
        "commit": args.commit, "build": args.build,
        "stock": {"projects": projects, "tickets": stock, "accounts": accounts, "wiki_published": pages, "wiki_drafts": drafts,
                  "requirements": requirements},
        "client_machine": machine(), "server": args.url, "samples": total,
        "error_rate": rates["error_rate"], "rejected_rate": rates["rejected_rate"],
        "actions": actions[0], "throughput_per_second": round(actions[0] / args.duration, 2), "classes": rows,
        "rules": {k: getattr(rules, k) for k in rules.__dataclass_fields__},
        "mix": {"target": CATEGORY_TARGETS, "achieved": mix_result, "internalTarget": wanted, "internalFitted": fitted,
                "tolerance": {"relative": rules.mix_tolerance, "floorPoints": rules.mix_floor}} if args.t15 else None,
        "coverage_gaps": [{"session": s_, "class": k, "expected": round(c, 1)} for s_, k, c in gaps],
        "mail": mail, "sla": sla, "failures": [{"thread": n, "error": e} for n, e in failures],
        "problems": problems, "passed": not problems,
    }
    os.makedirs(args.out, exist_ok=True)
    stamp = time.strftime("%Y%m%d-%H%M%S", time.gmtime())
    with open(os.path.join(args.out, f"measurement-{stamp}.json"), "w") as out:
        json.dump(result, out, indent=2, ensure_ascii=False)
    lines = [
        f"Messung {result['started']}: {args.users} Benutzer ({args.portal_users} Portal), Denkzeit {args.think} s, {args.warmup} s Aufwärmen, {args.duration} s Messung",
        f"Bestand: {projects} Projekte, {stock} Tickets, {accounts} Konten, {pages} veröffentlichte und {drafts} Entwurfsfassungen im Wiki, "
        f"{requirements} Anforderungen; {actions[0]} Aktionen, technische Fehlerquote {result['error_rate']}, abgewiesen {result['rejected_rate']}",
        f"Gemessener Stand: Commit {args.commit or 'nicht angegeben'}, Build {args.build or 'nicht angegeben'}",
        "",
    ]
    lines += report_table(rows)
    if args.t15:
        lines += ["", "Tatsächlicher Aktionsmix (Anteil der Aktionen, alle Sitzungen, Portal eingeschlossen) gegen das Profil:", "",
                  "| Anteil | Profil | erreicht | davon intern | davon Portal |", "|---|---:|---:|---:|---:|"]
        for category, share in CATEGORY_TARGETS.items():
            lines.append(f"| {CATEGORY_LABELS[category]} | {share:g} % | {mix_result['shares'][category]:g} % | "
                         f"{mix_result['internal']['shares'][category]:g} % | {mix_result['portal']['shares'][category]:g} % |")
        lines.append(f"\n{mix_result['actions']} Aktionen, davon {mix_result['internal']['actions']} intern und {mix_result['portal']['actions']} im Portal.")
    if mail:
        lines += ["", f"Mails: {mail['planned']} geplant, {mail['accepted']} vom Mailserver angenommen, {mail['smtp_errors']} SMTP Fehler, "
                  f"{mail['processed']} verarbeitet, {mail['unfinished']} offen; im Messfenster {mail['in_window']}. Zeitpunkte zufällig je Zeitfenster "
                  f"von {60 / args.mails_per_minute:g} s (Startwert {mail['seed']}), Einzelwerte in der JSON Datei. "
                  f"Postfach des Helpdesks: {mail['inbox'].get('ticket')} als Ticket, {mail['inbox'].get('review')} in Prüfung.",
                  "", "Einzelwerte der Mails (Nummer, geplant und angenommen in Sekunden seit Beginn der Zufuhr, Verarbeitung nach Annahme in Millisekunden, SMTP Fehler):", "", "```"]
        lines += [f"{row['serial']} {row['plannedAtSeconds']} {row['acceptedAtSeconds']} {row['processedAfterMs']} {row['smtpError'] or '-'}" for row in mail["raw"]]
        lines += ["```"]
    if sla:
        lines += ["", f"SLA Eskalation: {sla['probes']} Proben mit Budget {sla['budgetMinutes']} Minuten (Kalender ohne Ruhezeiten), "
                  f"{sla['planned']} Stufen geplant, {sla['observed']} Stufen im Messfenster gespeichert, {len(sla['missing'])} fehlen, "
                  f"{sla['outside_window']} außerhalb des Fensters."]
        others = sla.get("others")
        if others:
            lines += ["", f"Außerdem fielen {others['count']} Stufen anderer Tickets (Anfragen aus dem Aufbau, gemeinsam angelegt) im Fenster fällig, "
                      f"gespeichert nach {others['delayMs']['min'] / 1000:g} bis {others['delayMs']['max'] / 1000:g} s (Median {others['delayMs']['median'] / 1000:g} s); "
                      "sie zählen nicht zur Klasse, weil sie nicht unabhängig voneinander fällig werden." if others["delayMs"] else
                      f"Außerdem fielen {others['count']} Stufen anderer Tickets im Fenster fällig."]
        lines += ["", "Einzelwerte der Eskalationsstufen (Ticket, Stufe in Prozent, fällig, gespeichert, Verzug in Sekunden):", "", "```"]
        lines += [f"{stage['number']} {stage['percent']} {stage['thresholdAt']} {stage['reachedAt']} {stage['delayMs'] / 1000:g}" for stage in sla["stages"]]
        lines += ["```"]
    lines += ["", ("Ergebnis: bestanden." if not problems else "Ergebnis: NICHT bestanden.")]
    lines += [f"- {problem}" for problem in problems]
    report = "\n".join(lines) + "\n"
    with open(os.path.join(args.out, f"measurement-{stamp}.md"), "w") as out:
        out.write(report)
    print(report)
    return problems


def targets_for(args) -> dict:
    """The classes that have a target in this run. The class of the escalation stages is judged only when probes are made and
    the mail class only when mails are fed: a run without them has no value for them and no reason to ask for one."""
    targets = TARGETS_MS | (TARGETS_T15 if args.t15 else {})
    if not (args.t15 and args.sla_probes > 0):
        targets.pop(SLA_CLASS, None)
    if not (args.t15 and args.mails_per_minute > 0):
        targets.pop("Mailverarbeitung", None)
    return targets


def evaluate(samples: list, *, plan: dict, targets: dict, rules: Rules, expected: dict, failures: list, feeder_failures: list,
             mail: dict | None, sla: dict | None, t15: bool) -> dict:
    """From the samples, the failures of the threads and the reports of mail and escalation probe to the verdict: the rows, the
    rates, the achieved mix, the gaps and the sentences of everything that stops the measurement from passing (TASK-168).
    Kept apart from measure() so that a test can feed it a failing run and see it fail."""
    failures = list(failures) + list(feeder_failures)
    rows = summarize(samples, targets, rules, expected)
    rates = global_rates(rows)
    mix_result = mix_of(samples)
    deviations = mix_deviations(mix_result, rules.mix_tolerance, rules.mix_floor) if t15 else []
    gaps = coverage_gaps(samples, plan, rules.coverage_expected)
    problems = problems_of(rows, failures=failures, mix_deviations=deviations, gaps=gaps, rates=rates, mail=mail, sla=sla, rules=rules)
    return {"rows": rows, "rates": rates, "mix": mix_result, "gaps": gaps, "problems": problems, "failures": failures,
            "deviations": deviations}


def finish(problems: list[str]) -> None:
    """The exit status of the measurement: a run with a problem ends with a message and a status that is not 0."""
    if problems:
        raise SystemExit("the measurement did not pass:\n  " + "\n  ".join(problems))


STATUS_TEXT = {
    "met": "Ziel erfüllt", "target_missed": "Ziel verfehlt", "insufficient": "zu wenige gültige Werte", "failed": "Fehler oder leere Sichten",
    "no_values": "keine Werte", "no_target": "ohne Ziel", "not_expected": "in diesem Lauf nicht erwartet",
}


def _finite(value: float) -> float | None:
    return None if value != value else round(value, 1)


def judge_class(row: dict, target: int | None, rules: Rules, expected: float | None = None) -> str:
    """The result of one class (TASK-168, F2). A class meets its target only with enough valid values, no broken share of errors
    and empty views, not too many refusals and a p95 within the target; one fast value is none of that."""
    if target is None:
        return "no_target"
    attempts = row["ok"] + row["rejected"] + row["errors"] + row["unclear"] + row["empty"]
    if attempts == 0:
        return "not_expected" if expected is not None and expected < rules.no_values_below else "no_values"
    technical = row["errors"] + row["unclear"] + row["empty"]
    if technical and technical / (row["ok"] + technical) > rules.class_error_limit:
        return "failed"
    if row["rejected"] / attempts > rules.rejected_limit:
        return "failed"
    if row["ok"] < row["min_values"]:
        return "insufficient"
    hits = row.get("_hits")
    if row["class"] in FREE_SEARCH and hits and hits[0] + hits[1] > 0 and hits[0] < rules.free_hit_share * (hits[0] + hits[1]):
        return "failed"
    return "met" if row["_p95"] <= target else "target_missed"


def summarize(samples: list[Sample], targets: dict | None = None, rules: Rules | None = None, expected: dict | None = None) -> list[dict]:
    """One row per measuring class with latency percentiles of the valid requests, the hits of searches and the result of the
    class. `expected` names how many actions the plan gives each class; it raises the minimum of valid values."""
    targets = TARGETS_MS if targets is None else targets
    rules = rules or Rules()
    expected = expected or {}
    rows = []
    for kind in targets:
        chosen = [s for s in samples if s.kind == kind]
        ok = [s.ms for s in chosen if s.outcome == "ok"]
        target = targets[kind]
        p95 = percentile(ok, 0.95)
        row = {
            "class": kind, "samples": len(chosen), "ok": len(ok), "valid": len(ok),
            "rejected": sum(1 for s in chosen if s.outcome == "rejected"),
            "empty": sum(1 for s in chosen if s.outcome == "empty"),
            "errors": sum(1 for s in chosen if s.outcome == "error"),
            "unclear": sum(1 for s in chosen if s.outcome == "unclear"),
            "p50_ms": _finite(percentile(ok, 0.50)), "p95_ms": _finite(p95), "p99_ms": _finite(percentile(ok, 0.99)),
            "max_ms": round(max(ok), 1) if ok else None, "target_p95_ms": target,
            "min_values": max(rules.min_values, math.floor(rules.min_share * expected.get(kind, 0.0))), "_p95": p95,
        }
        hits = [s.hits for s in chosen if s.outcome == "ok" and s.hits is not None]
        row["_hits"] = (sum(1 for h in hits if h > 0), sum(1 for h in hits if h == 0))
        row["status"] = judge_class(row, target, rules, expected.get(kind))
        row["met"] = None if target is None else row["status"] == "met"
        del row["_p95"], row["_hits"]
        if hits:
            row["hits"] = {"with_hits": sum(1 for h in hits if h > 0), "without_hits": sum(1 for h in hits if h == 0),
                           "p50": percentile(hits, 0.50), "max": max(hits)}
        rows.append(row)
    return rows


def global_rates(rows: list[dict]) -> dict:
    """Technical errors and refusals over all actions of the sessions. The second value of a ticket change, the mails and the
    escalation stages are no actions and have their own balance."""
    chosen = [r for r in rows if r["class"] not in NOT_AN_ACTION]
    technical = sum(r["errors"] + r["unclear"] + r["empty"] for r in chosen)
    rejected = sum(r["rejected"] for r in chosen)
    actions = sum(r["ok"] + r["rejected"] + r["errors"] + r["unclear"] + r["empty"] for r in chosen)
    return {"actions": actions, "technical": technical, "rejected": rejected,
            "error_rate": round(technical / actions, 5) if actions else None,
            "rejected_rate": round(rejected / actions, 5) if actions else None}


def problems_of(rows: list[dict], *, failures=(), mix_deviations=(), gaps=(), rates: dict | None = None, mail: dict | None = None,
                sla: dict | None = None, rules: Rules | None = None) -> list[str]:
    """Everything that stops a measurement from passing, as sentences for the log and the result file."""
    rules = rules or Rules()
    problems = []
    for row in rows:
        if row["status"] not in ("met", "no_target", "not_expected"):
            detail = f" ({row['ok']} valid, {row['errors'] + row['unclear']} errors, {row['empty']} empty, {row['rejected']} refused)"
            problems.append(f"{row['class']}: {STATUS_TEXT[row['status']]}{detail}")
    if rates and rates.get("error_rate") is not None and rates["error_rate"] > rules.error_limit:
        problems.append(f"technical error rate {rates['error_rate'] * 100:.2f} percent is above {rules.error_limit * 100:.1f} percent")
    for name, error in failures:
        problems.append(f"thread {name} ended with {error}")
    for session, kind, count in gaps:
        problems.append(f"{session} had no valid value of {kind} (expected about {count:.0f})")
    for category, achieved, wanted in mix_deviations:
        problems.append(f"mix {category}: {achieved:.1f} percent of the actions against {wanted:.1f} percent")
    problems.extend((mail or {}).get("problems", []))
    problems.extend((sla or {}).get("problems", []))
    return problems


def run_guarded(name: str, target, failures: list) -> None:
    """Runs the body of a thread and records an unexpected end instead of losing it: join() alone never tells the main thread."""
    try:
        target()
    except (Exception, SystemExit) as error:  # noqa: BLE001 - every end of a measuring thread has to be seen; a login that stops with SystemExit is one
        import traceback
        traceback.print_exc(file=sys.stderr)
        failures.append((name, f"{type(error).__name__}: {error}"))


# ---------------------------------------------------------------------- the mix of the profile (TASK-168, F1)

def category_of(kind: str) -> str:
    return _CATEGORY_OF.get(kind, "search")


def portal_shares() -> dict[str, float]:
    shares = {category: 0.0 for category in CATEGORY_TARGETS}
    for kind, share in PORTAL_MIX.items():
        shares[category_of(kind)] += share * 100.0 / sum(PORTAL_MIX.values())
    return shares


def internal_targets(targets: dict[str, float], internal: int, portal: int) -> dict[str, float]:
    """The shares the internal sessions must reach so that all sessions together reach `targets`, once the portal sessions
    have done what their own mix gives. A share the portal sessions already exceed becomes zero; the rest is scaled to 100."""
    total = internal + portal
    own = portal_shares()
    wanted = {c: max(0.0, (targets[c] * total - own[c] * portal) / internal) for c in targets}
    scale = 100.0 / sum(wanted.values())
    return {c: share * scale for c, share in wanted.items()}


def fit_weights(base: dict[str, float], eligible: list[set], targets: dict[str, float], iterations: int = 2000) -> tuple[list[dict], dict]:
    """The weights of every session so that the classes of the profile keep their proportions inside a share and the sessions
    together reach the shares of `targets`, although a session without the right for a class cannot do it (a third of the
    people cannot change tickets, few edit the wiki). The old rule gave the weight of a missing class to all others, which
    turned 45/25/15/10/5 into 55/24/10/8/3. Returns the weights per session and the share per category that they give."""
    categories = list(targets)
    sessions = [{kind: (weight if kind in able else 0.0) for kind, weight in base.items()} for able in eligible]
    possible = {c: any(w > 0 and category_of(k) == c for own in sessions for k, w in own.items()) for c in categories}
    wanted = {c: targets[c] if possible[c] else 0.0 for c in categories}
    if sum(wanted.values()) <= 0:
        raise ValueError("no session can do any class")
    scale = 100.0 / sum(wanted.values())
    wanted = {c: share * scale for c, share in wanted.items()}
    factor = {c: 1.0 for c in categories}

    def achieved_shares() -> dict[str, float]:
        sums = {c: 0.0 for c in categories}
        counted = 0
        for own in sessions:
            weighted = {k: w * factor[category_of(k)] for k, w in own.items()}
            total = sum(weighted.values())
            if total <= 0:
                continue
            counted += 1
            for kind, weight in weighted.items():
                sums[category_of(kind)] += weight / total * 100.0
        return {c: sums[c] / counted for c in categories}

    for _ in range(iterations):
        current = achieved_shares()
        if max(abs(current[c] - wanted[c]) for c in categories) < 0.005:
            break
        for category in categories:
            if wanted[category] > 0 and current[category] > 0:
                factor[category] *= wanted[category] / current[category]
        top = max(factor.values())
        factor = {c: f / top for c, f in factor.items()}
    weights = [{k: w * factor[category_of(k)] for k, w in own.items()} for own in sessions]
    return weights, achieved_shares()


def _shares(counts: dict[str, int]) -> dict[str, float]:
    actions = sum(counts.values())
    return {c: round(100.0 * n / actions, 2) if actions else 0.0 for c, n in counts.items()}


def mix_of(samples: list[Sample]) -> dict:
    """The mix the sessions did: actions per category (each action once, refused and failed ones included), over all sessions,
    over the internal ones and over the portal ones."""
    parts = {"all": dict.fromkeys(CATEGORY_TARGETS, 0), "internal": dict.fromkeys(CATEGORY_TARGETS, 0), "portal": dict.fromkeys(CATEGORY_TARGETS, 0)}
    for sample in samples:
        if sample.kind in NOT_AN_ACTION:
            continue
        category = category_of(sample.kind)
        parts["all"][category] += 1
        parts["portal" if sample.kind.startswith("Portal") else "internal"][category] += 1
    return {"actions": sum(parts["all"].values()), "counts": parts["all"], "shares": _shares(parts["all"]),
            "internal": {"actions": sum(parts["internal"].values()), "counts": parts["internal"], "shares": _shares(parts["internal"])},
            "portal": {"actions": sum(parts["portal"].values()), "counts": parts["portal"], "shares": _shares(parts["portal"])}}


def mix_deviations(mix: dict, tolerance: float = 0.2, floor: float = 2.0) -> list[tuple[str, float, float]]:
    """The categories whose share is further from the profile than the tolerance (relative, at least `floor` points)."""
    found = []
    for category, wanted in CATEGORY_TARGETS.items():
        achieved = mix["shares"].get(category, 0.0)
        if abs(achieved - wanted) > max(floor, tolerance * wanted):
            found.append((category, achieved, wanted))
    return found


def session_plan(weights: dict[str, dict[str, float]], duration: float, think: float) -> dict[str, dict[str, float]]:
    """How many valid values of each class a session should show: the actions it can do in the run (a little fewer than the
    pause alone allows, the requests take time) times the share of the class in its weights."""
    if think <= 0:
        return {}
    actions = duration / think * 0.8
    plan = {}
    for session, own in weights.items():
        total = sum(own.values())
        plan[session] = {kind: actions * weight / total for kind, weight in own.items() if weight > 0} if total > 0 else {}
    return plan


def coverage_gaps(samples: list[Sample], plan: dict[str, dict[str, float]], minimum_expected: float) -> list[tuple[str, str, float]]:
    """The sessions without a single valid value of a class that the plan expects of them at least `minimum_expected` times."""
    seen = {(s.session, s.kind) for s in samples if s.outcome == "ok"}
    gaps = []
    for session, classes in sorted(plan.items()):
        for kind, count in classes.items():
            if count >= minimum_expected and (session, "Ticketänderung Speichern" if kind == "Ticketänderung" else kind) not in seen:
                gaps.append((session, kind, count))
    return gaps


def report_table(rows: list[dict]) -> list[str]:
    lines = [
        "| Messklasse | Messwerte | gültig | abgewiesen | leer | Fehler | p50 ms | p95 ms | p99 ms | Ziel p95 ms | Ergebnis | mit Treffern | Treffer Median | Treffer max |",
        "|---|---:|---:|---:|---:|---:|---:|---:|---:|---:|---|---:|---:|---:|",
    ]
    for r in rows:
        hits = r.get("hits")
        share = f"{hits['with_hits']} von {hits['with_hits'] + hits['without_hits']}" if hits else ""
        result = "" if r["status"] == "no_target" else STATUS_TEXT[r["status"]]
        shown = lambda value: "" if value is None else value  # noqa: E731
        lines.append(f"| {r['class']} | {r['samples']} | {r['ok']} | {r['rejected']} | {r['empty']} | {r['errors'] + r['unclear']} | "
                     f"{shown(r['p50_ms'])} | {shown(r['p95_ms'])} | {shown(r['p99_ms'])} | {r['target_p95_ms'] or ''} | {result} | {share} | "
                     f"{hits['p50'] if hits else ''} | {hits['max'] if hits else ''} |")
    return lines


def fill_files(args) -> None:
    """The reduced file stock of the restore proof (TASK-134, DEC-164, rule 2): one incompressible file of --size-kb on each of
    the first --count tickets of the project R01, through the public upload route. Prints count, bytes and throughput."""
    admin = admin_client(args)
    project = next((p["id"] for p in admin.call("GET", "/projects").body if p["key"] == T15_PROJECT), None)
    if project is None:
        raise SystemExit(f"project {T15_PROJECT} does not exist; run seed --profile reference first")
    rng = random.Random(134)
    total = 0
    started = time.monotonic()
    for number in range(1, args.count + 1):
        content = rng.randbytes(args.size_kb * 1024)
        added = admin.call("POST", f"/projects/{project}/tickets/{number}/attachments", content=content,
                           query={"name": f"messdatei-{number:05d}.bin"}, headers={"Content-Type": "application/octet-stream"})
        if added.body.get("size") != len(content):
            raise SystemExit(f"the server stored {added.body.get('size')} bytes of {len(content)} at ticket {number}")
        total += len(content)
    seconds = time.monotonic() - started
    print(f"{args.count} files, {total} bytes, {seconds:.1f} s, {total / seconds / 1048576:.2f} MiB/s")


# ---------------------------------------------------------------------- T15 profile: portal, mail and deadlines (TASK-134)

T15_PROJECT = "R01"
T15_AUTHSERV = "mx.mess.example"
T15_CUSTOMERS = [("Messkunde A", "kontakt-a@messkunde-a.example", "Kontakt A"), ("Messkunde B", "kontakt-b@messkunde-b.example", "Kontakt B")]


def t15_setup(args) -> None:
    """Prepares the reference set for the full T15 profile (TASK-134, DEC-164, rule 1): time rights for the reference groups,
    two customers with a contact each, portal accounts and requests of these customers in the project R01, the service
    deadlines of the helpdesk with escalation stages, and, with --imap-host, the mailbox that the background fetch reads."""
    password = demo_password()
    admin = admin_client(args)
    project = next((p["id"] for p in admin.call("GET", "/projects").body if p["key"] == T15_PROJECT), None)
    if project is None:
        raise SystemExit(f"project {T15_PROJECT} does not exist; run seed --profile reference first")
    groups = {g["name"]: g["id"] for g in admin.call("GET", "/permissions/groups").body}
    if "Referenz Verwaltung" not in groups:
        raise SystemExit("the reference groups are missing; run seed --profile reference first")
    print("time rights")
    for name, actions in (("Referenz Verwaltung", ["time.book", "time.read"]), ("Referenz Projektleitung", ["time.book", "time.read"]),
                          ("Referenz Bearbeitung", ["time.book"]), ("Referenz Lesen ohne Beschreibung", ["time.book"])):
        for action in actions:
            admin.call("PUT", f"/permissions/groups/{groups[name]}/actions", {"action": action, "projectId": None, "enabled": True})
    print("service deadlines")
    current = admin.call("GET", f"/projects/{project}")
    configuration = current.body["configuration"]
    for status in configuration["statuses"]:
        if status["key"] == "done":
            status["sla"] = "resolved"
    for ticket_type in configuration["ticketTypes"]:
        ticket_type["portal"] = ticket_type["key"] == "task"
    admin.call("PUT", f"/projects/{project}/configuration", configuration, headers={"If-Match": current.headers.get("etag")})
    print("customers, contacts and portal accounts")
    customers = []
    for name, address, contact_name in T15_CUSTOMERS:
        customer = admin.call("POST", "/helpdesk/customers", {"name": name, "projects": [project]}).body["id"]
        contact = admin.call("POST", "/helpdesk/contacts", {"customerId": customer, "name": contact_name, "addresses": [address],
                                                            "language": "de"}).body["id"]
        customers.append((customer, contact))
    base = f"{admin.scheme}://{admin.host}:{admin.port}"
    for index in range(args.portal_accounts):
        customer, contact = customers[index % len(customers)]
        username = f"portal{index + 1:03d}"
        issued = admin.call("POST", "/portal-accounts", {"username": username, "displayName": f"Portalkonto {index + 1}",
                                                         "organizationId": customer, "contactId": contact, "projectIds": [project]}).body
        person = Client(base)
        person.login(username, issued["oneTimePassword"], new_password=password)
        person.call("DELETE", "/session")
        person.close()
    for number in range(1, args.portal_tickets + 1):
        customer, _ = customers[number % len(customers)]
        admin.call("PUT", f"/projects/{project}/tickets/{number}/helpdesk/customer", {"customerId": customer, "contactId": None})
    # The rule comes after the customers of the requests, so that their clocks do not all start at the same moment.
    # A calendar without rest times in UTC: the stages of the probes fall due whatever the day and the time of the run (the
    # reference run of 19 December 2026 was a Saturday under office hours, so no stage could fall due; TASK-168, F1). The budget
    # of the first response is short (--sla-minutes) so that both stages of a probe fall due inside the window of the run.
    everyday = [{"from": "00:00", "to": "24:00"}]
    calendar = admin.call("POST", "/sla/calendars", {
        "name": "Dauerbetrieb Messung", "timeZone": "UTC", "week": [{"day": day, "hours": everyday} for day in range(1, 8)],
        "exceptions": []}).body["id"]
    problem = sla_budget_problem(args.sla_minutes)
    if problem:
        raise SystemExit(f"--sla-minutes: {problem}")
    budgets = {priority: {"firstResponse": args.sla_minutes, "resolution": 480} for priority in ("low", "normal", "high", "critical")}
    stages = [{"clock": clock, "percent": percent, "groupId": groups[name]}
              for clock in ("first_response", "resolution") for percent, name in ((80, "Referenz Projektleitung"), (100, "Referenz Verwaltung"))]
    admin.call("POST", "/sla/rules", {"name": SLA_RULE, "projectId": project, "calendarId": calendar, "budgets": budgets,
                                      "escalations": stages})
    # The measuring account reads the list of escalations of both stage groups and the review queue of the helpdesk.
    admin_id = account_id(admin, args.admin)
    admin.call("PUT", f"/permissions/groups/{groups['Referenz Projektleitung']}/members/{admin_id}")
    admin.call("PUT", f"/permissions/groups/{groups['Referenz Verwaltung']}/actions", {"action": "helpdesk.review", "projectId": None, "enabled": True})
    if args.imap_host:
        print("mailbox")
        admin.call("POST", "/helpdesk/mailboxes", {
            "name": "Messpostfach", "projectId": project, "ticketType": "task", "imapHost": args.imap_host, "imapPort": args.imap_port,
            "imapSecurity": "none", "username": args.imap_user, "password": args.imap_password, "folder": "INBOX",
            "address": args.mailbox_address, "authservId": T15_AUTHSERV})
    print(f"T15 setup done: {args.portal_accounts} portal accounts, {args.portal_tickets} requests of two customers in {T15_PROJECT}"
          + (f", mailbox {args.mailbox_address}" if args.imap_host else ""))


# ---------------------------------------------------------------------- escalation stages inside the window (TASK-168, F1)

SLA_RULE = "Helpdesk Messung"
SLA_CLASS = "SLA Eskalation"


def clock_offset(date_header: str, client_now: datetime.datetime) -> datetime.timedelta:
    """The server clock minus the clock of this machine, from the Date header of an answer (whole seconds)."""
    import email.utils
    return email.utils.parsedate_to_datetime(date_header) - client_now


WATCH_SECONDS = 60


def sla_budget_problem(minutes: int) -> str | None:
    """Why a budget of the first response cannot be measured with both stages (80 and 100 percent), or None. `sla.watch` runs once
    a minute and stores after an outage or a late run only the highest due stage, so two stages that fall due less than 1.2
    watch cycles apart can be taken in one run and the lower one is then never stored (found in the local run of TASK-168)."""
    if minutes * 60 * 0.2 < 1.2 * WATCH_SECONDS:
        return f"a budget of {minutes} minutes puts its stages at 80 and 100 percent {minutes * 12} seconds apart; at least {int(1.2 * WATCH_SECONDS)} are needed (6 minutes)"
    if (minutes * 12) % WATCH_SECONDS == 0:
        # Both stages of a probe then fall due in the same phase of the watch and are stored with the same delay. A distance that is
        # no multiple only makes the two delays differ: the second still follows from the first (delay2 = delay1 - distance mod
        # the cycle), so a probe stays one observation (TASK-169, F3; the first wording promised twice as many).
        return (f"a budget of {minutes} minutes puts its stages {minutes * 12} seconds apart, a whole number of watch cycles of "
                f"{WATCH_SECONDS} seconds: both stages would be stored with the same delay; choose a budget whose "
                f"distance is no multiple of {WATCH_SECONDS} seconds (for example 7 minutes: 84 seconds). Even then the second delay "
                f"follows from the first: one observation per probe, so ask for more probes, not for another budget")
    return None


def sla_schedule(count: int, budget_minutes: int, measure_from: float, stop_at: float, seed: int, margin: float = 5.0,
                 earliest: float | None = None) -> list[float]:
    """The times (on the monotonic clock) at which probe tickets get their clock so that both stages of the first response
    clock (80 and 100 percent of the budget) fall due inside [measure_from, stop_at - margin], spread over the window. A
    window that cannot hold the stages of this budget is an error: the measurement would have no stage to measure."""
    budget = budget_minutes * 60.0
    low = measure_from - 0.8 * budget
    if earliest is not None:
        low = max(low, earliest)
    high = stop_at - margin - budget
    if count < 1 or high - low <= 0:
        raise ValueError(f"a budget of {budget_minutes} minutes leaves no time inside a window of {stop_at - measure_from:.0f} seconds "
                         f"for the stages of {count} probes")
    rng = random.Random(seed)
    width = (high - low) / count
    return [low + (index + rng.random()) * width for index in range(count)]


def sla_samples(items: list[dict], planned: list[dict], window: tuple[datetime.datetime, datetime.datetime],
                only_planned: bool = False) -> tuple[list[Sample], dict]:
    """The class "SLA Eskalation": for every stage of the first response clock that fell due inside the window, the time from its
    due time (`thresholdAt`) until the watch stored it (`reachedAt`). A stage the probes planned and that never shows up is a
    value that failed. The same stage seen twice counts once. With `only_planned` the class holds only the stages of the probes;
    the stages of other tickets (the set up creates many at once, so they fall due together and are stored by one run of the
    watch) are counted and described in the report but are no independent values."""
    start, end = window
    unique: dict[tuple, dict] = {}
    for item in items:
        if item.get("kind") != "first_response":
            continue
        unique.setdefault((item["projectKey"], item["number"], item["cycleNumber"], item["kind"], item["percent"], item["groupId"]), item)
    samples: list[Sample] = []
    outside = 0
    seen = set()
    wanted = {(stage["number"], stage["percent"]) for stage in planned}
    others: list[float] = []
    stages: list[dict] = []
    planned_outside: list[dict] = []
    for item in unique.values():
        seen.add((item["number"], item["percent"]))
        threshold, reached = parse_instant(item["thresholdAt"]), parse_instant(item["reachedAt"])
        if not start <= threshold <= end:
            outside += 1
            if (item["number"], item["percent"]) in wanted:
                planned_outside.append({"number": item["number"], "percent": item["percent"], "thresholdAt": item["thresholdAt"]})
            continue
        delay = max(0.0, (reached - threshold).total_seconds() * 1000.0)
        if only_planned and (item["number"], item["percent"]) not in wanted:
            others.append(delay)
            continue
        samples.append(Sample(SLA_CLASS, delay, "ok"))
        stages.append({"number": item["number"], "percent": item["percent"], "thresholdAt": item["thresholdAt"], "reachedAt": item["reachedAt"],
                       "delayMs": round(delay)})
    observed = len(samples)
    missing = [{"number": stage["number"], "percent": stage["percent"]} for stage in planned if (stage["number"], stage["percent"]) not in seen]
    samples.extend(Sample(SLA_CLASS, float("nan"), "error") for _ in missing)
    problems = []
    if missing:
        problems.append(f"{len(missing)} of {len(planned)} planned escalation stages were not stored")
    if planned_outside:
        # A stage of a probe that fell due outside the window is no value of the class: it must not vanish silently (a clock that
        # differs from the one of the server, or a probe that was created late).
        problems.append(f"{len(planned_outside)} planned escalation stages fell due outside the measuring window")
    if observed == 0:
        problems.append("no stage fell due inside the measuring window")
    report = {"planned": len(planned), "observed": observed, "outside_window": outside, "planned_outside_window": planned_outside, "missing": missing, "problems": problems,
              "stages": sorted(stages, key=lambda stage: (stage["number"], stage["percent"]))}
    if only_planned:
        report["others"] = {"count": len(others), "delayMs": ({"min": round(min(others)), "median": round(percentile(others, 0.5)), "max": round(max(others))}
                                                              if others else None)}
    return samples, report


class SlaProbe:
    """Gives the service deadlines a load that falls due in the measuring window (TASK-168, F1). The reference run happened on a
    Saturday under a calendar of office hours, so no stage could fall due. The probe creates tickets of the first customer in
    the project R01 at planned times so that both stages (80 and 100 percent) of every one fall due inside the window, and
    reads the list "SLA Eskalationen" every five seconds. The measuring account is a member of both stage groups."""

    POLL_SECONDS = 5.0

    def __init__(self, args, admin: Client, measure_from: float, stop_at: float):
        self.args = args
        self.admin = admin
        self.measure_from = measure_from
        self.stop_at = stop_at
        self.items: dict[tuple, dict] = {}
        self.planned: list[dict] = []
        self.created: list[int] = []
        self.failures: list[tuple[str, str]] = []
        self.offset = datetime.timedelta(0)
        self.project = ""
        self.customer = ""
        self.budget_minutes = 0
        self.starts: list[float] = []

    def prepare(self) -> None:
        projects = self.admin.call("GET", "/projects")
        self.project = next((p["id"] for p in projects.body if p["key"] == T15_PROJECT), "")
        rule = next((r for r in self.admin.call("GET", "/sla/rules").body if r["name"] == SLA_RULE), None)
        customer = next((c["id"] for c in self.admin.call("GET", "/helpdesk/customers").body if c["name"] == T15_CUSTOMERS[0][0]), "")
        if not (self.project and rule and customer):
            raise SystemExit("the escalation probes need the project, the rule and the customer of t15-setup")
        self.budget_minutes = rule["budgets"]["normal"]["firstResponse"]
        problem = sla_budget_problem(self.budget_minutes)
        if problem:
            raise SystemExit(f"the rule {SLA_RULE}: {problem}")
        self.offset = clock_offset(projects.headers["date"], datetime.datetime.now(datetime.timezone.utc))
        self.customer = customer
        self.starts = sla_schedule(self.args.sla_probes, self.budget_minutes, self.measure_from, self.stop_at, seed=168,
                                   earliest=time.monotonic() + 2)

    def wall(self, moment: float) -> datetime.datetime:
        """The server time of a moment on the monotonic clock."""
        return datetime.datetime.now(datetime.timezone.utc) + self.offset - datetime.timedelta(seconds=time.monotonic() - moment)

    def window(self) -> tuple[datetime.datetime, datetime.datetime]:
        return self.wall(self.measure_from), self.wall(self.stop_at)

    def create(self, serial: int) -> None:
        created = self.admin.call("POST", f"/projects/{self.project}/tickets",
                                  {"type": "task", "title": f"SLA Messprobe {serial}", "description": "Synthetisches Ticket der Messung."})
        number = created.body["number"]
        now = time.monotonic()
        self.admin.call("PUT", f"/projects/{self.project}/tickets/{number}/helpdesk/customer", {"customerId": self.customer, "contactId": None})
        self.created.append(number)
        for percent in (80, 100):
            self.planned.append({"number": number, "percent": percent, "due": self.wall(now) + datetime.timedelta(minutes=self.budget_minutes * percent / 100)})

    def poll(self, client: Client) -> None:
        for item in client.call("GET", "/sla/escalations").body:
            self.items.setdefault((item["projectKey"], item["number"], item["cycleNumber"], item["kind"], item["percent"], item["groupId"]), item)

    def complete(self) -> bool:
        have = {(item["number"], item["percent"]) for item in self.items.values() if item["kind"] == "first_response"}
        return len(self.created) == len(self.starts) and all((s["number"], s["percent"]) in have for s in self.planned)

    def run(self, grace: float = 180.0) -> None:
        client = Client(self.args.url)
        client.login(self.args.admin, demo_password())
        next_poll = 0.0
        done = 0
        deadline = self.stop_at + grace
        while time.monotonic() < deadline:
            now = time.monotonic()
            if done < len(self.starts) and now >= self.starts[done]:
                self.create(done + 1)
                done += 1
                continue
            if now >= next_poll:
                self.poll(client)
                next_poll = now + self.POLL_SECONDS
            if now >= self.stop_at and self.complete():
                break
            time.sleep(0.2)
        self.poll(client)
        client.close()

    def result(self) -> tuple[list[Sample], dict]:
        samples, report = sla_samples(list(self.items.values()), self.planned, self.window(), only_planned=True)
        report.update({"probes": len(self.created), "budgetMinutes": self.budget_minutes, "serverClockOffsetSeconds": self.offset.total_seconds(),
                       "probeNumbers": self.created})
        return samples, report


# ---------------------------------------------------------------------- mails at random times (TASK-168, F3)

@dataclass
class MailRecord:
    """One mail of the background load. The times are readings of the monotonic clock of this process."""
    serial: int
    marker: str
    planned: float
    submitted: float | None = None  # before the mail was handed to the mail server
    accepted: float | None = None   # the answer of the mail server to the end of the mail, before the connection closes
    found: float | None = None      # the marker appeared in the search for tickets
    smtp_error: str | None = None
    gave_up: bool = False


def mail_schedule(rate_per_minute: float, start: float, stop: float, seed: int) -> list[float]:
    """One mail at a random moment of every slot of 60/rate seconds: the rate is exact, the phase against the poll interval of
    the fetch is not. A steady mail every 30 seconds met the same two phases of a 60 second poll every time (Codex F3)."""
    interval = 60.0 / rate_per_minute
    rng = random.Random(seed)
    return [start + index * interval + rng.uniform(0.0, interval) for index in range(int((stop - start) // interval))]


def mail_samples(records: list[MailRecord], measure_from: float) -> list[Sample]:
    """The values of the class "Mailverarbeitung": every mail accepted inside the window, from its acceptance to the ticket; a mail
    that never became a ticket and one the mail server refused are values that failed."""
    samples = []
    for record in records:
        if record.accepted is not None and record.accepted >= measure_from:
            if record.found is not None:
                samples.append(Sample("Mailverarbeitung", (record.found - record.accepted) * 1000.0, "ok"))
            else:
                samples.append(Sample("Mailverarbeitung", float("nan"), "error"))
        elif record.accepted is None and record.smtp_error is not None and record.planned >= measure_from:
            samples.append(Sample("Mailverarbeitung", float("nan"), "error"))
    return samples


def mail_raw(records: list[MailRecord], start: float) -> list[dict]:
    """Every mail with its times in seconds since `start`, so that a reader can recompute the percentile and the phase."""
    def since(moment: float | None) -> float | None:
        return None if moment is None else round(moment - start, 3)

    return [{"serial": r.serial, "marker": r.marker, "plannedAtSeconds": since(r.planned), "submittedAtSeconds": since(r.submitted),
             "acceptedAtSeconds": since(r.accepted), "processedAtSeconds": since(r.found),
             "processedAfterMs": None if r.accepted is None or r.found is None else round((r.found - r.accepted) * 1000.0, 1),
             "smtpError": r.smtp_error} for r in records]


def reconcile_mails(records: list[MailRecord], inbox: dict, measure_from: float) -> dict:
    """The balance of the mail load: planned, accepted by the mail server, processed, still open and missing, against what the
    review queue and the processed list of the helpdesk hold. Anything that does not add up is a problem."""
    accepted = [r for r in records if r.accepted is not None]
    processed = [r for r in accepted if r.found is not None]
    errors = [r for r in records if r.smtp_error is not None and r.accepted is None]
    unfinished = [r for r in accepted if r.found is None]
    report = {"planned": len(records), "accepted": len(accepted), "smtp_errors": len(errors), "processed": len(processed),
              "unfinished": len(unfinished), "in_window": sum(1 for r in accepted if r.accepted >= measure_from), "inbox": inbox, "problems": []}
    if errors:
        report["problems"].append(f"{len(errors)} of {len(records)} mails were refused by the mail server (SMTP errors)")
    if unfinished:
        report["problems"].append(f"{len(unfinished)} accepted mails stayed unfinished")
    if inbox.get("review"):
        report["problems"].append(f"{inbox['review']} mails of the measurement wait in the review queue")
    if inbox.get("ticket") != len(processed):
        report["problems"].append(f"the helpdesk lists {inbox.get('ticket')} processed mails of the measurement, the search found {len(processed)}")
    return report


def inbox_counts(client: Client, token: str) -> dict:
    """The mails of the measurement (the token is in their subject) per state in the inbox of the helpdesk."""
    counts = {"ticket": 0, "review": 0, "automatic": 0, "discarded": 0}
    for state in counts:
        before = None
        for _ in range(40):
            query = {"state": state, "limit": 100}
            if before:
                query["before"] = before
            page = client.call("GET", "/helpdesk/inbox", query=query).body
            counts[state] += sum(1 for message in page if token in (message.get("subject") or ""))
            if len(page) < 100:
                break
            before = page[-1]["receivedAt"]
    return counts


class MailFeeder:
    """The mail share of the background load (TASK-134, TASK-168): mails of a known contact reach the mailbox over SMTP, one at a
    random moment of every slot of 60/rate seconds. Each carries a marker word. The processing time is the time from the
    answer of the mail server to the end of the mail until the marker is found in the search for tickets, polled every
    second, so it includes the interval of the fetch. Every mail is kept with its times; the balance of planned, accepted,
    processed and open mails goes into the result."""

    def __init__(self, args, admin: Client | None):
        self.args = args
        self.token = f"tm{int(time.time()) % 10**8:08d}"
        self.seed = getattr(args, "mail_seed", 134)
        self.records: list[MailRecord] = []
        self.errors = 0
        self.failures: list[tuple[str, str]] = []
        self.inbox: dict = {}
        self.start = 0.0

    def mail(self, marker: str) -> bytes:
        domain = self.args.mail_from.split("@", 1)[1]
        return (f"Authentication-Results: {T15_AUTHSERV}; spf=pass smtp.mailfrom={domain}; dkim=pass header.d={domain}; "
                f"dmarc=pass header.from={domain}\r\n"
                f"From: Kontakt A <{self.args.mail_from}>\r\nTo: {self.args.mailbox_address}\r\nSubject: Messanfrage {marker}\r\n"
                f"Message-ID: <{marker}@{domain}>\r\nDate: {email_date()}\r\nContent-Type: text/plain; charset=utf-8\r\n\r\n"
                f"Guten Tag, bitte prüfen Sie {marker}. Der Drucker meldet einen Fehler.\r\n").encode("utf-8")

    def send(self, record: MailRecord) -> None:
        """Hands the mail to the mail server; the acceptance is the answer to the end of the mail, not the end of the connection."""
        record.submitted = time.monotonic()
        try:
            with smtplib.SMTP(self.args.smtp_host, self.args.smtp_port, timeout=15) as smtp:
                smtp.sendmail(self.args.mail_from, [self.args.mailbox_address], self.mail(record.marker))
                record.accepted = time.monotonic()
        except (OSError, smtplib.SMTPException) as error:
            if record.accepted is None:  # a failure while closing a connection does not undo an accepted mail
                record.smtp_error = f"{type(error).__name__}: {error}"
                self.errors += 1
                print(f"  mail {record.marker}: {record.smtp_error}", file=sys.stderr)

    def poll(self, sending_done: threading.Event, deadline: float) -> None:
        poller = Client(self.args.url)
        poller.login(self.args.admin, demo_password())
        while time.monotonic() < deadline:
            pending = [r for r in self.records if r.accepted is not None and r.found is None and not r.gave_up]
            if sending_done.is_set() and not pending:
                break
            for record in pending:
                found = poller.call("GET", "/search/tickets", query={"q": record.marker, "limit": 1}, expect=None)
                now = time.monotonic()
                if found.status == 200 and found.body.get("total", 0) >= 1:
                    record.found = now
                elif now - record.accepted > 300:
                    record.gave_up = True
            time.sleep(1)
        self.inbox = inbox_counts(poller, self.token)
        poller.close()

    def run(self, stop_at: float) -> None:
        self.start = time.monotonic() + 1
        times = mail_schedule(self.args.mails_per_minute, self.start, stop_at, self.seed)
        self.records = [MailRecord(index + 1, f"{self.token}n{index + 1}", planned) for index, planned in enumerate(times)]
        sending_done = threading.Event()
        poller = threading.Thread(target=run_guarded, args=("mail poll", lambda: self.poll(sending_done, stop_at + 360), self.failures), daemon=True)
        poller.start()
        for record in self.records:
            while (wait := record.planned - time.monotonic()) > 0:
                time.sleep(min(wait, 0.2))
            self.send(record)
        sending_done.set()
        poller.join()

    def samples(self, measure_from: float) -> list[Sample]:
        return mail_samples(self.records, measure_from)

    def summary(self, measure_from: float) -> dict:
        report = reconcile_mails(self.records, self.inbox, measure_from)
        report.update({"rate_per_minute": self.args.mails_per_minute, "seed": self.seed, "token": self.token,
                       "raw": mail_raw(self.records, self.start)})
        return report


def email_date() -> str:
    import email.utils
    return email.utils.formatdate(localtime=False)


def background_state(admin: Client) -> dict:
    """What the background tasks look like before and after a run: the jobs, the mail replies, the mailboxes and the age of
    the last backup point as the operations page of TASK-133 reports them. A failed read is recorded, not hidden."""
    state: dict = {"at": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime())}
    for name, path in (("operations", "/operations/overview"), ("jobs", "/jobs/summary")):
        response = admin.call("GET", path, expect=None)
        state[name] = response.body if response.status == 200 else {"status": response.status}
    return state


# ---------------------------------------------------------------------- command line

def main(argv: list[str]) -> None:
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--url", default=os.environ.get("TASK_MANAGER_URL", "http://localhost:8080"))
    parser.add_argument("--admin", default=os.environ.get("TASK_MANAGER_DEMO_ADMIN", "admin"),
                        help="login name given to bootstrap-admin")
    commands = parser.add_subparsers(dest="command", required=True)

    seed = commands.add_parser("seed", help="create a synthetic data set")
    seed.add_argument("--profile", choices=["demo", "reference", "reference-content"], default="demo",
                      help="reference-content adds only the wiki pages and requirements to an existing reference set")
    seed.add_argument("--one-time-password", help="one time password printed by bootstrap-admin, for the first login")
    seed.add_argument("--workers", type=int, default=8, help="parallel sessions for creating tickets")
    seed.add_argument("--projects", type=int, default=20)
    seed.add_argument("--tickets", type=int, default=90000)
    seed.add_argument("--accounts", type=int, default=100)
    seed.add_argument("--company-tags", type=int, default=1000)
    seed.add_argument("--project-tags", type=int, default=200)
    seed.add_argument("--tags-per-ticket", type=float, default=5.0, help="mean number of tags per ticket")
    seed.add_argument("--wiki-pages", type=int, default=2000)
    seed.add_argument("--requirements", type=int, default=10000)

    run = commands.add_parser("measure", help="measure with concurrent users on the reference data set")
    run.add_argument("--users", type=int, default=15)
    run.add_argument("--accounts", type=int, default=100, help="size of the reference account list")
    run.add_argument("--think", type=float, default=5.0, help="mean pause between two actions of one user, seconds")
    run.add_argument("--warmup", type=int, default=600)
    run.add_argument("--duration", type=int, default=1800)
    run.add_argument("--out", default=os.environ.get("TASK_MANAGER_RESULTS", "results"))
    run.add_argument("--t15", action="store_true", help="the full T15 profile of TASK-134: time booking, wiki editing, portal sessions, "
                     "mails in the background (run t15-setup before)")
    run.add_argument("--portal-users", type=int, default=0, help="sessions of portal accounts among --users (T15)")
    run.add_argument("--mails-per-minute", type=float, default=2.0, help="mails per minute from the background feeder (T15)")
    run.add_argument("--sla-probes", type=int, default=20, help="tickets that make escalation stages fall due inside the window (T15)")
    run.add_argument("--mail-seed", type=int, default=134, help="start value of the random send times of the mails (T15)")
    run.add_argument("--min-values", type=int, default=3, help="valid values per class, at least (the smoke profile lowers it)")
    run.add_argument("--min-share", type=float, default=0.3, help="and this share of the count the plan expects for the class")
    run.add_argument("--min-hit-share", type=float, default=0.5, help="free searches: share of the valid answers that must show a hit")
    run.add_argument("--no-values-below", type=float, default=0.0,
                     help="a class without any value is excused when the plan expects fewer actions of it (short runs only)")
    run.add_argument("--mix-tolerance", type=float, default=0.2, help="relative tolerance of a share of the mix, at least 2 points")
    run.add_argument("--coverage-expected", type=float, default=12.0,
                     help="a session needs a valid value of every class it should have done about this often")
    run.add_argument("--smtp-host", default="imap")
    run.add_argument("--smtp-port", type=int, default=3025)
    run.add_argument("--mail-from", default=T15_CUSTOMERS[0][1])
    run.add_argument("--mailbox-address", default="helpdesk@mess.example")
    # The measured build, written into the result so a run names exactly what it measured (TASK-110, H5).
    run.add_argument("--commit", default=os.environ.get("TASK_MANAGER_COMMIT"), help="commit the measured application was built from")
    run.add_argument("--build", default=os.environ.get("TASK_MANAGER_BUILD"), help="how the measured application was built and run")

    setup = commands.add_parser("t15-setup", help="prepare the reference set for the full T15 profile (TASK-134)")
    setup.add_argument("--portal-accounts", type=int, default=3)
    setup.add_argument("--portal-tickets", type=int, default=60, help="requests of the customers in the project R01")
    setup.add_argument("--sla-minutes", type=int, default=7, help="budget of the first response in the rule of the measurement, minutes")
    setup.add_argument("--imap-host", help="IMAP server of the measurement mailbox; without it no mailbox is set up")
    setup.add_argument("--imap-port", type=int, default=3143)
    setup.add_argument("--imap-user", default="helpdesk")
    setup.add_argument("--imap-password", default="secret")
    setup.add_argument("--mailbox-address", default="helpdesk@mess.example")

    files = commands.add_parser("fill-files", help="attach incompressible files to tickets of the project R01 (restore proof, TASK-134)")
    files.add_argument("--count", type=int, default=600)
    files.add_argument("--size-kb", type=int, default=1024)

    check = commands.add_parser("verify", help="check rights, conflict, search and session on the presentation data set")
    check.add_argument("--save", help="keep the session of anna in this file")
    check.add_argument("--resume", help="check the kept session again after a restart")

    args = parser.parse_args(argv)
    if args.command == "seed":
        if args.profile == "demo":
            seed_demo(args)
        elif args.profile == "reference":
            seed_reference(args)
        else:
            admin = admin_client(args)
            builder = Builder(admin, workers=args.workers)
            builder.credentials = (args.admin, demo_password())
            seed_reference_content(args, admin, builder)
    elif args.command == "verify":
        verify(args)
    elif args.command == "t15-setup":
        t15_setup(args)
    elif args.command == "fill-files":
        fill_files(args)
    else:
        finish(measure(args))


if __name__ == "__main__":
    try:
        main(sys.argv[1:])
    except (ApiError, UnclearOutcome) as error:
        raise SystemExit(f"stopped: {error}")
    except KeyboardInterrupt:
        raise SystemExit("interrupted")
