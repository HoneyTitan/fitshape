import json
from pathlib import Path

p = Path(r"tools\testdata\seed_raw.txt")
d = json.loads(p.read_text(encoding="utf-8-sig"))
Path(r"tools\testdata\seed.json").write_text(json.dumps(d, ensure_ascii=False, indent=2), encoding="utf-8")
print("top keys:", list(d.keys()))
print("profile keys:", list(d["profile"].keys()))
print("plan days:", len(d["plan"]["days"]), "meals:", len(d["meals"]), "logs:", len(d["logs"]), "workouts:", len(d["workouts"]))
print("dailyActivity:", d.get("dailyActivity"))
print("healthProfile:", d.get("healthProfile"))
print("tabooReminded:", d.get("tabooReminded"))
