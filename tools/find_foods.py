import json
d = json.load(open(r"app\src\main\assets\data\foods.json", encoding="utf-8"))
items = d if isinstance(d, list) else next((v for v in d.values() if isinstance(v, list)), [])
for f in items:
    if isinstance(f, dict) and ("啤酒" in f.get("name", "") or "虾" in f.get("name", "")):
        print(f["name"], "|", f.get("category"))
