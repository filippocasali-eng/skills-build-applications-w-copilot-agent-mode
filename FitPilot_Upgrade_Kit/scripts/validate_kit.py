#!/usr/bin/env python3
"""Validate the distributed FitPilot kit offline. Python 3.9+, stdlib only.
Checksums refer to the original package: after deliberate edits keep a clean
copy for provenance. This validator does not compile or test the Android app.
"""
import hashlib
import json
import sys
import xml.etree.ElementTree as ET
from pathlib import Path
from import_exercise_media import read_plan

KIT = Path(__file__).resolve().parents[1]

def main():
    checksums = json.loads((KIT/'CHECKSUMS.json').read_text(encoding='utf-8'))
    failures=[]
    for relative, expected in checksums['files'].items():
        path=(KIT/relative).resolve()
        if KIT not in path.parents:
            failures.append('Invalid path: '+relative)
        elif not path.is_file():
            failures.append('Missing: '+relative)
        elif hashlib.sha256(path.read_bytes()).hexdigest()!=expected:
            failures.append('Modified: '+relative)
    inv=json.loads((KIT/'catalog/fitpilot_asset_inventory.json').read_text(encoding='utf-8'))
    plan=read_plan(KIT/'catalog/exercise_media_plan.json')
    inv_ids=[x['id'] for x in inv['esercizi']]
    media_ids=[x['exerciseId'] for x in plan['exercises']]
    if len(set(inv_ids))!=len(inv_ids) or set(inv_ids)!=set(media_ids):
        failures.append('Exercise inventory/manifest IDs do not agree')
    actual_inventory_hash=hashlib.sha256((KIT/'catalog/fitpilot_asset_inventory.json').read_bytes()).hexdigest()
    if plan['inventorySha256']!=actual_inventory_hash:
        failures.append('Inventory hash mismatch')
    icons=json.loads((KIT/'assets/icons/icon_manifest.json').read_text(encoding='utf-8'))
    for icon in icons:
        svg=KIT/icon['svg']; vector=KIT/icon['androidXml']
        if hashlib.sha256(svg.read_bytes()).hexdigest()!=icon['sha256Svg']:
            failures.append('Icon differs: '+icon['name'])
        ET.fromstring(svg.read_text(encoding='utf-8'))
        root=ET.fromstring(vector.read_text(encoding='utf-8'))
        if root.tag!='vector' or not root.findall('path'):
            failures.append('Invalid Android vector: '+icon['name'])
    for path in KIT.rglob('*.json'):
        json.loads(path.read_text(encoding='utf-8'))
    if failures:
        print(json.dumps({'status':'FAILED','failures':failures},ensure_ascii=False,indent=2))
        sys.exit(1)
    print(json.dumps({'status':'PASS','checksummedFiles':len(checksums['files']),
                      'exerciseIds':len(media_ids),'uiIcons':len(icons),
                      'mappedCandidates':sum(bool(x['providerExerciseId']) for x in plan['exercises']),
                      'productionApproved':sum(x['releaseApproved'] for x in plan['exercises']),
                      'note':'Package integrity verified. Android build and real-device tests remain separate.'},ensure_ascii=False,indent=2))

if __name__=='__main__':
    try: main()
    except Exception as exc:
        print('ERROR: '+str(exc),file=sys.stderr)
        sys.exit(1)
