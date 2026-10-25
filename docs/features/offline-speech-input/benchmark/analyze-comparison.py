import csv, json, pathlib, re, statistics, unicodedata, sys

root = pathlib.Path(sys.argv[1]) if len(sys.argv)>1 else pathlib.Path(__file__).parent
def read(path): return json.loads(path.read_text(encoding='utf-8-sig'))
def percentile(values, fraction):
    values = sorted(values)
    if not values: return None
    position = (len(values)-1) * fraction
    lo = int(position); hi = min(lo+1,len(values)-1)
    return values[lo] + (values[hi]-values[lo])*(position-lo)

rows = []
reports = {}
for tag in ['oneplus','samsung','meizu','oppo']:
    reports[tag] = []
    for name in ['comparison', 'comparison-rest', 'sustained', 'sustained-rest']:
        path = root/f'{tag}-{name}.json'
        if not path.exists(): continue
        source = read(path)
        for report in source['results']:
            if report['status'] not in ['已完成','已取消']:
                print('EXCLUDED',tag,name,report['status'])
                continue
            report = dict(report)
            report['deviceTag'] = tag
            reports[tag].append(report)
            events = [x['atMs'] for x in report['textChanges'] if not x['final'] and x['characters'] > 0 and x['atMs'] <= (report.get('inputWallMs') or 0)]
            gaps = [b-a for a,b in zip(events,events[1:])]
            row = dict(device=tag, job=report['job']['id'], chunkMs=report['chunkMs'], threads=report['threads'], status=report['status'])
            for key in ['audioSeconds','recognizerInstance','recognizerReused','modelLoadMs','residentModelLoadMs','residentModelVerificationMs','startToCaptureMs','firstVisibleTextFromCaptureStartMs','stopToFinalVisibleMs','processingRtf','maxQueueWaitMs','replayMaxLateMs','overflowCount','peakProcessPssKb','processCpuCoreEquivalent']:
                row[key] = report.get(key)
            row.update(glP95Ms=report['glFrameIntervalMs']['p95'],uiP95Ms=report['uiCallbackIntervalMs']['p95'], updateGapP50Ms=percentile(gaps,.5), updateGapP95Ms=percentile(gaps,.95),updates=len(events),thermalMax=max([r['thermalStatus'] for r in report['resources']] or [-1]))
            rows.append(row)
with (root/'preload-comparison.csv').open('w',encoding='utf-8-sig',newline='') as f:
    writer=csv.DictWriter(f,fieldnames=rows[0].keys());writer.writeheader();writer.writerows(rows)
for tag, tests in reports.items():
    print(tag)
    for chunk in [160,480]:
        subset=[r for r in rows if r['device']==tag and str(r['job']).startswith(f'{chunk}-both')]
        if not subset: continue
        keys=['firstVisibleTextFromCaptureStartMs','stopToFinalVisibleMs','processingRtf','startToCaptureMs','glP95Ms','updateGapP50Ms','updateGapP95Ms','peakProcessPssKb']
        print(chunk,{k:round(statistics.mean(x[k] for x in subset),2) for k in keys})
    for r in tests:
        lifecycle=r['lifecycleAfter500Ms']
        assert not lifecycle['active'] and not lifecycle['capturing'],r['job']
        assert all(lifecycle[key] for key in ['engineReleased','decoderReleased','replayReleased','visualizerReleased']),r['job']
        assert lifecycle['transcript']==r['transcript'],r['job']
        assert r['overflowCount']==0,r['job']
        if 'silence' in r['job']['id']: assert r['transcript']=='',r['job']
        if r['mode']!='仅 FableSol': assert r['recognizerReused'] and r['modelLoadMs']==0,r['job']

accuracy_file=root/'oneplus-accuracy.json'
if not accuracy_file.exists(): raise SystemExit()
refs={x['id']:x for x in read(root/'corpus/evaluation-references.json')}
def tokens(text):
    return re.findall(r"[\u4e00-\u9fff]|[a-z]+(?:'[a-z]+)?|[0-9]+",unicodedata.normalize('NFKC',text).lower())
def distance(a,b):
    # 编辑距离及固定优先级回溯：相等、替换、删除、插入。
    d=[[0]*(len(b)+1) for _ in range(len(a)+1)]
    for i in range(len(a)+1):d[i][0]=i
    for j in range(len(b)+1):d[0][j]=j
    for i in range(1,len(a)+1):
        for j in range(1,len(b)+1):d[i][j]=min(d[i-1][j]+1,d[i][j-1]+1,d[i-1][j-1]+(a[i-1]!=b[j-1]))
    i,j=len(a),len(b);errors=[]
    while i or j:
        if i and j and d[i][j]==d[i-1][j-1]+(a[i-1]!=b[j-1]):
            if a[i-1]!=b[j-1]:errors.append(['S',a[i-1],b[j-1]])
            i-=1;j-=1
        elif i and d[i][j]==d[i-1][j]+1:errors.append(['D',a[i-1],'']);i-=1
        else:errors.append(['I','',b[j-1]]);j-=1
    return d[-1][-1],list(reversed(errors))
accuracy=[]
for r in read(accuracy_file)['results']:
    if r['status']!='已完成': continue
    item=refs[r['job']['id'].split('-',1)[1]]
    ref,hyp=tokens(item['text']),tokens(r['transcript'])
    edits,alignment=distance(ref,hyp)
    accuracy.append(dict(id=item['id'],chunkMs=r['chunkMs'],category=item['lang']+('-snr20' if 'noise' in item else ''), reference=item['text'],hypothesis=r['transcript'],units=len(ref),edits=edits,errorRate=edits/len(ref),alignment=alignment))
(root/'accuracy-details.json').write_text(json.dumps(accuracy,ensure_ascii=False,indent=2),encoding='utf-8')
for category in sorted(set(r['category'] for r in accuracy)):
    print(category)
    for chunk in [160,480]:
        subset=[r for r in accuracy if r['category']==category and r['chunkMs']==chunk]
        count=sum(r['units'] for r in subset); errors=sum(r['edits'] for r in subset)
        if count == 0: continue
        print(chunk,errors,count,round(errors/count*100,2))
