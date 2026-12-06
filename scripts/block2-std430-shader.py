from pathlib import Path
import re
import subprocess
import tempfile

root = Path(__file__).resolve().parents[1]
source = root / 'src/test/fixtures/block2/std430/layout.comp'
with tempfile.TemporaryDirectory() as temp:
    binary = Path(temp) / 'layout.spv'
    subprocess.run(['glslangValidator', '-V', str(source), '-o', str(binary)], check=True)
    subprocess.run(['spirv-val', '--target-env', 'vulkan1.0', str(binary)], check=True)
    text = subprocess.check_output(['spirv-dis', str(binary)], text=True)

members = {}
offsets = {}
for kind, ident, index, value in re.findall(r'OpMember(Name|Decorate)\s+(%\S+)\s+(\d+)\s+(?:Offset\s+)?("[^"]*"|\d+)', text):
    if kind == 'Name':
        members.setdefault(ident, {})[int(index)] = value.strip('"')
    else:
        offsets.setdefault(ident, {})[int(index)] = int(value)

def check_layout(names, expected):
    matches = [ident for ident, fields in members.items() if [fields[i] for i in sorted(fields)] == names and ident in offsets]
    if len(matches) != 1:
        raise AssertionError(f'Expected unique decorated type {names}; found {matches}')
    ident = matches[0]
    if offsets[ident] != dict(enumerate(expected)):
        raise AssertionError(f'{ident}: {offsets[ident]} != {expected}')
    return ident

check_layout(['a', 'b', 'c'], [0, 4, 8])
particle = check_layout(['enabled', 'flags', 'mass', 'id', 'energy'], [0, 4, 16, 24, 32])
arrays = re.findall(r'(%\S+)\s*=\s*OpTypeRuntimeArray\s+' + re.escape(particle) + r'\s*$', text, flags=re.MULTILINE)
if len(arrays) != 1 or not re.search(r'OpDecorate\s+' + re.escape(arrays[0]) + r'\s+ArrayStride\s+40\b', text):
    raise AssertionError('Expected Particle ArrayStride=40')
print('OK: SPIR-V offsets and array stride match std430 fixtures')
