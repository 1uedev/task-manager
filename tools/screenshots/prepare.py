"""Additions for the screenshots of TASK-152 on top of `demo seed --profile demo`; not part of the demo data.

Gives the groups Verwaltung Demo and Projektleitung the time and AI actions and Entwicklung `time.book` and `ai.use`,
books six synthetic time entries of the admin in the current week and enters the local AI stand-in (ai_standin.py)
as Ollama access with one model for all four use cases. Run once after the demo data:

    TASK_MANAGER_URL=http://localhost:8080 TASK_MANAGER_DEMO_PASSWORD=... python3 -I tools/screenshots/prepare.py
"""
import datetime
import os
import sys

sys.path.insert(0, os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "demo"))
import demo  # noqa: E402

admin = demo.Client(os.environ.get("TASK_MANAGER_URL", "http://localhost:8080"))
admin.login("admin", demo.demo_password())

groups = admin.call("GET", "/permissions/groups").body
groups = groups["items"] if isinstance(groups, dict) else groups
group = {g["name"]: g["id"] for g in groups}
actions = {"Verwaltung Demo": ["time.book", "time.read", "time.manage", "ai.use"],
           "Projektleitung": ["time.book", "time.read", "time.manage", "ai.use"],
           "Entwicklung": ["time.book", "ai.use"]}
for name, names in actions.items():
    for action in names:
        admin.call("PUT", f"/permissions/groups/{group[name]}/actions", {"action": action, "projectId": None, "enabled": True})

projects = {p["key"]: p["id"] for p in admin.call("GET", "/projects").body}
today = datetime.date.today()
monday = today - datetime.timedelta(days=today.weekday())
bookings = [(0, "HELP", 1, 45, "Drucker vor Ort geprüft"), (0, "WEB", 2, 90, "Startseite überarbeitet"),
            (1, "APP", 1, 120, "Anmeldung im Test nachgestellt"), (1, "HELP", 2, 30, "Rückfrage an die Kundin"),
            (2, "WEB", None, 60, "Abstimmung mit dem Fachbereich"), (3, "APP", 3, 75, "Fehleranalyse")]
for offset, key, number, minutes, text in bookings:
    day = min(monday + datetime.timedelta(days=offset), today)
    admin.call("POST", f"/time/projects/{projects[key]}/entries",
               {"date": day.isoformat(), "minutes": minutes, "description": text, "ticketNumber": number})

provider = admin.call("POST", "/ai/admin/providers", {"kind": "ollama", "name": "Ollama lokal",
                                                       "baseUrl": "http://127.0.0.1:11434", "dataPath": "local"}).body
model = admin.call("POST", "/ai/admin/models", {"providerId": provider["id"], "name": "Demo Modell", "modelKey": "demo-modell",
                                                "contextTokens": 32000, "outputTokens": 4000}).body
for use_case in ("ticket_summary", "reply_draft", "requirement_review", "wiki_revision"):
    assignments = admin.call("GET", "/ai/admin/assignments").body
    assignments = assignments["items"] if isinstance(assignments, dict) else assignments
    current = next(a for a in assignments if a["useCase"] == use_case)
    admin.call("PUT", f"/ai/admin/assignments/{use_case}", {"modelId": model["id"], "enabled": True},
               headers={"If-Match": f'"{current["version"]}"'})
print("prepared: time and AI rights, 6 time entries, AI stand-in for all four use cases")
