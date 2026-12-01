import re
import sys

path = sys.argv[1] if len(sys.argv) > 1 else "ui_now.xml"
x = open(path, encoding="utf-8").read()
ts = [t for t in re.findall(r'text="([^"]+)"', x) if t.strip()]
for t in ts:
    print(t)
