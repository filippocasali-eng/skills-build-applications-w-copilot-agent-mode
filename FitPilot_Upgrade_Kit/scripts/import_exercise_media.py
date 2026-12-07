#!/usr/bin/env python3
"""Import application-specific exercise artwork. Python 3.9+, stdlib only.

fetch stages candidate files under the Android module build directory and creates
a local review gallery. publish installs only explicitly approved, unchanged files.
No external dataset is republished by this script. No generative restyling.
"""
import argparse
import concurrent.futures
import hashlib
import html
import json
import re
import shutil
import sys
import urllib.request
from pathlib import Path, PurePosixPath

KIT = Path(__file__).resolve().parents[1]
DEFAULT_PLAN = KIT / 'catalog/exercise_media_plan.json'
REPO = 'https://raw.githubusercontent.com/RepDB/exercise-dataset/'

def sha(data):
    return hashlib.sha256(data).hexdigest()

def read_plan(path):
    p = json.loads(path.read_text(encoding='utf-8'))
    if p.get('schema') != 'fitpilot.media-plan.v1':
        raise ValueError('Unsupported plan schema')
    seen = set()
    for r in p['exercises']:
        eid = r['exerciseId']
        if not re.fullmatch(r'[a-z0-9_]+', eid) or eid in seen:
            raise ValueError('Invalid or duplicate exercise ID: ' + eid)
        seen.add(eid)
        if not isinstance(r.get('releaseApproved'), bool):
            raise ValueError('releaseApproved must be an explicit boolean')
        if len(r['remotePaths']) != len(r['localFiles']):
            raise ValueError('Inconsistent file count: '+eid)
        for remote, local in zip(r['remotePaths'], r['localFiles']):
            rp, lp = PurePosixPath(remote['path']), PurePosixPath(local['path'])
            if remote['phase'] != local['phase'] or not re.fullmatch('[a-z]+', remote['phase']):
                raise ValueError('Invalid phase')
            if rp.is_absolute() or '..' in rp.parts or not remote['path'].startswith('images/flat/') or rp.suffix != '.webp':
                raise ValueError('Only free flat artwork may be imported')
            if local['path'] != f'exercise_media/{eid}/{remote["phase"]}.webp':
                raise ValueError('Invalid destination path')
    return p

def checked_child(root, relative):
    path = (root / relative).resolve()
    if root.resolve() not in path.parents:
        raise ValueError('Destination escapes selected directory')
    return path

def download(url):
    error = None
    for _ in range(3):
        try:
            req = urllib.request.Request(url, headers={'User-Agent':'FitPilot-asset-import/1.0'})
            with urllib.request.urlopen(req, timeout=40) as response:
                return response.read()
        except Exception as exc:
            error = exc
    raise RuntimeError(f'Download failed: {url}: {error}')

def atomic_write(path, data):
    path.parent.mkdir(parents=True, exist_ok=True)
    if path.exists():
        if path.read_bytes() != data:
            raise ValueError('Existing file differs; inspect it before replacement: '+str(path))
        return
    tmp = path.with_suffix(path.suffix+'.tmp')
    if tmp.exists():
        raise ValueError('Stale temporary file; inspect before retrying: '+str(tmp))
    tmp.write_bytes(data)
    tmp.replace(path)

def write_report(path, data):
    # Generated build reports are intentionally refreshed; application files are not.
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(data,ensure_ascii=False,indent=2)+'\n',encoding='utf-8')

