#!/usr/bin/env python3
"""Generate discoverable pages for public PTF works only; no chapter or locked content is persisted."""
import argparse, html, json, re, time, unicodedata, urllib.parse, urllib.request
from pathlib import Path
from xml.etree.ElementTree import Element, SubElement, ElementTree
BASE='https://ijwxgnlove.github.io/plottopicfanfiction/'
API='https://ptf-ijwxgnlove-api.pages.dev/api/ptf-public'
SITE='Plot Topic Fanfiction'
RATINGS={'General','Teen','Mature','Explicit','Not Rated'}
def slug(s): return re.sub('[^a-z0-9]','',unicodedata.normalize('NFD',str(s).lower().replace('đ','d')))
def esc(s): return html.escape(str(s), quote=True)
def safe_str(s,n): return re.sub(r'\s+',' ',s).strip()[:n] if isinstance(s,str) else ''
def jsonld(d): return json.dumps(d,ensure_ascii=False,separators=(',',':')).replace('<','\\u003c').replace('>','\\u003e').replace('&','\\u0026')
def load_live():
    cursor=None; seen=set(); data={}
    for _ in range(200):
        url=API+('?' + urllib.parse.urlencode({'cursor':cursor}) if cursor else '')
        with urllib.request.urlopen(urllib.request.Request(url,headers={'Accept':'application/json','User-Agent':'PTF-Public-SEO/1.0'}),timeout=45) as response:
            feed=json.load(response)
        if not isinstance(feed,dict) or not isinstance(feed.get('rows'),list): raise ValueError('Invalid public feed')
        # Store only whitelisted work-card metadata, never chapter content, private profiles or secrets.
        for path,w in feed['rows']:
            if not isinstance(w,dict) or w.get('published') is not True or w.get('visibility')!='public' or w.get('kind') not in ('story','plot'): continue
            ident=w.get('id','')
            if not isinstance(ident,str) or not re.fullmatch(r'[\w-]{1,150}',ident,re.ASCII) or path!='works/'+ident: continue
            title=safe_str(w.get('title'),250)
            if not title: continue
            author=safe_str(w.get('authorCode'),80)
            rating=w.get('rating') if w.get('rating') in RATINGS else ''
            data[ident]={'id':ident,'kind':w['kind'],'title':title,'author':author,'rating':rating}
        cursor=feed.get('cursor')
        if not cursor: break
        if not isinstance(cursor,str) or cursor in seen: raise ValueError('Repeated cursor from public feed')
        seen.add(cursor)
    else: raise ValueError('Public feed did not end; refuse to publish partial list')
    if not data: raise ValueError('Empty public feed; refuse to replace existing catalog')
    return list(data.values())

def url_for(w, used):
    base=('plot' if w['kind']=='plot' else 'fanfic')+'_'+(slug(w['title']) or slug(w['id']))
    base=base[:160]
    if base in used: base=base+'_'+slug(w['id'])
    if base in used: raise ValueError('Duplicate path')
    used.add(base)
    return base,BASE+base+'/?id='+urllib.parse.quote(w['id'],safe='')

def nav():
    return '<nav aria-label="Plot Topic Fanfiction"><a href="'+BASE+'">Trang chủ</a> · <a href="'+BASE+'diendan/">Bản tin</a> · <a href="'+BASE+'khampha/">Khám phá Fanfic &amp; Plot</a> · <a href="'+BASE+'andemcungaudio/">Ăn đêm cùng Audio</a></nav>'
def replace_one(src,pat,value):
    out,n=re.subn(pat,lambda _:value,src,count=1,flags=re.S)
    if n!=1: raise ValueError('Missing template element: '+pat)
    return out
