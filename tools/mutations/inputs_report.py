#!/usr/bin/env python3
"""The table of inputs per route of the AI assistance (TASK-149, F6), generated from the input catalog and the contract.

For every operation of contracts/assist.openapi.yaml: each path variable, query parameter and body property with the number of cases
of contracts/cases/assist-inputs.json that cover it and the names of the classes, then the body as a whole, the method, the path
and the portal account. The numbers are counted, not typed, so the table cannot say more than the catalog holds. The cases run
against the real server (AssistDocumentsApiTest, AssistApiTest) and against the stand in of the browser tests (assist-cases.test.mjs).

    python3 tools/mutations/inputs_report.py            # prints the table as Markdown
"""
from __future__ import annotations

import collections
import json
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent.parent
CATALOG = ROOT / "contracts" / "cases" / "assist-inputs.json"
CONTRACT = ROOT / "contracts" / "assist.openapi.yaml"


def load_contract() -> dict:
    try:
        import yaml  # type: ignore
    except ImportError:  # the table needs the contract only for the method and path
        return {}
    return yaml.safe_load(CONTRACT.read_text(encoding="utf-8"))


def operations(contract: dict) -> dict[str, tuple[str, str]]:
    found: dict[str, tuple[str, str]] = {}
    for path, item in (contract.get("paths") or {}).items():
        for method, operation in item.items():
            if method != "parameters":
                found[operation["operationId"]] = (method.upper(), path)
    return found


def build() -> str:
    catalog = json.loads(CATALOG.read_text(encoding="utf-8"))
    cases = {entry["case"]: entry for entry in catalog["cases"]}
    names = sorted(cases)
    ops = operations(load_contract())
    lines = ["| Route | Eingabe | Art | Fälle | Klassen |", "|---|---|---|---|---|"]
    counted: set[str] = set()

    def row(route: str, label: str, kind: str, prefix: str, exclude: tuple[str, ...] = ()) -> None:
        found = [name for name in names if name.startswith(prefix) and not any(name[len(prefix):].startswith(skip) for skip in exclude)]
        counted.update(found)
        lines.append(f"| {route} | {label} | {kind} | {len(found)} | {', '.join(name[len(prefix):] for name in found)} |")

    for route in catalog["routes"]:
        key = route["key"]
        method, path = ops.get(route["operation"], ("?", "?"))
        title = f"`{method} {path}`"
        for variable in route["variables"]:
            row(title, f"Pfadvariable `{variable}`", "UUID oder Zahl", f"{key}_{variable}_")
        for query in route["queries"]:
            row(title, f"Parameter `{query}`", "Query", f"{key}_{query}_")
        for prop in route["properties"]:
            row(title, f"Eigenschaft `{prop}`", "Körper", f"{key}_{prop}_")
        if "text" in route["properties"]:
            row(title, "Eigenschaft `text` beim eigenen Ziel", "Körper", f"{key}_own_goal_text_")
        if route["properties"]:
            row(title, "Körper als Ganzes", "Körper", f"{key}_body_")
        row(title, "Methode", "405", f"{key}_with_", exclude=("a_trailing", "an_unknown"))
        row(title, "Pfad", "404", f"{key}_with_a_trailing_")
        row(title, "Portalkonto", "400, 403, 404, 405", f"{key}_portal_")
    own = [name for name in names if name.endswith("_with_an_unknown_tail") and name not in counted]
    counted.update(own)
    lines.append(f"| unbekannter Pfad unter `/ai` | je Gruppe | 404 | {len(own)} | {', '.join(own)} |")
    rest = [name for name in names if name not in counted]
    if rest:
        lines.append(f"| weitere Fälle | | | {len(rest)} | {', '.join(rest)} |")
    by_group = collections.Counter(entry["group"] for entry in catalog["cases"])
    outcome = collections.Counter((entry["status"], entry["code"]) for entry in catalog["cases"])
    lines.append("")
    lines.append(f"Fälle im Katalog: {len(cases)} ({', '.join(f'{group} {count}' for group, count in sorted(by_group.items()))}); "
                 f"in der Tabelle jeder genau einmal gezählt: {len(counted) + len(rest)}.")
    lines.append("")
    lines.append("Antworten des Servers in den Fällen: " + ", ".join(f"{status} {code or 'ok'} ({count})" for (status, code), count in sorted(outcome.items(), key=lambda item: (item[0][0], str(item[0][1])))) + ".")
    return "\n".join(lines)


if __name__ == "__main__":
    sys.stdout.write(build() + "\n")
