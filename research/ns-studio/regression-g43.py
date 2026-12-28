"""Rebind generated R4 regression copies to GUI R6 toolbar; retain assertions.

Run after the R5 dialog adaptation and before javac. Does not modify archived tests.
"""
from pathlib import Path
import re,sys
out=Path(sys.argv[1] if len(sys.argv)>1 else 'out/regression-r6')
q=out/'TestStudioR4.java'
s=q.read_text()
# Pistas now supports direct clipboard insertion without changing the view.
# This legacy case explicitly continues in Piano, retaining its original coordinates.
s=s.replace('f.tap(1092,73);assertEquals(1,f.r.e.clip.size());f.tap(336,24);f.tap(482,551);',
    'f.tap(1092,73);assertEquals(1,f.r.e.clip.size());f.tap(336,24);f.tap(231,683);f.tap(482,551);')
s=s.replace('900+48*j','876+42*j').replace('900+48*i','876+42*i')
map_x={900:876,948:918,996:960,997:960,1044:1002,1045:1002,1092:1044,1093:1044,
       1140:1170,1141:1170,1188:1212,1189:1212,1191:1212,1236:1254,1237:1254}
# Match only touch coordinates, not note ticks or audio fixture data.
s=re.sub(r'(f\.(?:tap\(|event\(0,))('+ '|'.join(map(str,map_x))+r'),73\b',
         lambda m:m.group(1)+str(map_x[int(m.group(2))])+',73',s)
s=s.replace('f.tap(336,24)','f.tap(1086,73)').replace('MotionEvent.obtain(0,600,1,1566,121,0)','MotionEvent.obtain(0,600,1,1503,121,0)')
q.write_text(s)
q=out/'TestHelpR4.java'
s=q.read_text().replace('996,1044,1140,1188,1236','960,1002,1170,1212,1254').replace('193,495,570,670,830,900,948,996,1044,1092,1140','193,495,570,670,830,876,918,960,1002,1044,1170')
s=s.replace('1140,73','1170,73').replace('1165,73','1195,73')
q.write_text(s)