def work_html(template,w,canonical,description,kind,inject_id=True):
    title=w['title']+' | '+SITE
    author='@'+w['author'] if w.get('author') else ''
    schema={'@context':'https://schema.org','@type':'CreativeWork','name':w['title'],'description':description,
            'url':canonical,'inLanguage':'vi','genre':kind,'isPartOf':{'@type':'WebSite','name':SITE,'url':BASE}}
    if author: schema['author']={'@type':'Person','name':author}
    if w.get('rating'): schema['contentRating']=w['rating']
    out=replace_one(template,r'<title>.*?</title>','<title>'+esc(title)+'</title>')
    out=replace_one(out,r'<meta name="description"[^>]*>','<meta name="description" content="'+esc(description)+'">')
    for prop,val in [('og:title',title),('og:description',description),('og:url',canonical)]:
        out=replace_one(out,r'<meta property="'+prop+r'"[^>]*>','<meta property="'+prop+'" content="'+esc(val)+'">')
    out=replace_one(out,r'<link rel="canonical"[^>]*>','<link rel="canonical" href="'+esc(canonical)+'">')
    out=replace_one(out,r'<script type="application/ld\+json">.*?</script>','<script type="application/ld+json">'+jsonld(schema)+'</script>')
    if 'og:site_name' not in out: out=out.replace('</head>','<meta property="og:site_name" content="'+SITE+'"></head>',1)
    if w.get('rating') in ('Explicit','Mature'):
        out=out.replace('</head>','<meta name="rating" content="adult"></head>',1)
    if inject_id:
        # A user or crawler can enter the directory URL even without the old query parameter.
        out=out.replace('<head>','<head><script>try{let u=new URL(location.href);if(!u.searchParams.has("id")){u.searchParams.set("id",'+json.dumps(w['id'])+');history.replaceState(history.state,"",u)}}catch{}</script>',1)
    body='<main id="ptf-before-app" style="max-width:760px;margin:10vh auto;padding:20px;font:16px system-ui;line-height:1.65"><h1>'+esc(w['title'])+'</h1><p>'+esc(kind+(' · '+author if author else '')+(' · '+w['rating'] if w.get('rating') else ''))+'</p><p>'+esc(description)+'</p><p>Fanfic hư cấu. Vui lòng đọc cảnh báo và phân loại độ tuổi trước khi đọc hoặc xem.</p>'+nav()+'<p><a href="'+BASE+'tacpham/">Tất cả tác phẩm công khai</a></p></main>'
    out=replace_one(out,r'<main id="ptf-before-app".*?</main>',body)
    out=re.sub(r'<noscript><main>.*?</main></noscript>','<noscript><p style="text-align:center">Bật JavaScript để đọc hoặc xem tác phẩm trong PTF.</p></noscript>',out,flags=re.S)
    # Absolute paths in the original shell preserve APK/PWA integration and login.
    return out

