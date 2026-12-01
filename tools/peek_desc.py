import re, sys
x = open(sys.argv[1], encoding="utf-8").read()
for m in re.finditer(r'<node[^>]*>', x):
    t = m.group(0)
    cd = re.search(r'content-desc="([^"]+)"', t)
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', t)
    if cd and b:
        print(cd.group(1), b.groups())
