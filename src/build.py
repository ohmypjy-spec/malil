import re,os
s=open('index.src.html',encoding='utf-8').read().replace('/*CORE*/',open('core.js',encoding='utf-8').read())
open('web/index.html','w',encoding='utf-8').write(s.replace('<!--WEB-->','').replace('<!--/WEB-->',''))
open('app/assets/index.html','w',encoding='utf-8').write(re.sub(r'<!--WEB-->.*?<!--/WEB-->','',s,flags=re.S))

p=s.replace('<!--WEB-->','').replace('<!--/WEB-->','').replace('<meta name="viewport"','<link rel="manifest" href="manifest.webmanifest"><link rel="icon" href="icon.png"><link rel="apple-touch-icon" href="icon.png"><meta name="theme-color" content="#ffffff"><script>window.MALIL_PUBLIC=1</script><meta name="viewport"',1)
p=re.sub(r'<meta name="claude:search" content="([^"]*)">',r'<meta name="description" content="\1">',p)
os.makedirs('pub',exist_ok=True);open('pub/index.html','w',encoding='utf-8').write(p)
