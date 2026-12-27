import subprocess, sys, time, re, xml.etree.ElementTree as ET
from pathlib import Path

pkg='com.bistterminal.nativeapp.release'
out=Path('smoke-evidence');out.mkdir(exist_ok=True)
def adb(*args,check=True):
    r=subprocess.run(['adb',*args],capture_output=True,text=True,timeout=60,check=check)
    return r.stdout
def snap(tag):
    adb('shell','uiautomator','dump','/sdcard/window.xml')
    xml=adb('shell','cat','/sdcard/window.xml')
    (out/(tag+'.xml')).write_text(xml)
    return list(ET.fromstring(xml).iter('node'))
def nodes(tag):
    for i in range(3):
        try:return snap(tag)
        except (ET.ParseError,subprocess.CalledProcessError):time.sleep(1)
    raise RuntimeError('UI dump failed: '+tag)
def visible(s,tag,exact=False):
    for i in range(5):
        a=nodes(tag)
        matches=[n for n in a if n.get('package')==pkg and ((n.get('text','')==s or n.get('content-desc','')==s) if exact else s in n.get('text',''))]
        if matches:return matches
        time.sleep(1)
    raise AssertionError('Missing UI '+s+' on '+tag)
def tap_node(n):
    x1,y1,x2,y2=map(int,re.findall(r'\d+',n.get('bounds','')))
    assert x2>x1 and y2>y1, n.attrib
    adb('shell','input','tap',str((x1+x2)//2),str((y1+y2)//2));time.sleep(.6)
def tap(s,tag,exact=True):
    n=visible(s,tag,exact)
    tap_node(n[0])
def screenshot(name):
    with open(out/(name+'.png'),'wb') as f:subprocess.run(['adb','exec-out','screencap','-p'],stdout=f,check=True)
def scroll():
    dims=re.findall(r'(\d+)x(\d+)',adb('shell','wm','size'))
    w,h=map(int,dims[-1]);adb('shell','input','swipe',str(w//2),str(h*8//10),str(w//2),str(h*4//10),'400');time.sleep(.5)
def visible_scroll(s,tag):
    for i in range(5):
        a=nodes(tag+str(i))
        m=[n for n in a if n.get('package')==pkg and s in n.get('text','')]
        if m:return m
        scroll()
    raise AssertionError('Missing scroll content '+s+' on '+tag)
def tap_scroll(s,tag):
    for i in range(4):
        a=nodes(tag+str(i))
        m=[n for n in a if n.get('package')==pkg and n.get('text')==s]
        if m:tap_node(m[0]);return
        scroll()
    raise AssertionError('Missing button '+s)
try:
    print(adb('install',sys.argv[1]))
    adb('shell','svc','wifi','disable',check=False)
    adb('shell','svc','data','disable',check=False)
    adb('shell','cmd','connectivity','airplane-mode','enable',check=False)
    adb('logcat','-c')
    started=adb('shell','am','start','-W','-n',pkg+'/com.bistterminal.nativeapp.MainActivity')
    print(started);assert 'Status: ok' in started
    visible('BIST TERMINAL','home')
    visible('Piyasa özeti','home')
    visible('Arşiv / çevrimdışı','home')
    tap('↻ Yenile','refresh')
    visible('Arşiv / çevrimdışı','refreshed')
    visible('↻ Yenile','refreshed')
    assert adb('shell','pidof',pkg).strip()
    screenshot('offline-home')
    tap('Radar','before-radar')
    visible('Hisseler','radar')
    screenshot('radar')
    tap('Ana Sayfa','before-home')
    search=visible('Hisse ara (THYAO)','search',True)[0]
    tap_node(search)
    adb('shell','input','text','THY')
    suggestion=visible('THYAO','autocomplete',True)[0]
    screenshot('stock-autocomplete')
    tap_node(suggestion)
    visible('Göreli model','stock')
    visible('THYAO','stock',True)
    screenshot('stock')
    tap_scroll('Grafik','before-chart')
    visible_scroll('Günlük mum grafik','chart')
    screenshot('chart')
    tap('Hisse','return-stock-top')
    tap_scroll('Teknik','before-technical')
    visible_scroll('Tarama göstergeleri','technical')
    screenshot('technical')
    tap('Portföy','before-portfolio')
    visible('Değer ve kâr / zarar','portfolio')
    screenshot('portfolio')
    tap_scroll('+ Pozisyon ekle','add-position')
    tap('Hisse kodu veya şirket','portfolio-entry')
    adb('shell','input','text','BIM')
    suggestion=visible('BIMAS','portfolio-autocomplete',True)[0]
    screenshot('portfolio-autocomplete')
    tap_node(suggestion)
    visible('BIMAS','selected-position',True)
    adb('shell','input','keyevent','4')
    time.sleep(.5)
    if any(n.get('text')=='İptal' for n in nodes('cancel-dialog')):tap('İptal','cancel-dialog')
    tap('Diğer','more')
    tap('Koyu görünüm','dark-theme')
    visible('Piyasa özeti','dark-home')
    screenshot('dark-home')
    assert adb('shell','pidof',pkg).strip()
    crash=adb('logcat','-d','-b','crash')
    assert ('Process: '+pkg) not in crash,crash
    print('PASS: offline start, manual refresh, stock autocomplete, Radar, THYAO, chart, technical, portfolio autocomplete, dark theme')
finally:
    (out/'crash.txt').write_text(adb('logcat','-d','-b','crash',check=False))
    adb('shell','cmd','connectivity','airplane-mode','disable',check=False)
    adb('shell','svc','wifi','enable',check=False)
    adb('shell','svc','data','enable',check=False)
