from pathlib import Path
import sys,re
root=Path(sys.argv[1] if len(sys.argv)>1 else '.').resolve()
f=root/'app/src/main/AndroidManifest.xml'
try:
 s=f.read_text(encoding='utf-8')
 pattern=r'\s+android:appCategory="game"'
 # Also support lower-case spelling in manifest as seen in repository viewer.
 t,n=re.subn(pattern,'',s,count=1,flags=re.I)
 if n!=1: raise ValueError('Expected one game category; nothing changed')
 f.write_text(t,encoding='utf-8')
 print('SUCCESS: removed appCategory=game for isolated parked launcher experiment')
except Exception as e:
 print('FAILED:',e);sys.exit(1)
