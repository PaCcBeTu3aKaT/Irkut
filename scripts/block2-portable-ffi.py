import argparse
import os
import pathlib
import shutil
import subprocess
import sys
import tempfile

ROOT = pathlib.Path(__file__).resolve().parents[1]
FIXTURES = ROOT / 'src/test/fixtures/block2'
WINDOWS = os.name == 'nt'
DARWIN = sys.platform == 'darwin'


def run(command, cwd=ROOT, timeout=180):
    process = subprocess.run([str(x) for x in command], cwd=cwd, encoding='utf-8', errors='replace', stdout=subprocess.PIPE, stderr=subprocess.PIPE, timeout=timeout)
    if process.returncode:
        raise RuntimeError(f'{command[0]} returned {process.returncode}\n{process.stdout}\n{process.stderr}')
    return process.stdout.strip()


def compile_irkt(tmp):
    classes = tmp / 'compiler'
    classes.mkdir()
    sources = sorted((ROOT / 'src/main/java').rglob('*.java'))
    argfile = tmp / 'sources.txt'
    argfile.write_text('\n'.join('"' + x.as_posix() + '"' for x in sources) + '\n', encoding='utf-8')
    run(['javac', '-J-Dfile.encoding=UTF-8', '--release', '27', '-encoding', 'UTF-8', '-d', classes, '@' + str(argfile)])
    jar = tmp / 'irkut.jar'
    run(['jar', '--create', '--file', jar, '--main-class', 'irkut.cli.Main', '-C', classes, '.'])
    return jar


def compile_c(tmp, name, files, exports, pthread=False):
    library = tmp / (name + ('.dll' if WINDOWS else '.dylib' if DARWIN else '.so'))
    if WINDOWS:
        definition = tmp / (name + '.def')
        definition.write_text('EXPORTS\n' + '\n'.join(exports) + '\n', encoding='ascii')
        run(['cl', '/nologo', '/O2', '/LD', '/std:c11', '/utf-8', *files, '/link', '/DEF:' + str(definition), '/OUT:' + str(library)], cwd=tmp)
    else:
        run(['cc', '-std=c11', '-O2', '-dynamiclib' if DARWIN else '-shared', '-fPIC', *(['-pthread'] if pthread else []), *files, '-o', library, '-lm'], cwd=tmp)
    return library


def check_output(actual, expected, label):
    if actual.splitlines() != expected.splitlines():
        raise AssertionError(f'{label}\nExpected:\n{expected}\nActual:\n{actual}')
    print('OK:', label, flush=True)


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument('--build', action='store_true')
    args = parser.parse_args()
    if WINDOWS and not shutil.which('cl'):
        parser.error('MSVC cl must be in PATH (x64 developer environment)')
    with tempfile.TemporaryDirectory(prefix='irkut-ffi-') as name:
        tmp = pathlib.Path(name)
        jar = compile_irkt(tmp) if args.build else ROOT / 'dist/irkut-compiler.jar'
        library = compile_c(tmp, 'portable', [FIXTURES / 'ffi/native.c', FIXTURES / 'final/abi.c', FIXTURES / 'portable/math.c'], 'i8 i16 u16 i64 f32 f64 boolean_not sum store callback callback2 callback64 callback_double callback_void point_sum point_set shift particle pointer read_pointer shift_particle next_ptr wrong_ptr null_ptr irkut_test_fma irkut_test_abs'.split())
        vector_lib = compile_c(tmp, 'vectors', [FIXTURES / 'gpu-layout/host.c'], ['vector_add', 'matrix_identity'])
        async_lib = compile_c(tmp, 'workers', [FIXTURES / ('portable/async_windows.c' if WINDOWS else 'async/native.c')], 'start release_workers stop result'.split(), pthread=not WINDOWS)
        primitive = (FIXTURES / 'ffi/native.irk').read_text(encoding='utf-8').replace('библиотека = "m", символ = "fma"', 'библиотека = "__LIB__", символ = "irkut_test_fma"').replace('библиотека = "c", символ = "abs"', 'библиотека = "__LIB__", символ = "irkut_test_abs"')
        cases = [
            ('primitive', primitive, library, '10.0\n42\n12\n2000\nЖ\n42\n2.5\n3.5\ntrue\n42\n42\n30\n42\n42\n42\n42\n42.0\ncallback\n42\n100\nSoA rejected\ncallback failure caught'),
            ('aggregate', (FIXTURES / 'final/abi.irk').read_text(encoding='utf-8'), library, '16\n26\n54\n42\n14\n20\n30\n8\n42\n0\nbounds rejected'),
            ('vector-matrix', (FIXTURES / 'gpu-layout/ffi.irk').read_text(encoding='utf-8'), vector_lib, '6.0\n4.0\n3.0'),
            ('async', (FIXTURES / 'async/native.irk').read_text(encoding='utf-8'), async_lib, 'registration required\ntrue\nduplicate registration rejected\n40\n42\nfalse\nasync failure caught\n0'),
        ]
        for case, source, lib, expected in cases:
            path = tmp / (case + '.irk')
            path.write_text(source.replace('__LIB__', lib.as_posix()), encoding='utf-8')
            for mode in ('opt', 'no-opt'):
                actual = run(['java', '-Dfile.encoding=UTF-8', '-Dstdout.encoding=UTF-8', '-Dstderr.encoding=UTF-8', '-jar', jar, 'run', path, '--output', tmp / (case + '-' + mode), '--jvm-arg', '--enable-native-access=ALL-UNNAMED', '--jvm-arg', '-Xverify:all', *(['--no-opt'] if mode == 'no-opt' else [])])
                check_output(actual, expected, case + '/' + mode)
        classes = tmp / 'test-classes'
        classes.mkdir()
        run(['javac', '--release', '27', '-encoding', 'UTF-8', '-cp', jar, '-d', classes, FIXTURES / 'async/AsyncVerification.java', FIXTURES / 'native-contracts/NativeBindingVerification.java'])
        actual = run(['java', '--enable-native-access=ALL-UNNAMED', '-Xverify:all', '-cp', os.pathsep.join(map(str, (classes, jar))), 'иркут.память.AsyncVerification', async_lib])
        check_output(actual, 'OK: 18 async lifecycle checks', 'async lifecycle')
        actual = run(['java', '--enable-native-access=ALL-UNNAMED', '-Xverify:all', '-cp', os.pathsep.join(map(str, (classes, jar))), 'иркут.память.NativeBindingVerification'])
        check_output(actual, 'OK: 15 invalid native binding signatures rejected before lookup', 'native signature validation')


if __name__ == '__main__':
    main()
