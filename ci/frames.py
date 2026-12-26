"""Summarize app-side and total timings from Android gfxinfo framestats."""
import json
import math
from pathlib import Path
import sys

def summarize(text):
    rows = []
    header = []
    for line in text.splitlines():
        if line.startswith("Flags,"):
            header = line.rstrip(",").split(",")
        elif line.startswith("0,") and header:
            row = dict(zip(header, map(int, line.rstrip(",").split(","))))
            draw = row["SwapBuffers"] - row["IntendedVsync"]
            total = row["FrameCompleted"] - row["IntendedVsync"]
            ui = row["SyncQueued"] - row["HandleInputStart"]
            if 0 <= ui <= draw <= total < 60_000_000_000:
                rows.append([ui/1e6, draw/1e6, total/1e6])
    out = {"samples": len(rows)}
    if rows:
        for i,name in enumerate(("ui", "to_swap", "complete")):
            values = sorted(row[i] for row in rows)
            for pct in (50,95):
                out[f"{name}_p{pct}_ms"]=round(values[math.ceil(len(rows)*pct/100)-1],2)
    return out

if __name__=="__main__":
    root=Path(sys.argv[1])
    data={p.stem:summarize(p.read_text()) for p in sorted(root.glob("*.txt")) if p.stem.endswith(("-drawer","-pages"))}
    (root/"timings.json").write_text(json.dumps(data,indent=2))
    print(json.dumps(data))
