#!/usr/bin/env python3
"""Copy the packaged UI assets to a selected Android module, without overwrites."""
import argparse,hashlib,json,sys
from pathlib import Path
KIT=Path(__file__).resolve().parents[1]
def main():
 ap=argparse.ArgumentParser(description=__doc__);ap.add_argument('--app-module',required=True,type=Path);ap.add_argument('--dry-run',action='store_true');a=ap.parse_args()
 module=a.app_module.resolve()
 if not (module/'src/main/AndroidManifest.xml').is_file():raise ValueError('Select the Android application module')
 files=[(p,module/'src/main/res/drawable'/p.name) for p in (KIT/'assets/icons/android').glob('*.xml')]
 files.append((KIT/'assets/brand/fitpilot_welcome.png',module/'src/main/res/drawable-nodpi/fp_welcome_equipment.png'))
 files.append((KIT/'licenses/LUCIDE_LICENSE.txt',module/'src/main/assets/third_party/LUCIDE_LICENSE.txt'))
 for src,dst in files:
  if module not in dst.resolve().parents:raise ValueError('Destination escapes module')
  if dst.exists() and dst.read_bytes()!=src.read_bytes():raise ValueError('Conflicting file: '+str(dst))
 if not a.dry_run:
  for src,dst in files:dst.parent.mkdir(parents=True,exist_ok=True);dst.write_bytes(src.read_bytes())
 print(json.dumps({'dryRun':a.dry_run,'fileCount':len(files),'destinations':[str(d) for s,d in files]},indent=2))
if __name__=='__main__':
 try:main()
 except Exception as e:print('ERROR: '+str(e),file=sys.stderr);sys.exit(1)
