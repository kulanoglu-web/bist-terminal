import json, shutil, sys
from pathlib import Path
src,dst=map(Path,sys.argv[1:])
dst.mkdir(parents=True,exist_ok=True)
scan=json.loads((src/'scan.json').read_text())
assert isinstance(scan.get('u'),str) and len(scan['rows'])>100, 'Incomplete market scan'
symbols={r['t'] for r in scan['rows']}
assert 'THYAO' in symbols, 'Missing reference symbol'
for name in ['scan.json','agent.json','agent-sim.json','ctx.json','reports.json']:
    f=src/name
    if f.exists():
        json.loads(f.read_text())
        shutil.copy2(f,dst/name)
counts={}
for folder in ['d','c','i']:
    (dst/folder).mkdir(exist_ok=True)
    total=0
    for f in (src/folder).glob('*.json'):
        if f.stem not in symbols: continue
        try:
            data=json.loads(f.read_text())
            if not isinstance(data,dict): continue
            if folder in ('d','i') and len(data.get('b',[]))<60: continue
            shutil.copy2(f,dst/folder/f.name)
            total+=1
        except (ValueError,OSError) as exc:
            print('Excluded invalid snapshot',f.name,str(exc))
    counts[folder]=total
assert counts['d']>=100, counts
assert len(json.loads((dst/'d'/'THYAO.json').read_text())['b'])>=260
print('Market snapshot',scan['u'],len(symbols),'symbols',counts)