def render(root,works,include_audio=False):
    template=(root/'khampha/index.html').read_text()
    template=re.sub(r'<section data-seo-catalog97>.*?</section>','',template,flags=re.S)
    manifest=root/'scripts/generated-seo-pages.json'
    previous=json.loads(manifest.read_text()) if manifest.exists() else []
    output={}; links=[]; used=set()
    for w in sorted(works,key=lambda w:(w['kind'],w['title'],w['id'])):
        assert re.fullmatch(r'[\w-]{1,150}',w['id'],re.ASCII) and w['kind'] in ('story','plot')
        path,canonical=url_for(w,used); kind='Plot' if w['kind']=='plot' else 'Fanfic'
        description=w.get('description') or (kind+' “'+w['title']+'”'+(' của @'+w['author'] if w.get('author') else '')+'. Đọc giới thiệu, danh sách chương và thông tin tác phẩm trên Plot Topic Fanfiction.')
        output[path+'/index.html']=work_html(template,w,canonical,description,kind)
        links.append((canonical,w['title'],kind,w.get('author',''),description))
    if include_audio:
        audio={'id':'audio-1','title':'Phương pháp sinh tồn trong tiểu thuyết – Tập 1','author':'love','rating':'Mature'}
        path='andemcungaudio/phuong-phap-sinh-ton-trong-tieu-thuyet/tap-1/'
        canonical=BASE+path
        desc='Tập 1 audio chuyển thể fanfic Phương pháp sinh tồn trong tiểu thuyết của @love, trong mục Ăn đêm cùng Audio trên Plot Topic Fanfiction.'
        output[path+'index.html']=work_html(template,audio,canonical,desc,'Ăn đêm cùng Audio',False)
        links.append((canonical,audio['title'],'Audio','love',desc))
    catalog='<section data-seo-catalog97><h2>Tác phẩm công khai</h2><ul style="text-align:left;padding-left:1.4em;line-height:1.8">'+''.join('<li><a href="'+esc(url)+'">'+esc(title)+'</a> <small>· '+esc(kind+(' · @'+author if author else ''))+'</small></li>' for url,title,kind,author,_ in links)+'</ul></section>'
    for filename in ['index.html','khampha/index.html']:
        f=root/filename
        src=re.sub(r'<section data-seo-catalog97>.*?</section>','',f.read_text(),flags=re.S)
        src=replace_one(src,r'(<main id="ptf-before-app".*?</main>)',re.search(r'<main id="ptf-before-app".*?</main>',src,re.S).group(0).replace('</main>',catalog+'</main>'))
        output[filename]=src
    output['tacpham/index.html']='<!doctype html><html lang="vi"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Tác phẩm công khai | '+SITE+'</title><meta name="description" content="Danh mục các fanfic, plot và audio công khai trên Plot Topic Fanfiction."><meta name="robots" content="index,follow"><link rel="canonical" href="'+BASE+'tacpham/"><link rel="icon" sizes="192x192" href="'+BASE+'ptf-192.png"><meta property="og:site_name" content="'+SITE+'"><style>body{font:16px system-ui;color:#151515;background:#fff;margin:0;padding:24px}main{max-width:800px;margin:3vh auto}a{color:inherit;text-underline-offset:3px}li{margin:12px 0}nav{font-size:14px;line-height:2.2}img{width:64px;height:64px;object-fit:contain}</style></head><body><main><a href="'+BASE+'"><img src="'+BASE+'ptf-192.png" alt="'+SITE+'"></a><h1>Khám phá Fanfic &amp; Plot</h1>'+nav()+catalog+'<p>Đọc cảnh báo độ tuổi của từng tác phẩm trước khi truy cập.</p></main></body></html>'
    urlset=Element('urlset',{'xmlns':'http://www.sitemaps.org/schemas/sitemap/0.9'})
    for url in [BASE,BASE+'diendan/',BASE+'khampha/',BASE+'andemcungaudio/',BASE+'tacpham/']+[a[0] for a in links]:
        SubElement(SubElement(urlset,'url'),'loc').text=url
    # Only remove generator-owned work shells, never real content or manually-created pages.
    generated=[p for p in output if re.fullmatch(r'(?:fanfic|plot)_[a-z0-9_]+/index\.html',p)]
    for p in previous:
        if p not in generated and re.fullmatch(r'(?:fanfic|plot)_[a-z0-9_]+/index\.html',p):
            f=root/p
            if f.is_file() and '<main id="ptf-before-app"' in f.read_text() and 'Tất cả tác phẩm công khai' in f.read_text(): f.unlink()
    for p,page in output.items():
        f=root/p;f.parent.mkdir(parents=True,exist_ok=True);f.write_text(page)
    manifest.parent.mkdir(exist_ok=True);manifest.write_text(json.dumps(generated,indent=2)+'\n')
    ElementTree(urlset).write(root/'sitemap.xml',encoding='utf-8',xml_declaration=True)
    print(f'{len(links)} public work/episode URLs; {len(generated)} generated work pages.')
if __name__=='__main__':
    a=argparse.ArgumentParser();a.add_argument('--root',type=Path,default=Path(__file__).resolve().parent.parent);a.add_argument('--seed',type=Path);a.add_argument('--include-audio',action='store_true')
    args=a.parse_args();render(args.root,json.loads(args.seed.read_text()) if args.seed else load_live(),args.include_audio)
