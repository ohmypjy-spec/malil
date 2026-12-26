# 화면 하나(index.src.html)로 앱용과 공개 웹용을 만든다
import re,os
s=open('index.src.html',encoding='utf-8').read().replace('/*CORE*/',open('core.js',encoding='utf-8').read()+open('cmd.js',encoding='utf-8').read())
os.makedirs('app/assets',exist_ok=True);os.makedirs('pub',exist_ok=True)
s=re.sub(r'<meta name="claude:search" content="([^"]*)">',r'<meta name="description" content="\1">',s)
open('app/assets/index.html','w',encoding='utf-8').write(re.sub(r'<!--WEB-->.*?<!--/WEB-->','',s,flags=re.S))
open('pub/index.html','w',encoding='utf-8').write(s.replace('<!--WEB-->','').replace('<!--/WEB-->','').replace('<meta name="viewport"','<link rel="manifest" href="manifest.webmanifest"><link rel="icon" href="icon.png"><link rel="apple-touch-icon" href="icon.png"><meta name="theme-color" content="#ffffff"><meta name="viewport"',1))
