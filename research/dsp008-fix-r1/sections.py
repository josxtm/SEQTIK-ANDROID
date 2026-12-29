# SPDX-License-Identifier: GPL-3.0-only
"""Compare all allocated sections in little-endian ELF64 inputs before final link."""
import struct
import sys
from pathlib import Path

def allocated(path):
    data = Path(path).read_bytes()
    if data[:6] != b'\x7fELF\x02\x01':
        raise ValueError(path)
    off = struct.unpack_from('<Q',data,40)[0]
    size,n,names = struct.unpack_from('<HHH',data,58)
    sections = [struct.unpack_from('<IIQQQQIIQQ',data,off+i*size) for i in range(n)]
    base = sections[names][4]
    result = []
    for label,kind,flags,addr,start,length,_,_,align,_ in sections:
        if flags & 2:
            name = data[base+label:].split(b'\0',1)[0].decode()
            result.append((name,kind,flags,addr,align,length,data[start:start+length]))
    if not any(row[0]=='.text.private_block32' for row in result):
        raise ValueError("private kernel missing")
    return result

a,b = map(allocated,sys.argv[1:])
if a != b:
    sys.exit("allocated sections changed")
print(sys.argv[1],len(a),"allocated sections identical before final link")