def main():
    ap = argparse.ArgumentParser(description=__doc__)
    ap.add_argument('action',choices=['validate','fetch','publish'])
    ap.add_argument('--plan',type=Path,default=DEFAULT_PLAN)
    ap.add_argument('--app-module',type=Path)
    ap.add_argument('--selection',choices=['core','mapped','approved'],default='core')
    args = ap.parse_args()
    plan=read_plan(args.plan)
    if args.action=='validate':
        print(json.dumps({'records':len(plan['exercises']),'mapped':sum(bool(x['providerExerciseId']) for x in plan['exercises']),
                          'approved':sum(x['releaseApproved'] for x in plan['exercises'])}))
        return
    if not args.app_module:
        ap.error('--app-module is required for fetch/publish')
    module=args.app_module.resolve()
    if not (module/'src/main/AndroidManifest.xml').is_file():
        raise ValueError('Select the actual Android app module containing src/main/AndroidManifest.xml')
    stage=checked_child(module,'build/fitpilot-media-review')
    stage.mkdir(parents=True,exist_ok=True)
    receipt_path=stage/'download_receipt.json'
    if args.action=='fetch':
        commit=plan.get('sourceCommit','')
        if not re.fullmatch('[a-f0-9]{40}',commit):
            raise ValueError('A pinned source commit is required')
        base=REPO+commit+'/'
        license_bytes=download(base+'LICENSE-DATA.md')
        dataset_bytes=download(base+'exercises.json')
        if sha(license_bytes)!=plan['licenseSha256'] or sha(dataset_bytes)!=plan['sourceDatasetSha256']:
            raise ValueError('Source or license changed. Review before updating the plan hashes.')
        remote={x['id']:x for x in json.loads(dataset_bytes)['exercises']}
        selected=[x for x in plan['exercises'] if x['providerExerciseId'] and
                  (args.selection=='mapped' or (args.selection=='core' and x['corePriority']) or
                   (args.selection=='approved' and x['releaseApproved']))]
        jobs=[]
        for r in selected:
            actual=remote[r['providerExerciseId']]['images']['flat']
            for rp,lp in zip(r['remotePaths'],r['localFiles']):
                if actual.get(rp['phase'])!=rp['path']:
                    raise ValueError('Provider mapping changed for '+r['exerciseId'])
                jobs.append((r['exerciseId'],rp,lp))
        def fetch_one(job):
            eid,rp,lp=job
            data=download(base+rp['path'])
            if data[:4]!=b'RIFF' or data[8:12]!=b'WEBP':
                raise ValueError('Unexpected media type: '+rp['path'])
            dest=checked_child(stage,lp['path']);atomic_write(dest,data)
            return {'exerciseId':eid,'phase':rp['phase'],'path':lp['path'],
                    'sourceUrl':base+rp['path'],'sha256':sha(data),'bytes':len(data)}
        old={}
        if receipt_path.exists():
            existing=json.loads(receipt_path.read_text())
            if existing.get('sourceCommit')!=commit:
                raise ValueError('Review staging contains a different provider version')
            old={x['path']:x for x in existing['files']}
        failures=[]
        with concurrent.futures.ThreadPoolExecutor(max_workers=6) as pool:
            tasks={pool.submit(fetch_one,j):j for j in jobs}
            for future in concurrent.futures.as_completed(tasks):
                try:
                    result=future.result();old[result['path']]=result
                except Exception as exc: failures.append(str(exc))
        write_report(receipt_path,{'schema':'fitpilot.media-receipt.v1','sourceCommit':commit,'files':list(old.values()),'failures':failures})
        atomic_write(stage/'REPDB_LICENSE.txt',license_bytes)
        rows=[]
        for r in selected:
            imgs=''.join('<figure><img loading="lazy" src="'+html.escape(x['path'],quote=True)+'"><figcaption>'+html.escape(x['phase'])+'</figcaption></figure>' for x in r['localFiles'])
            rows.append('<section><h2>'+html.escape(r['displayNameIt'])+'</h2><p>'+html.escape(r['exerciseId'])+' → '+html.escape(r['providerExerciseId'])+'</p><div>'+imgs+'</div><p>Controllare presa, attrezzo, lato, fase e istruzioni. Non usare finché non approvato nel manifest.</p></section>')
        gallery='<!doctype html><meta charset="utf-8"><title>FitPilot — revisione media</title><style>body{font:16px system-ui;background:#fbf8f5;color:#1d1b19;margin:32px}section{border-bottom:1px solid #ccc;padding:20px 0}section div{display:flex;flex-wrap:wrap}figure{margin:8px}img{width:260px;max-width:100%}h2{font-size:20px}</style><h1>Revisione media FitPilot</h1><p>Galleria privata di sviluppo. Le immagini candidate non sono ancora approvate per la pubblicazione.</p>'+''.join(rows)
        (stage/'review.html').write_text(gallery,encoding='utf-8')
        print(json.dumps({'downloadedOrVerified':len(jobs)-len(failures),'failures':failures,'review':str(stage/'review.html')},ensure_ascii=False))
        if failures: raise RuntimeError('Partial download. Successful files were retained; rerun after resolving the reported failures.')
    else:
        approved=[r for r in plan['exercises'] if r['releaseApproved']]
        if not approved:
            raise ValueError('No approved exercise media. Review candidates before publishing.')
        receipt=json.loads(receipt_path.read_text(encoding='utf-8'))
        if receipt['sourceCommit']!=plan['sourceCommit']:
            raise ValueError('Receipt does not match pinned source')
        known={x['path']:x for x in receipt['files']}
        files=[];runtime=[]
        for r in approved:
            if not r['providerExerciseId'] or not r['localFiles']:
                raise ValueError('Approved record has no source/media: '+r['exerciseId'])
            for lp in r['localFiles']:
                src=checked_child(stage,lp['path']);data=src.read_bytes()
                if lp['path'] not in known or sha(data)!=known[lp['path']]['sha256']:
                    raise ValueError('Missing or changed staged file: '+lp['path'])
                files.append((checked_child(module/'src/main/assets',lp['path']),data))
            runtime.append({'exerciseId':r['exerciseId'],'frames':r['localFiles'],'provider':'repdb'})
        license_path=stage/'REPDB_LICENSE.txt'
        if sha(license_path.read_bytes())!=plan['licenseSha256']:raise ValueError('License mismatch')
        files.append((module/'src/main/assets/exercise_media/REPDB_LICENSE.txt',license_path.read_bytes()))
        files.append((module/'src/main/assets/exercise_media/ATTRIBUTION.txt',(plan['attribution']+'\nhttps://repdb.co\n').encode()))
        payload={'schema':'fitpilot.runtime-media.v1','exercises':runtime,'attribution':plan['attribution']}
        files.append((module/'src/main/assets/exercise_media/manifest.json',(json.dumps(payload,ensure_ascii=False,indent=2)+'\n').encode()))
        # Preflight all conflicts before writing any application file.
        for dest,data in files:
            if dest.exists() and dest.read_bytes()!=data:
                raise ValueError('Application file already differs; merge deliberately: '+str(dest))
        for dest,data in files:atomic_write(dest,data)
        print(json.dumps({'publishedExercises':len(runtime),'files':len(files),'destination':str(module/'src/main/assets/exercise_media')}))

if __name__=='__main__':
    try: main()
    except Exception as exc:
        print('ERROR: '+str(exc),file=sys.stderr)
        sys.exit(1)
