"""Bundle publisher-supplied Play Store listing icons at build time, not runtime.
Fallback vectors remain available when an icon cannot be retrieved.
No user or financial information is transmitted.
"""
import concurrent.futures, pathlib, re, urllib.request, html, json
from urllib.parse import urlparse
import cairosvg
out=pathlib.Path("www/brands");out.mkdir(parents=True,exist_ok=True)
brands=[["netflix","com.netflix.mediaclient"],["spotify","com.spotify.music"],["disney","com.disney.disneyplus"],["max","com.wbd.stream"],["chatgpt","com.openai.chatgpt"],["prime","com.amazon.avod.thirdpartyclient"],["googleone","com.google.android.apps.subscriptions.red"],["youtube","com.google.android.youtube"],["applemusic","com.apple.android.music"],["icloud",""],["microsoft","com.microsoft.office.officehubrow"],["crunchyroll","com.crunchyroll.crunchyroid"],["paramount","com.cbs.app"]]
def get(url):
    req=urllib.request.Request(url,headers={"User-Agent":"Mozilla/5.0"})
    with urllib.request.urlopen(req,timeout=15) as r:
        return r.read(2000000)
def fetch(entry):
    key,pkg=entry
    if not pkg:
        return key,False
    try:
        page=get("https://play.google.com/store/apps/details?id="+pkg+"&hl=en").decode("utf-8",errors="replace")
        match=re.search(r'<meta[^>]+property=["\']og:image["\'][^>]+content=["\']([^"\']+)',page) or re.search(r'<meta[^>]+content=["\']([^"\']+)["\'][^>]+property=["\']og:image["\']',page)
        if not match: raise ValueError("no listing image")
        url=html.unescape(match.group(1))
        if urlparse(url).scheme!="https" or not urlparse(url).hostname.endswith(".googleusercontent.com"): raise ValueError("unexpected icon origin")
        from PIL import Image
        import io
        im=Image.open(io.BytesIO(get(url))).convert("RGBA")
        if abs(im.width-im.height)>2: raise ValueError("not square")
        im.thumbnail((128,128))
        im.save(out/(key+".png"))
        return key,True
    except Exception as e:
        print(key,":",str(e));return key,False
with concurrent.futures.ThreadPoolExecutor(max_workers=6) as pool:
    result=dict(pool.map(fetch,brands))
(out/"sources.json").write_text(json.dumps(result,indent=2))
print("Original listing icons retrieved:",sum(result.values()),"/",len(result))
if not result.get("netflix") or not result.get("spotify") or not result.get("disney"):
    raise SystemExit("Required publisher listing icons unavailable; do not publish an incomplete brand update.")
