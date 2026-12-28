"""Verify packaged content against this checkout, then record checksums."""
import hashlib, pathlib, zipfile, subprocess, json, sys
root = pathlib.Path(__file__).resolve().parent
out = root/'app/build/outputs'
apk = out/'apk/debug/app-debug.apk'
aab = out/'bundle/release/app-release.aab'
for file, prefix in [(apk, ''), (aab, 'base/')]:
    with zipfile.ZipFile(file) as archive:
        assert archive.testzip() is None
        for asset in (root.parent/'web').iterdir():
            if not asset.is_file(): continue
            expected = asset.read_bytes()
            if asset.name == 'main.mjs':
                expected += b'\n' + (root/'app/mobile.js').read_bytes()
            assert archive.read(prefix+'assets/'+asset.name) == expected, asset.name
        if file == aab:
            assert 'base/manifest/AndroidManifest.xml' in archive.namelist()
            assert not any(n.upper().startswith('META-INF/') and n.upper().endswith(('.RSA','.DSA','.EC','.SF')) for n in archive.namelist())
    digest = hashlib.sha256(file.read_bytes()).hexdigest()
    file.with_name(file.name+'.sha256').write_text(digest+'  '+file.name+'\n')
    print(file.name, digest)

# Read the compiled AAB manifest using bundletool, never the source XML.
import xml.etree.ElementTree as ET
manifest = ET.fromstring(subprocess.check_output(['java','-jar',sys.argv[1],'dump','manifest','--bundle='+str(aab)]))
ns = '{http://schemas.android.com/apk/res/android}'
assert manifest.get('package') == 'com.eshettahel.footballchampionship3d'
assert manifest.get(ns+'versionCode') == '1' and manifest.get(ns+'versionName') == '1.0.0'
assert manifest.find('uses-sdk').get(ns+'targetSdkVersion') == '36'
assert manifest.find('uses-sdk').get(ns+'minSdkVersion') == '28'
assert {p.get(ns+'name') for p in manifest.findall('uses-permission')} == {'android.permission.INTERNET'}
print('AAB manifest, permissions, unsigned release and bundled game verified')
