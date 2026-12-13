"""Optional Windows build and offline Java tests. Requires JDK 25 and Minecraft Java 26.3."""
import argparse
import json
import os
from pathlib import Path
import shutil
import subprocess
import tempfile
import zipfile

ROOT = Path(__file__).resolve().parents[1]
SOURCE = ROOT / 'source'
APP = ROOT / 'app'

def check_classes(new, shipped):
    with zipfile.ZipFile(new) as built, zipfile.ZipFile(shipped) as old:
        if set(built.namelist()) != set(old.namelist()):
            raise ValueError('JAR entries differ')
        for name in built.namelist():
            if name.endswith('.class') and built.read(name) != old.read(name):
                raise ValueError('Different bytecode for ' + name)
        for archive in (built, old):
            if b'Premain-Class: WatchVPT' not in archive.read('META-INF/MANIFEST.MF'):
                raise ValueError('Wrong agent manifest')

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--minecraft', type=Path, default=Path(os.environ['APPDATA'])/'.minecraft')
    parser.add_argument('--jdk', type=Path, help='Path to JDK 25, otherwise uses PATH')
    parser.add_argument('--verify', action='store_true', help='Compare bytecode instead of replacing files')
    args = parser.parse_args()
    version = args.minecraft / 'versions' / '26.3' / '26.3'
    meta = json.loads(Path(str(version)+'.json').read_text('utf8'))
    libs = [Path(str(version)+'.jar')]
    for lib in meta['libraries']:
        rel = lib.get('downloads', {}).get('artifact', {}).get('path')
        if rel and (file := args.minecraft / 'libraries' / rel).is_file():
            libs.append(file)
    def cp(*paths):
        return os.pathsep.join(map(str, [*libs, *paths]))
    def run(name, *argv):
        exe = args.jdk/'bin'/(name+'.exe') if args.jdk else name
        subprocess.run([exe, *argv], check=True, cwd=ROOT)
    def compile_java(out, paths, *extra):
        run('javac', '-proc:none', '-encoding', 'UTF-8', '-cp', cp(*extra), '-d', out, *paths)
    with tempfile.TemporaryDirectory(prefix='vpt-build-') as tmp:
        main, skills, tests = (Path(tmp)/s for s in ('main','skill','test'))
        for directory in (main,skills,tests):
            directory.mkdir()
        skill_files = [SOURCE/'DiamondMiner.java', SOURCE/'Resource.java']
        test = SOURCE/'TestCommands.java'
        compile_java(main, sorted(set(SOURCE.glob('*.java')) - set(skill_files) - {test}))
        compile_java(skills, skill_files, main)
        compile_java(tests, [test], main)
        run('java', '-ea', '-cp', cp(main, tests), 'TestCommands')
        jar = Path(tmp)/'WatchVPT.jar'
        manifest = Path(tmp)/'MANIFEST.MF'
        manifest.write_text('Premain-Class: WatchVPT\n', encoding='ascii')
        run('jar', 'cfm', jar, manifest, '-C', main, '.')
        if args.verify:
            check_classes(jar, APP/jar.name)
            for file in skills.glob('*.class'):
                if file.read_bytes() != (APP/'skill'/file.name).read_bytes():
                    raise ValueError('Different bytecode for ' + file.name)
            print('PASS compiled Java classes match shipped files')
        else:
            (APP/'skill').mkdir(exist_ok=True)
            shutil.copyfile(jar, APP/jar.name)
            for file in skills.glob('*.class'):
                shutil.copyfile(file, APP/'skill'/file.name)
            print('Updated app/WatchVPT.jar and app/skill')
if __name__ == '__main__':
    main()

