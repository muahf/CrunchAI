import json
import urllib.request

jid = 153253898002
with urllib.request.urlopen(f"https://api.github.com/repos/muahf/CrunchAI/actions/jobs/{jid}") as response:
    job = json.load(response)
print(job["name"], job["conclusion"], job.get("started_at"), job.get("completed_at"))
for step in job.get("steps", []):
    print(f"  {step['number']:02d} {step['conclusion']} {step['name']}")
with urllib.request.urlopen(f"https://api.github.com/repos/muahf/CrunchAI/check-runs/{jid}/annotations") as response:
    notes = json.load(response)
print("--- annotations", len(notes))
for note in notes:
    print(note.get("annotation_level"), (note.get("message") or "")[:2000])
