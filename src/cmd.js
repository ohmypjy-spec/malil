// 시킬 일 해석기: "김 과장한테 전화해줘", "집까지 안내해줘" 같은 말을 폰 조작으로 바꾼다. 일정·알람은 null을 돌려주고 core.js에 맡긴다.
const Do = (() => {
  const flat = s => String(s || '').replace(/[\s.,!?~·()\[\]_-]+/g, '').toLowerCase();
  const E = '(?:\\s*(?:해|하|좀|줘|줘봐|줘라|주세요|주라|주십시오|줄래|줄|수|있어|있을까|봐|놔|둬|자|라|할래|부탁|부탁해|드려|요))*$';
  const R = (s, f) => new RegExp(s, f);
  const jong = c => { const n = c.charCodeAt(0) - 0xAC00; return n >= 0 && n < 11172 ? n % 28 : -1; };
  const setJ = (c, k) => String.fromCharCode(c.charCodeAt(0) - jong(c) + k);
  const ppl = s => s.replace(/\s*(?:한테다?가?|에게|께|님께|이랑|랑|하고)$/, '').trim();
  const NUM = { 일: 1, 이: 2, 삼: 3, 사: 4, 오: 5, 육: 6, 칠: 7, 팔: 8, 구: 9, 십: 10, 십오: 15, 이십: 20, 삼십: 30, 사십: 40, 오십: 50, 한: 1, 두: 2, 세: 3, 네: 4 };

  // "10분 늦는다고" → "10분 늦습니다"
  function polite(b) {
    b = b.trim(); const end = b.slice(0, -2), l = end.slice(-1), h = end.slice(0, -1);
    if (/달라고$/.test(b)) return b.slice(0, -3) + '주세요';
    if (/(?:이|아니)라고$/.test(b)) return /아니라고$/.test(b) ? b.slice(0, -4) + '아닙니다' : b.slice(0, -3) + '입니다';
    if (/(?:^|[\s가-힣])(?:오|가|하|보|주|내)라고$/.test(b)) return b.slice(0, -2) + '세요';
    if (/라고$/.test(b)) return end;
    if (/자고$/.test(b)) return end + (jong(l) > 0 ? '으' : '') + '시죠';
    if (/냐고$/.test(b)) { const v = end.replace(/(?:으|느)$/, ''); return /(?:어디|언제|뭐|누구|얼마)$/.test(v) ? v + '인가요?' : v + '나요?'; }
    if (/다고$/.test(b)) { if (l === '는' && jong(h.slice(-1)) > 0) return h + '습니다'; if (jong(l) === 4) return h + setJ(l, 17) + '니다'; if (jong(l) === 0) return h + setJ(l, 17) + '니다'; return end + '습니다'; }
    return b;
  }
  const NAV = '티\\s*맵|티맵|t\\s*map|네이버\\s*(?:지도|맵)|카카오\\s*(?:맵|지도|내비|네비)|구글\\s*(?:지도|맵)|길눈|내비게이션|네비게이션|내비|네비|지도';
  const MUS = '유튜브\\s*뮤직|유튜브|멜론|스포티파이|지니뮤직|지니|벅스|플로|넷플릭스';
  const SET = [[/와이\s*파이|wi-?fi/i, 'wifi', '와이파이'], [/블루투스/, 'bt', '블루투스'], [/핫\s*스팟|테더링/, 'hot', '핫스팟'], [/비행기\s*모드/, 'air', '비행기 모드'], [/(?:모바일\s*)?데이터/, 'data', '데이터'], [/(?:화면\s*)?밝기|화면\s*(?:어둡|밝)/, 'disp', '화면 밝기'], [/배터리/, 'bat', '배터리'], [/위치|gps/i, 'loc', '위치']];

  // 묶음 이름은 말끝이 달라도 알아듣게 줄기만 비교한다
  const key = s => flat(s).replace(/^(?:나는|나|이제|지금|자|말만해)*(?=.{2})/, '').replace(/(?:모드|할게요?|할께요?|한다|하자|합니다|해요?|했어요?|했다|할래|갈게요?|갈께요?|간다|가자|갑니다|가요?|갔다|났어요?|났다|났습니다|났네|난다|하기|중)$/, '');
  const routine = (t, list) => { const k = key(t); return k.length > 1 ? (list || []).find(r => String(r.say || '').split(/[,\n]/).some(x => x.trim() && key(x) === k)) : null; };

  function one(raw, o) {
    let t = raw.replace(/[.!?~]+/g, ' ').replace(/\s+/g, ' ').trim(); for (let p; p !== t;) { p = t; t = t.replace(/^(?:음+|어+|아+|저기|야|말만해|좀|혹시|그냥)\s+/, ''); }
    let m; const timed = o.has(t), soft = /알람|캘린더|달력|일정|스케줄|약속|깨워|취소|옮겨|미뤄/.test(t);
    if (m = t.match(R('^(시계|캘린더|달력|삼성\\s*캘린더|구글\\s*캘린더)\\s*(?:앱|어플)?(?:을|를)?\\s*(?:열어|켜|띄워|실행)' + E))) return { k: 'open', q: m[1] };

    // 메모·클로드에게 묻기·문자는 안에 날짜가 있어도 그대로 보낸다
    if (m = t.match(/^메모(?:장에|에)?\s*(?:해\s*줘|해|적어\s*줘|남겨\s*줘|좀)?\s+(.{2,})$/)) return { k: 'memo', b: m[1] };
    if (m = t.match(/^(.{2,}?)(?:라고|이라고)?\s*(?:메모장에|메모에|메모로|메모)\s*(?:를|좀)?\s*(?:적어|남겨|저장|해|써)\s*(?:줘|놔|둬|주세요)?$/)) return { k: 'memo', b: m[1] };
    if (m = t.match(R('^(클로드|챗\\s*지피티|지피티|제미나이|그록)(?:한테|에게|에다가?|에|로)\\s+(.{2,}?(?:다|라|자|냐)고|.{2,}?)(?:를|을|좀)?\\s*(?:물어|시켜|부탁|전해|보내|넣어|질문)' + E))) return { k: 'ask', app: m[1], b: polite(m[2]) };
    const Q = '(.+?(?:다|라|자|냐|달라)고)', T = '(문자|메시지|메세지|카톡|톡|카카오톡)(?:으로|로|를|을)?\\s*(?:좀\\s*)?(?:보내|남겨|전해|써|해|날려)' + E;
    if ((m = t.match(R('^(.{1,14}?)\\s*(?:한테|에게|께)\\s+' + Q + '\\s*' + T))) || (m = t.match(R('^' + Q + '\\s+(.{1,14}?)\\s*(?:한테|에게|께)\\s*' + T))) && (m = [m[0], m[2], m[1], m[3]])) return { k: 'text', q: m[1], b: polite(m[2]), via: /톡/.test(m[3]) ? 'kakao' : 'sms' };
    if (!timed && (m = t.match(R('^(.{1,14}?)\\s*(?:한테|에게|께)\\s*' + T)))) return { k: 'text', q: m[1], b: '', via: /톡/.test(m[2]) ? 'kakao' : 'sms' };

    // 찾기·틀기: "오늘 PP 뉴스 검색해줘"처럼 날짜가 섞여도 된다
    if (!soft && (m = t.match(R('^(' + MUS + ')(?:에서|에|로|으로)?\\s+(.+?)(?:을|를|좀)?\\s*(?:틀어|재생|찾아|검색|보여|들려)' + E))) && !/^(?:켜|열어)/.test(m[2])) return { k: 'play', app: m[1], q: m[2] };
    if (!soft && (m = t.match(R('^(?:(네이버|구글|다음|인터넷|크롬)(?:에서|에|으로|로)?\\s+)?(.+?)(?:을|를|좀)?\\s*(?:검색|찾아\\s*봐|찾아)' + E))) && !/길|번호$/.test(m[2]) && (m[1] || /검색/.test(t))) return { k: 'find', app: m[1] || '', q: m[2].replace(/(?:이라고|라고|에\s*대해서?)$/, '') };

    if (/타이머/.test(t)) {
      const n = r => { const x = t.match(R('(\\d+|[일이삼사오육칠팔구십한두세네]+)\\s*' + r)); return x ? +x[1] || NUM[x[1]] || 0 : 0; };
      const s = n('시간') * 3600 + n('분') * 60 + (/분\s*반/.test(t) ? 30 : /시간\s*반/.test(t) ? 1800 : 0) + n('초'); if (s) return { k: 'timer', s }; if (/(?:켜|열어|맞춰)/.test(t)) return { k: 'open', q: '시계' };
    }
    if (timed || soft) return null;

    if (m = t.match(/^(.*?)\s*(?:전화|통화)(?:를|좀)?\s*(?:걸어|연결|하자|해|좀)?(?:\s*(?:해|줘|줘봐|줄래|주세요|주라|봐|요))*$/) || t.match(/^(?:전화|통화)\s*(?:좀|를)?\s*(?:걸어|해)?\s*(?:줘|주세요)?\s+(.+?)$/)) {
      const spk = /스피커/.test(m[1] || ''), q = ppl((m[1] || '').replace(/스피커(?:폰)?(?:으로)?/, '').trim()).replace(/(?:으로|로)$/, '');
      if (!/(?:예약|일본|국제|영상|못|온)$/.test(q)) return q ? { k: 'call', q, spk } : { k: 'open', q: '전화' };
    }
    // 소리와 불빛
    if (/^(?:손전등|플래시|플래쉬|후레쉬|후레시|랜턴|라이트|불)(?:을|를|좀)?\s*(?:꺼|끄)/.test(t)) return { k: 'torch', on: false };
    if (/^(?:손전등|플래시|플래쉬|후레쉬|후레시|랜턴|라이트|불)(?:을|를|좀)?\s*(?:켜|비춰)/.test(t)) return { k: 'torch', on: true };
    if (/^(?:폰|핸드폰|휴대폰|전화)?(?:을|를)?\s*진동(?:\s*모드)?(?:으로|로|을)?\s*(?:바꿔|해|켜|돌려|변경|전환|설정|하)?/.test(t) && !/진동.*(?:꺼|끄)/.test(t) && t.length < 18) return { k: 'ring', v: 'vib' };
    if (/^(?:폰|핸드폰|휴대폰)?\s*무음(?:\s*모드)?/.test(t) && !/(?:꺼|끄|해제|풀)/.test(t) && t.length < 18) return { k: 'ring', v: 'off' };
    if (/^(?:진동|무음)(?:\s*모드)?(?:을|를|좀)?\s*(?:꺼|끄|해제|풀)/.test(t) || /^(?:벨\s*소리|소리)(?:\s*모드)?(?:을|를|로|으로|좀)?\s*(?:켜|바꿔|해|나게)/.test(t)) return { k: 'ring', v: 'on' };
    if (m = t.match(/^(?:노래|음악|미디어|영상|유튜브)?\s*(?:소리|볼륨|음량)(?:을|를|좀)?\s*(.*)$/)) {
      if (/최대|끝까지|제일\s*크|맥스/.test(m[1])) return { k: 'vol', v: 9 }; if (/꺼|음소거|없애/.test(m[1])) return { k: 'vol', v: -9 };
      if (/키워|키우|크게|올려|높여|업/.test(m[1])) return { k: 'vol', v: /조금|살짝/.test(m[1]) ? 1 : 3 }; if (/줄여|줄이|작게|낮춰|내려|다운/.test(m[1])) return { k: 'vol', v: /조금|살짝/.test(m[1]) ? -1 : -3 };
    }
    // 음악
    if (/^(?:다음|담)\s*(?:곡|노래|거|영상)|^(?:노래|곡)\s*넘겨/.test(t)) return { k: 'media', v: 'next' };
    if (/^(?:이전|전|앞)\s*(?:곡|노래|영상)/.test(t)) return { k: 'media', v: 'prev' };
    if (R('^(?:노래|음악|재생|영상|' + MUS + ')?(?:을|를|좀)?\\s*(?:꺼|끄|멈춰|멈추|정지|일시\\s*정지|그만)').test(t)) return { k: 'media', v: 'pause' };
    if (/^(?:노래|음악)(?:을|를|좀)?\s*(?:틀어|켜|재생|들려|이어)/.test(t) || /^(?:이어서|계속)\s*(?:틀어|재생)/.test(t)) return { k: 'media', v: 'play' };
    if (m = t.match(R('^(.+?)(?:을|를|좀)?\\s*(?:틀어|재생|들려)' + E))) { const a = m[1].match(R('^(' + MUS + ')$')); return a ? { k: 'open', q: a[1] } : { k: 'play', app: '', q: m[1] }; }

    // 길안내
    const by = /걸어서|도보/.test(t) ? 'walk' : /버스|지하철|대중교통/.test(t) ? 'public' : 'car', u = t.replace(/\s*(?:걸어서|도보로?|버스로?|지하철로?|대중교통으로|대중교통|차로|자동차로)\s*/g, ' ').trim();
    const pl = s => s.replace(/^(?:에서|로|으로|에|을|를|켜고|열고|켜서|열어서)\s+/, '').replace(/\s*(?:까지|으로|로|에|을|를)?$/, '').replace(/\s*(?:가는|갈)(?:\s*길)?$/, '').trim();
    const V = '(?:켜|열어|찍어|찾아|안내|검색|실행|띄워|알려|보여|가)';
    if (m = u.match(R('^(?:(' + NAV + ')(?:에서|에|으로|로|을|를)?\\s*)(.*?)\\s*' + V + E, 'i'))) { const q = pl(m[2]); return q && !/^(?:앱|어플|좀)$/.test(q) ? { k: 'nav', q, app: m[1], by } : { k: 'open', q: m[1] }; }
    if (m = u.match(R('^(.+?)\\s+(' + NAV + ')(?:에서|에|으로|로|을|를)?\\s*' + V + '?' + E, 'i'))) return { k: 'nav', q: pl(m[1]), app: m[2], by };
    if (m = u.match(R('^(.+?)\\s*(?:까지|으로|로)?\\s*(?:가는\\s*)?길\\s*(?:을|좀)?\\s*(?:안내|찾|알려|보여)(?:기|아)?' + E)) || u.match(R('^(.+?)(?:까지|으로|로)\\s*(?:안내|찍어|데려다|네비|내비)' + E)) || u.match(/^(.+?)(?:까지|으로|로|에)\s*가자$/) || u.match(/^((?:우리\s*)?(?:집|회사|사무실))\s*가자$/) || u.match(/^(.+?)\s*가는\s*길$/)) { const q = pl(m[1]); if (q && !/^(?:어디|빨리|이제|같이)$/.test(q)) return { k: 'nav', q, app: '', by }; }

    // 폰 설정과 앱 열기
    if (/켜|꺼|끄|연결|바꿔|설정|열어|줄여|올려|낮춰|높여|보여|밝게|어둡게/.test(t)) for (const [r, v, n] of SET) if (r.test(t) && t.length < 20) return { k: 'set', v, n };
    if (/^(?:음성\s*)?녹음(?:기|\s*앱)?(?:을|를|좀)?\s*(?:켜|시작|해|하자|하|열어|실행)/.test(t)) return { k: 'open', q: '음성 녹음' };
    if (/^(?:사진|셀카|영상|동영상)\s*(?:을|를|좀)?\s*(?:찍)/.test(t)) return { k: 'open', q: '카메라' };
    if (m = t.match(R('^(.+?)\\s*(?:앱|어플|어플리케이션)?(?:을|를|좀)?\\s*(?:켜|열어|실행|띄워|들어가)' + E))) return { k: 'open', q: m[1].replace(/\s*(?:앱|어플)?(?:을|를|좀)?$/, '') };
    return null;
  }

  // 여러 개를 한꺼번에 시켜도 된다. 하나라도 폰 조작이 아니면 전체를 일정 해석기로 넘긴다
  function parse(text, o = {}) {
    o = { has: () => false, ...o }; const t = text.trim(); if (!t) return null;
    const r = routine(t, o.routines); if (r) return { name: r.say.split(',')[0].trim(), list: steps(r, o) };
    const w = one(t, o), parts = t.split(/\s*(?:,|그리고|그\s*다음에?)\s*|(?<=(?:으로|로|켜|틀|끄|열|하|이|우|춰|추|걸|꾸)고)\s+/).filter(Boolean);
    if (parts.length > 1 && !(w && /^(?:memo|ask|text|find|play)$/.test(w.k))) { const L = parts.map(p => one(p.replace(/켜고$/, '켜줘').replace(/틀고$/, '틀어줘').replace(/끄고$/, '꺼줘').replace(/열고$/, '열어줘').replace(/걸고$/, '걸어줘').replace(/바꾸고$/, '바꿔줘').replace(/(?:키우)고$/, '키워줘').replace(/(?:줄이)고$/, '줄여줘').replace(/하고$/, '해줘'), o)); if (L.every(Boolean)) return { list: L }; }
    return w ? { list: [w] } : null;
  }
  const steps = (r, o) => String(r.do || '').split(/[,\n]/).map(s => s.trim()).filter(Boolean).map(s => one(s, o) || { k: 'say', b: s });

  // 연락처 찾기. 확실할 때만 90점을 넘긴다
  const TT = '사장|부사장|부장|차장|과장|대리|사원|팀장|본부장|상무|전무|이사|대표|주임|책임|선임|수석|매니저|프로|실장|소장|센터장|교수|선생|원장|기사|회장|부문장|파트장';
  const jamo = s => [...flat(s)].flatMap(c => { const n = c.charCodeAt(0) - 0xAC00; return n >= 0 && n < 11172 ? [n / 588 | 0, 100 + ((n % 588) / 28 | 0), ...(n % 28 ? [200 + n % 28] : [])] : [c]; });
  function sim(a, b) { a = jamo(a); b = jamo(b); let d = [...Array(b.length + 1).keys()]; for (let i = 1; i <= a.length; i++) { const e = [i]; for (let j = 1; j <= b.length; j++) e[j] = Math.min(e[j - 1] + 1, d[j] + 1, d[j - 1] + (a[i - 1] !== b[j - 1])); d = e; } return 1 - d[b.length] / Math.max(a.length, b.length, 1); }
  function who(list, q) { const r = find(list, q); return !r.sure && /[가-힣]{2}이$/.test(q.trim()) ? [r, find(list, q.trim().slice(0, -1))].sort((a, b) => (b.list[0]?.s || 0) - (a.list[0]?.s || 0))[0] : r; }
  function find(list, q) {
    q = q.replace(/(?:님|씨)(?=\s|$)/g, '').trim(); const f = flat(q), out = new Map();
    const tk = q.split(/\s+/).flatMap(w => { const m = w.match(R('^(.{1,4}?)(' + TT + ')$')); return m ? [m[1], m[2]] : [w]; }).filter(Boolean);
    for (const c of list) {
      const n = c.n.replace(/님/g, ''), g = flat(n), ws = n.split(/[\s()\/_.,-]+/).filter(Boolean); let s = 0;
      if (!g) continue; if (g === f) s = 100; else if (f.length > 1 && g.includes(f)) s = 92; else if (tk.length > 1 && tk.every(w => w.length === 1 ? ws.some(x => x.startsWith(w)) : g.includes(flat(w)))) s = 91; else { const v = Math.max(sim(g, f), ...ws.filter(w => w.length > 1).map(w => sim(w, tk[0]) * .95)); if (v >= .7) s = Math.round(v * 80); }
      if (s) { const p = out.get(c.n); if (p) { if (!p.t.includes(c.t)) p.t.push(c.t); } else out.set(c.n, { n: c.n, t: [c.t], s }); }
    }
    const L = [...out.values()].sort((a, b) => b.s - a.s || a.n.length - b.n.length); for (const c of L) c.t.sort((a, b) => /^(?:\+82|0)10/.test(flat(b)) - /^(?:\+82|0)10/.test(flat(a)));
    const sure = L[0] && L[0].s > 90 && (!L[1] || L[1].s <= 90 || (L[0].s === 100 && L[1].s < 100)) && (L[0].t.length === 1 || !/^(?:\+82|0)10/.test(flat(L[0].t[1])));
    return { list: L.slice(0, 6), sure: !!sure };
  }

  const AL = { 카톡: ['com.kakao.talk'], 카카오톡: ['com.kakao.talk'], 톡: ['com.kakao.talk'], 유튜브: ['com.google.android.youtube'], 유튜브뮤직: ['com.google.android.apps.youtube.music'], 인스타: ['com.instagram.android'], 인스타그램: ['com.instagram.android'], 티맵: ['com.skt.tmap.ku'], tmap: ['com.skt.tmap.ku'], 네이버지도: ['com.nhn.android.nmap'], 네이버맵: ['com.nhn.android.nmap'], 카카오맵: ['net.daum.android.map'], 카카오지도: ['net.daum.android.map'], 카카오내비: ['com.locnall.KimGiSa'], 카카오네비: ['com.locnall.KimGiSa'], 구글지도: ['com.google.android.apps.maps'], 구글맵: ['com.google.android.apps.maps'], 네이버: ['com.nhn.android.search'], 블로그: ['com.nhn.android.blog'], 네이버블로그: ['com.nhn.android.blog'], 크롬: ['com.android.chrome'], 지메일: ['com.google.android.gm'], 구글드라이브: ['com.google.android.apps.docs'], 드라이브: ['com.google.android.apps.docs'], 클로드: ['com.anthropic.claude'], 챗지피티: ['com.openai.chatgpt'], 지피티: ['com.openai.chatgpt'], 제미나이: ['com.google.android.apps.bard'], 그록: ['ai.x.grok'], 음성녹음: ['com.sec.android.app.voicenote'], 녹음: ['com.sec.android.app.voicenote'], 녹음기: ['com.sec.android.app.voicenote'], 카메라: ['com.sec.android.app.camera'], 갤러리: ['com.sec.android.gallery3d'], 사진첩: ['com.sec.android.gallery3d'], 앨범: ['com.sec.android.gallery3d'], 삼성노트: ['com.samsung.android.app.notes'], 노트: ['com.samsung.android.app.notes'], 메모: ['com.samsung.android.app.notes'], 메모장: ['com.samsung.android.app.notes'], 시계: ['com.sec.android.app.clockpackage'], 캘린더: ['com.samsung.android.calendar'], 달력: ['com.samsung.android.calendar'], 삼성캘린더: ['com.samsung.android.calendar'], 구글캘린더: ['com.google.android.calendar'], 전화: ['com.samsung.android.dialer'], 문자: ['com.samsung.android.messaging', 'com.google.android.apps.messaging'], 메시지: ['com.samsung.android.messaging', 'com.google.android.apps.messaging'], 계산기: ['com.sec.android.app.popupcalculator'], 설정: ['com.android.settings'], 넷플릭스: ['com.netflix.mediaclient'], 팀즈: ['com.microsoft.teams'], 아웃룩: ['com.microsoft.office.outlook'], 엑셀: ['com.microsoft.office.excel'], 워드: ['com.microsoft.office.word'], 파워포인트: ['com.microsoft.office.powerpoint'], 피피티: ['com.microsoft.office.powerpoint'], 배민: ['com.sampleapp'], 배달의민족: ['com.sampleapp'], 쿠팡: ['com.coupang.mobile'], 토스: ['viva.republica.toss'], 당근: ['com.towneers.www'], 스레드: ['com.instagram.barcelona'], 페이스북: ['com.facebook.katana'], 텔레그램: ['org.telegram.messenger'], 멜론: ['com.iloen.melon'], 스포티파이: ['com.spotify.music'], 지니: ['com.ktmusic.geniemusic'], 플레이스토어: ['com.android.vending'], 길눈: ['kr.gilnun'] };
  function app(list, q) {
    const f = flat(q).replace(/^t맵$/, '티맵').replace(/(?:앱|어플)$/, ''), a = (AL[f] || []).map(p => list.find(x => x.p === p)).find(Boolean); if (a) return a;
    const e = list.find(x => flat(x.n) === f); if (e) return e; if (f.length > 1) { const i = list.filter(x => flat(x.n).includes(f)).sort((x, y) => x.n.length - y.n.length)[0]; if (i) return i; }
    const b = list.map(x => [sim(x.n, f), x]).sort((x, y) => y[0] - x[0])[0]; return b && b[0] >= .75 ? b[1] : null;
  }
  return { parse, one, who, app, sim, polite, flat, key };
})();
if (typeof module !== 'undefined') module.exports = Do;
