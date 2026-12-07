"""Stand-in for an Ollama server for the screenshots of TASK-152, never for an operation.

Answers every chat with a fixed suggestion per use case in the strict JSON the application expects, so the four AI
functions can be shown without a model. Listens only on 127.0.0.1:11434; the application must allow plain http for
this host (TASK_MANAGER_AI_PLAIN_HTTP_HOSTS=127.0.0.1). Writes nothing to disk. The texts are fixed and do not come
from the sources; the pictures show the interface, not the quality of a model."""
import json
import re
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

SRC = re.compile(r'<source id="(S\d+)" label="([^"]*)" marker="[^"]*">\n(.*?)\n</source', re.S)

def answer(system, user):
    sources = SRC.findall(user)
    ids = [s[0] for s in sources] or ["S1"]
    first, second = ids[0], ids[min(1, len(ids) - 1)]
    en = "Data block:" in user
    if '"state"' in system:
        if en:
            return {"state": [{"text": "The customer reports that the printer on the second floor no longer prints since the update.", "sources": [first]},
                              {"text": "Support has already asked for the model number.", "sources": [second]}],
                    "open": [{"text": "Is the printer reachable in the network?", "sources": [second]}]}
        return {"state": [{"text": "Die Kundin meldet, dass der Drucker im zweiten Stock seit dem Update nicht mehr druckt.", "sources": [first]},
                          {"text": "Der Support hat bereits nach der Modellnummer gefragt.", "sources": [second]}],
                "open": [{"text": "Ist der Drucker im Netzwerk erreichbar?", "sources": [second]},
                         {"text": "Betrifft das Problem weitere Arbeitsplätze?", "sources": [first]}]}
    if '"body"' in system:
        body = ("thank you for your message. We are looking into the printer and will get back to you today. "
                "Could you please send us the model number shown on the display?") if en else (
                "vielen Dank für Ihre Nachricht. Wir prüfen den Drucker und melden uns noch heute bei Ihnen. "
                "Könnten Sie uns bitte die Modellnummer senden, die auf dem Display steht?")
        return {"body": body, "questions": ["Modellnummer des Druckers"] if not en else ["model number of the printer"],
                "notes": ["Ob ein Techniker vor Ort nötig ist, steht noch nicht fest."] if not en else ["Whether a technician is needed is still open."],
                "sources": [first]}
    if '"findings"' in system:
        text = sources[0][2] if sources else ""
        words = re.findall(r"\S+", text)
        location = " ".join(words[:6]) if words else "Beschreibung"
        return {"findings": [
            {"kind": "not_measurable", "location": location, "reason": "Die Stelle nennt keinen messbaren Zielwert.",
             "suggestion": None, "sources": [first]},
            {"kind": "missing_criterion", "location": "Abnahmekriterien", "reason": "Es fehlt ein Kriterium für den Fehlerfall.",
             "suggestion": None, "sources": [first]}]}
    if '"text"' in system:
        text = sources[0][2] if sources else ""
        return {"text": text.rstrip() + ("\n\nDiese Seite wird bei jeder Änderung des Ablaufs geprüft." if not en else
                                          "\n\nThis page is reviewed whenever the process changes."),
                "notes": ["Einen Satz zur Pflege ergänzt."] if not en else ["Added a sentence about maintenance."]}
    return {}

class H(BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def _send(self, obj):
        data = json.dumps(obj).encode()
        self.send_response(200); self.send_header("Content-Type", "application/json"); self.send_header("Content-Length", str(len(data)))
        self.end_headers(); self.wfile.write(data)
    def do_GET(self):
        self._send({"models": [{"name": "demo-modell:latest"}]})
    def do_POST(self):
        body = json.loads(self.rfile.read(int(self.headers.get("Content-Length", 0))) or b"{}")
        msgs = body.get("messages", [])
        system = next((m["content"] for m in msgs if m["role"] == "system"), "")
        user = next((m["content"] for m in msgs if m["role"] == "user"), "")
        self._send({"model": body.get("model"), "message": {"role": "assistant", "content": json.dumps(answer(system, user), ensure_ascii=False)},
                    "done": True, "done_reason": "stop", "prompt_eval_count": 900, "eval_count": 120})

ThreadingHTTPServer(("127.0.0.1", 11434), H).serve_forever()
