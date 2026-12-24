import pdfminer.ccitt as c, inspect, re
src=inspect.getsource(c)
tabs={'WHITE':{},'BLACK':{}}
for m in re.finditer(r'BitParser\.add\((WHITE|BLACK), (\d+), "([01]+)"\)',src):
    tabs[m.group(1)][int(m.group(2))]=m.group(3)
out=["// Generated from the ITU-T T.4 run-length code tables (via pdfminer.six ccitt.py).","#pragma once","#include <cstdint>","namespace g4 {","struct Code { uint16_t bits; uint8_t len; };"]
for name in ('WHITE','BLACK'):
    t=tabs[name]
    keys=sorted(t)
    term=[k for k in keys if k<64]; makeup=[k for k in keys if k>=64]
    assert term==list(range(64)), (name,len(term))
    assert makeup==list(range(64,2561,64)), (name, makeup[:5], makeup[-5:], len(makeup))
    out.append(f"static const Code {name.lower()}_term[64] = {{")
    out.append(",".join(f"{{0x{int(t[k],2):x},{len(t[k])}}}" for k in term)+"};")
    out.append(f"static const Code {name.lower()}_makeup[40] = {{ // 64..2560 step 64")
    out.append(",".join(f"{{0x{int(t[k],2):x},{len(t[k])}}}" for k in makeup)+"};")
out.append("}")
import os, sys
open(sys.argv[1] if len(sys.argv) > 1 else os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'native', 'g4tables.h'), 'w').write("\n".join(out)+"\n")
print({k:len(v) for k,v in tabs.items()})
