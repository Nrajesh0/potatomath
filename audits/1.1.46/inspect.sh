#!/usr/bin/env bash
set -euo pipefail
cd "$(mktemp -d)"
curl --retry 3 --max-time 120 -fsSL https://github.com/Nrajesh0/potatomath/releases/download/v1.1.46/Potato-Math-1.1.46-play.aab -o app.aab
curl --retry 3 --max-time 120 -fsSL https://github.com/google/bundletool/releases/download/1.18.3/bundletool-all-1.18.3.jar -o tool.jar
echo '4037d201e2d7e87b32cf0c0f2648d1fc94c4872fad0ab0043d0d5c7440490b9a  app.aab' | sha256sum -c
echo 'a099cfa1543f55593bc2ed16a70a7c67fe54b1747bb7301f37fdfd6d91028e29  tool.jar' | sha256sum -c
LC_ALL=C jarsigner -verify app.aab > signature.txt
grep -F 'jar verified.' signature.txt
java -jar tool.jar validate --bundle=app.aab
java -jar tool.jar dump manifest --bundle=app.aab --module=base > manifest.xml
java -jar tool.jar dump config --bundle=app.aab | grep -i alignment || true
python3 - <<'PY'
import xml.etree.ElementTree as ET, zipfile,subprocess,pathlib
root=ET.parse('manifest.xml').getroot()
a='{http://schemas.android.com/apk/res/android}'
def attr(e,k):return e.get(a+k)
sdk=root.find('uses-sdk')
print('Package and versions',root.get('package'),attr(root,'versionName'),attr(root,'versionCode'),attr(sdk,'minSdkVersion'),attr(sdk,'targetSdkVersion'))
assert root.get('package')=='com.byrj.potato' and attr(root,'versionName')=='1.1.46' and attr(root,'versionCode')=='57'
for e in root:
 if e.tag.startswith(('uses-permission','uses-feature')):print(e.tag,attr(e,'name'),attr(e,'maxSdkVersion'))
app=root.find('application')
print('App flags',[(k,attr(app,k)) for k in ('debuggable','testOnly','allowBackup','usesCleartextTraffic','extractNativeLibs')])
assert attr(app,'debuggable')!='true' and attr(app,'testOnly')!='true'
for e in app:
 if attr(e,'exported')=='true':print('Exported',e.tag,attr(e,'name'),attr(e,'permission'))
 if e.tag=='meta-data' and attr(e,'name') in ('com.google.android.play.billingclient.version','firebase_crashlytics_collection_enabled','firebase_messaging_auto_init_enabled'):print(attr(e,'name'),attr(e,'value'))
with zipfile.ZipFile('app.aab') as z:
 libs=[n for n in z.namelist() if n.endswith('.so')]
 print('Native libraries',len(libs),'mapping',any('proguard.map' in n for n in z.namelist()))
 for n in libs:
  pathlib.Path('lib.so').write_bytes(z.read(n))
  lines=subprocess.check_output(['readelf','-lW','lib.so'],text=True).splitlines()
  aligns=[int(l.split()[-1],16) for l in lines if l.strip().startswith('LOAD ')]
  print(n, 'minimum LOAD alignment',min(aligns))
 print('DEX count',len([n for n in z.namelist() if n.endswith('.dex')]))
PY
