from pathlib import Path
import re
import subprocess
import sys
import tempfile

root = Path(__file__).resolve().parents[1]
source = root / 'src/test/fixtures/block2/gpu-layout/layout.comp'
manifest = Path(sys.argv[1]).read_text(encoding='utf-8')
expected = {(kind, name): int(value) for kind, name, value in re.findall(r'^(offset|stride|matrix) (\w+) (\d+)$', manifest, re.M)}
with tempfile.TemporaryDirectory() as temp:
    binary = Path(temp) / 'layout.spv'
    subprocess.run(['glslangValidator', '-V', str(source), '-o', str(binary)], check=True)
    subprocess.run(['spirv-val', '--target-env', 'vulkan1.0', str(binary)], check=True)
    text = subprocess.check_output(['spirv-dis', str(binary)], text=True)

def unique(pattern):
    found = re.findall(pattern, text, re.M)
    if len(found) != 1:
        raise AssertionError(f'Expected unique {pattern}: {found}')
    return found[0]

record = unique(r'OpName\s+(%\S+)\s+"Record"')
fields = {int(i): name for i, name in re.findall(r'OpMemberName\s+' + re.escape(record) + r'\s+(\d+)\s+"(\w+)"', text)}
actual = {}
for i, name in fields.items():
    actual['offset', name] = int(unique(r'OpMemberDecorate\s+' + re.escape(record) + rf'\s+{i}\s+Offset\s+(\d+)\b'))
    if name in ('m2', 'm3', 'm4', 'matrices'):
        actual['matrix', name] = int(unique(r'OpMemberDecorate\s+' + re.escape(record) + rf'\s+{i}\s+MatrixStride\s+(\d+)\b'))
        unique(r'(OpMemberDecorate\s+' + re.escape(record) + rf'\s+{i}\s+ColMajor)\b')

def stride(array):
    return int(unique(r'OpDecorate\s+' + re.escape(array) + r'\s+ArrayStride\s+(\d+)\b'))

def runtime_stride(type_id):
    return stride(unique(r'(%\S+)\s*=\s*OpTypeRuntimeArray\s+' + re.escape(type_id) + r'\s*$'))

actual['stride', 'Record'] = runtime_stride(record)
record_types = unique(re.escape(record) + r'\s*=\s*OpTypeStruct\s+([^\n]+)').split()
by_name = {name: record_types[i] for i, name in fields.items()}
vec3 = by_name['v3']
mat3 = by_name['m3']
actual['stride', 'vec3'] = runtime_stride(vec3)
actual['stride', 'mat3'] = runtime_stride(mat3)
outer = by_name['grid']
inner = unique(re.escape(outer) + r'\s*=\s*OpTypeArray\s+(%\S+)\s+%\S+\s*$')
inner_type = unique(re.escape(inner) + r'\s*=\s*OpTypeArray\s+(%\S+)\s+%\S+\s*$')
assert inner_type == vec3
assert stride(inner) == actual['stride', 'vec3']
actual['stride', 'row'] = stride(outer)
assert stride(by_name['matrices']) == actual['stride', 'mat3']
if actual != expected:
    raise AssertionError(f'Irkut: {expected}\nSPIR-V: {actual}')
print(f'OK: {len(actual)} Irkut/SPIR-V offsets and strides + array element types and column-major order')
