import argparse
import hashlib
import json
import os
import re
from pathlib import Path
import shutil
import subprocess
import tempfile
import zipfile

from native import position_independent

ROOT = Path(__file__).resolve().parent


def digest(path):
    with path.open('rb') as source:
        return hashlib.file_digest(source, 'sha256').hexdigest()


def apply_edits(game):
    changes = json.loads((ROOT / 'edits.json').read_text(encoding='utf8'))
    for name, (expected, edits) in changes.items():
        target = game / name
        original = target.read_text(encoding='utf8')
        if hashlib.sha256(original.encode()).hexdigest() != expected:
            raise ValueError('Unexpected decoded file: ' + name)
        lines = original.splitlines()
        for start, end, replacement in reversed(edits):
            lines[start:end] = replacement
        target.write_text('\n'.join(lines) + '\n', encoding='utf8', newline='\n')


def remove_legacy_social_credentials(game):
    helper = game / 'smali/com/sigames/fmh2013/twitterhelper/TwitterHelper.smali'
    source = helper.read_text(encoding='utf8')
    pattern = r'(?m)^(    const-string v[01], )"[a-zA-Z0-9_+/=-]{20,}"$'
    cleaned, count = re.subn(pattern, r'\1""', source)
    if count != 4:
        raise ValueError('Unexpected legacy social SDK layout')
    helper.write_text(cleaned, encoding='utf8', newline='\n')


def run(*args):
    subprocess.run(args, check=True)


def build(args, temp):
    original = temp / 'FMH2013-4.3-original.apk'
    game = temp / 'game'
    classes = temp / 'classes'
    classes.mkdir()
    shutil.copyfile(args.apk, original)
    run('java', '-jar', args.apktool, 'd', '-o', game, original)
    apply_edits(game)
    remove_legacy_social_credentials(game)
    for abi in ('armeabi', 'armeabi-v7a'):
        library = game / 'lib' / abi / 'libpisdlib.so'
        library.write_bytes(position_independent(library.read_bytes()))
    shutil.copyfile(args.retina, game / 'assets/retina_pics.zip')
    run('javac', '-encoding', 'UTF-8', '--release', '8', '-classpath', args.android,
        '-d', classes, *sorted((ROOT / 'src').glob('*.java')))
    run('javac', '--release', '8', '-classpath', classes, '-d', temp, ROOT / 'tests/CheckViewport.java')
    run('java', '-ea', '-cp', os.pathsep.join(map(str, [classes, temp])), 'com.sigames.fmh2013.CheckViewport')
    with zipfile.ZipFile(temp / 'extra.jar', 'w') as compiled:
        for path in sorted(classes.rglob('*.class')):
            compiled.write(path, path.relative_to(classes))
    d8 = args.tools / 'lib/d8.jar'
    run('java', '-cp', d8, 'com.android.tools.r8.D8', '--min-api', '24', '--lib', args.android,
        '--output', temp / 'extra.zip', temp / 'extra.jar')
    base = temp / 'base.apk'
    run('java', '-jar', args.apktool, 'b', game, '-o', base)
    with zipfile.ZipFile(temp / 'extra.zip') as extra, zipfile.ZipFile(base, 'a') as bundle:
        bundle.writestr('classes2.dex', extra.read('classes.dex'))
    align = args.tools / ('zipalign.exe' if os.name == 'nt' else 'zipalign')
    aligned = temp / 'aligned.apk'
    run(align, '-P', '16', '4', base, aligned)
    run(align, '-c', '-P', '16', '4', aligned)
    with zipfile.ZipFile(aligned) as bundle:
        assets = {name for name in bundle.namelist() if name.startswith('assets/')}
        if assets != {'assets/data.zip', 'assets/retina_pics.zip'} or bundle.testzip():
            raise ValueError('Unexpected assets or corrupt APK')
    with aligned.open('rb') as source, args.out.open('xb') as output:
        shutil.copyfileobj(source, output)
    print('Unsigned APK SHA-256:', digest(args.out))


def main():
    if not __debug__:
        raise RuntimeError('Python assertions must be enabled')
    parser = argparse.ArgumentParser()
    for name in ('apk', 'retina', 'apktool', 'android', 'tools', 'out'):
        parser.add_argument('--' + name, required=True, type=Path)
    args = parser.parse_args()
    expected = {
        'apk': 'ac634963fc312b0d97463548adbd527e7ed48cdcdb6f45dfef08117d1f309a36',
        'retina': 'd5b5968c867bee731e37612733712b5c0253bfa89f35c58f92e01851fbb794f7',
        'apktool': 'dbf930b076c6b9be08d57c449cacefc3bdd6b71ebd59b3066fc0e1f5b14f9423',
    }
    for name, fingerprint in expected.items():
        if digest(getattr(args, name)) != fingerprint:
            parser.error('Unsupported input: ' + name)
    if args.out.exists():
        parser.error('Choose a new output file')
    with tempfile.TemporaryDirectory(prefix='fmh-build-') as directory:
        build(args, Path(directory))


if __name__ == '__main__':
    main()
