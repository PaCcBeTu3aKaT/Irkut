"""Create a portable Irkut archive from a successful JDK 27 build."""
import hashlib, subprocess, sys
from pathlib import Path
from zipfile import ZipFile, ZIP_DEFLATED

root=Path(__file__).resolve().parents[1]
version='2.2.0'
jar=root/'dist/irkut-compiler.jar'
if subprocess.check_output(['java','-jar',str(jar),'--version'],text=True).strip()!=version:
    sys.exit('Wrong compiler version')
math_jar=root/'lib/commons-math3-3.6.1.jar'
if hashlib.sha256(math_jar.read_bytes()).hexdigest() != '1e56d7b058d28b65abd256b8458e3885b674c1d588fa43cd7d1cbb9c7ef2b308':
    sys.exit('Commons Math 3.6.1 checksum mismatch')
for required in ('irkut-science-commons.jar','licenses/commons-math3/LICENSE.txt','licenses/commons-math3/NOTICE.txt'):
    if not (root/'lib'/required).is_file():
        sys.exit('Missing dependency or notice: '+required)
files=[root/p for p in ['irkut','irkut.ps1','irkut.cmd','README.md','LICENSE','dist/irkut-compiler.jar','docs/LIBRARIES.md']]
for d in ['lib','examples','docs/libraries']:
    files+=sorted(p for p in (root/d).rglob('*') if p.is_file() and not {'.gradle','build','__pycache__','gradle-java-interop'}.intersection(p.parts))
target=root/'dist'/f'Irkut-{version}.zip'
files.sort(key=lambda f:f.relative_to(root).as_posix())
with ZipFile(target,'w',ZIP_DEFLATED,compresslevel=9) as z:
    sums=[]
    for f in files:
        name=f.relative_to(root).as_posix()
        sums.append(hashlib.sha256(f.read_bytes()).hexdigest()+'  '+name)
        z.write(f,f'Irkut-{version}/'+name)
    z.writestr(f'Irkut-{version}/SHA256SUMS','\n'.join(sums)+'\n')
with ZipFile(target) as z:
    if z.testzip(): raise RuntimeError('archive damaged')
target.with_suffix('.zip.sha256').write_text(hashlib.sha256(target.read_bytes()).hexdigest()+'  '+target.name+'\n')
print(target)
