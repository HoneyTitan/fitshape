import re, sys
x = open(sys.argv[1], encoding="utf-8").read()
needle = sys.argv[2] if len(sys.argv) > 2 else "保存"
for m in re.finditer(r"<node[^>]*>", x):
    t = m.group(0)
    a = re.search(r'text="([^"]+)"', t)
    b = re.search(r'bounds="\[(\d+),(\d+)\]\[(\d+),(\d+)\]"', t)
    if a and b and needle in a.group(1):
        print(a.group(1), b.groups())
