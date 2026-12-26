// 말 해석기: 한국어로 대충 말한 문장을 일정·알람 명령으로 바꾼다. 인터넷이나 AI를 쓰지 않는다.
const Malil = (() => {
  const MIN = 60000, DAY = 86400000, WD = '일월화수목금토';
  const NAT = { 열한: 11, 열두: 12, 한: 1, 두: 2, 세: 3, 네: 4, 다섯: 5, 여섯: 6, 일곱: 7, 여덟: 8, 아홉: 9, 열: 10 };
  const day0 = d => { d = new Date(d); return new Date(d.getFullYear(), d.getMonth(), d.getDate()); };
  const addD = (d, n) => { d = new Date(d); return new Date(d.getFullYear(), d.getMonth(), d.getDate() + n); };
  const mon = d => addD(d, -((d.getDay() + 6) % 7));
  const sino = s => { let t = 0, u = 0; for (const c of s) { const n = '일이삼사오육칠팔구'.indexOf(c) + 1; if (c === '십') { t += (u || 1) * 10; u = 0; } else u = n; } return t + u; };

  function normal(s) {
    return (' ' + s + ' ')
      .replace(/(열한|열두|한|두|세|네|다섯|여섯|일곱|여덟|아홉|열)\s*(시간|시|달|주)(?=[\s\d반에쯤경정부까로뒤후동전짜간이]|$)/g, (_, a, b) => NAT[a] + b)
      .replace(/([일이삼사오육칠팔구십]*십[일이삼사오육칠팔구]?|오)\s*분(?=[\s에뒤후전동까부쯤짜]|$)/g, (_, a) => sino(a) + '분')
      .replace(/(십일|십이|십|[일이삼사오육칠팔구]|유|시)\s*월\s*(?=[일이삼사오육칠팔구십\d])/g, (_, a) => ({ 유: 6, 시: 10 }[a] || sino(a)) + '월 ')
      .replace(/(\d월\s*)([일이삼사오육칠팔구십]+)일/g, (_, a, b) => a + sino(b) + '일')
      .replace(/([이삼]?십[일이삼사오육칠팔구]?)일(?=[\s에부까날])/g, (_, a) => sino(a) + '일')
      .replace(/하루\s*(?=뒤|후|전)/g, '1일 ').replace(/이틀\s*(?=뒤|후|전|동안)/g, '2일 ').replace(/사흘\s*(?=뒤|후|전|동안)/g, '3일 ')
      .replace(/일주일\s*(?=뒤|후)/g, '1주 ').replace(/보름\s*(?=뒤|후)/g, '15일 ')
      .replace(/\s+/g, ' ');
  }

  // 시간 표현을 찾아 특수 글자 하나로 가려 두고, 무엇이었는지 items에 적는다
  function lex(src) {
    const items = []; let s = src;
    const mark = (re, f) => { s = s.replace(re, (...m) => { const v = f(m); if (!v) return m[0]; items.push(v); return ' ' + String.fromCharCode(0xE000 + items.length - 1) + ' '; }); };
    const P = '(?:쯤|경|정도)?\\s?(까지|부터|에서|으로|로|에는|에|~|-)?';
    mark(/(\d+)\s*(분|시간|일)\s*(반)?\s*전(?:에|부터)?/g, m => ({ k: 'lead', v: m[1] * { 분: 1, 시간: 60, 일: 1440 }[m[2]] + (m[3] ? 30 : 0) }));
    mark(/(\d+)\s*(일|주일|주|개월|달)\s*(?:뒤|후|있다가)(?:에)?/g, m => ({ k: 'date', off: m[2] === '일' ? +m[1] : m[2][0] === '주' ? m[1] * 7 : 0, mo: /달|개월/.test(m[2]) ? +m[1] : 0 }));
    mark(/(?:(\d+)\s*시간\s*(반)?\s*)?(?:(\d+)\s*분\s*)?(?:뒤|후|있다가|이따가?)(?:에)?(?=\s)/g, m => m[1] || m[3] ? { k: 'rel', v: (m[1] | 0) * 60 + (m[2] ? 30 : 0) + (m[3] | 0) } : 0);
    mark(/(\d+)\s*시간\s*(반)?\s*(?:(\d+)\s*분)?\s*(?:동안|짜리|간)/g, m => ({ k: 'dur', v: m[1] * 60 + (m[2] ? 30 : 0) + (m[3] | 0) }));
    mark(/(\d+)\s*분\s*(?:동안|짜리|간)/g, m => ({ k: 'dur', v: +m[1] }));
    mark(/매일|날마다/g, () => ({ k: 'rec', days: [0, 1, 2, 3, 4, 5, 6], f: 'DAILY' }));
    mark(/평일(?:마다|에)?|주중(?:마다|에)?/g, () => ({ k: 'rec', days: [1, 2, 3, 4, 5], f: 'WEEKLY' }));
    mark(/주말마다|매주\s*주말(?:에)?/g, () => ({ k: 'rec', days: [6, 0], f: 'WEEKLY' }));
    mark(/매주\s*((?:[월화수목금토일](?:요일)?(?:이랑|하고|랑|,|\s)*)+)(?:마다|에)?(?=\s)/g, m => { const d = [...m[1].replace(/요일|이랑|하고|랑/g, '')].map(c => WD.indexOf(c)).filter(n => n >= 0); return d.length ? { k: 'rec', days: d, f: 'WEEKLY' } : 0; });
    mark(/([월화수목금토일])요일마다/g, m => ({ k: 'rec', days: [WD.indexOf(m[1])], f: 'WEEKLY' }));
    mark(/(?:매달|매월)\s*(\d{1,2})일(?:에|마다)?/g, m => ({ k: 'rec', md: +m[1], f: 'MONTHLY' }));
    mark(/(?:(\d{4})년\s*)?(\d{1,2})\s*월\s*(\d{1,2})\s*일(?:날)?\s?(까지|부터|으로|로|에)?/g, m => m[2] <= 12 && m[3] <= 31 ? { k: 'date', y: +m[1] || 0, m: +m[2], d: +m[3], p: m[4] } : 0);
    mark(/(?<!\d)(\d{1,2})\/(\d{1,2})(?!\d)\s?(까지|부터|으로|로|에)?/g, m => m[1] <= 12 && m[2] <= 31 ? { k: 'date', y: 0, m: +m[1], d: +m[2], p: m[3] } : 0);
    mark(/(다음\s*달|담\s*달|이번\s*달)\s*(?:(\d{1,2})\s*일|말일|말)\s?(까지|부터|으로|로|에)?/g, m => ({ k: 'date', nm: /이번/.test(m[1]) ? 0 : 1, d: +m[2] || 0, p: m[3] }));
    mark(/(다다음\s*주|다음\s*주|담\s*주|차주|이번\s*주|금주)\s*(?:의\s*)?([월화수목금토일])(?:요일)?(?:날)?\s?(까지|부터|으로|로|에)?(?=\s)/g, m => ({ k: 'date', w: /다다음/.test(m[1]) ? 2 : /이번|금주/.test(m[1]) ? 0 : 1, wd: WD.indexOf(m[2]), p: m[3] }));
    mark(/(?:오는\s*)?([월화수목금토일])요일(?:날)?\s?(까지|부터|으로|로|에)?(?=\s)/g, m => ({ k: 'date', wd: WD.indexOf(m[1]), p: m[2] }));
    mark(/(다다음\s*주|다음\s*주|담\s*주|차주|이번\s*주|금주)\s?(으로|로|에)?(?=\s)/g, m => ({ k: 'week', w: /다다음/.test(m[1]) ? 2 : /이번|금주/.test(m[1]) ? 0 : 1, p: m[2] }));
    mark(/(내일\s*모레|모레|글피|내일|낼|오늘|주말)\s?(까지|부터|으로|로|에)?(?=\s)/g, m => m[1] === '주말' ? { k: 'date', wd: 6, p: m[2] } : ({ k: 'date', off: /모레/.test(m[1]) ? 2 : m[1] === '글피' ? 3 : m[1] === '오늘' ? 0 : 1, p: m[2] }));
    mark(/(?<!\d)(\d{1,2})일(?:날)?\s?(까지|부터|으로|로|에)?(?=\s)/g, m => m[1] >= 1 && m[1] <= 31 ? { k: 'date', dom: +m[1], p: m[2] } : 0);
    mark(new RegExp('(?:(새벽|아침|오전|낮|점심|오후|저녁|밤)\\s*(?:에\\s*)?)?(?<!\\d)(\\d{1,2})\\s*(?:시(?!간)\\s*(?:(\\d{1,2})\\s*분|(반))?|:(\\d{2}))\\s?' + P, 'g'), m => +m[2] <= 24 ? { k: 'time', ap: m[1], h: +m[2], mi: m[4] ? 30 : +(m[3] || m[5] || 0), p: m[6] } : 0);
    mark(/(정오|자정)\s?(까지|부터|으로|로|에)?/g, m => ({ k: 'time', ap: 'x', h: m[1] === '정오' ? 12 : 24, mi: 0, p: m[2] }));
    const at = c => c.charCodeAt(0) - 0xE000;
    return { items, s, at };
  }

  function dateOf(it, now, time) {
    const t0 = day0(now);
    if (it.mo) return new Date(t0.getFullYear(), t0.getMonth() + it.mo, t0.getDate());
    if (it.off != null) return addD(t0, it.off);
    if (it.dom) { let d = new Date(t0.getFullYear(), t0.getMonth(), it.dom); if (d < t0) d = new Date(t0.getFullYear(), t0.getMonth() + 1, it.dom); return d; }
    if (it.nm != null) return it.d ? new Date(t0.getFullYear(), t0.getMonth() + it.nm, it.d) : new Date(t0.getFullYear(), t0.getMonth() + it.nm + 1, 0);
    if (it.m) { let d = new Date(it.y || t0.getFullYear(), it.m - 1, it.d); if (!it.y && d < t0) d = new Date(t0.getFullYear() + 1, it.m - 1, it.d); return d; }
    if (it.w != null) return addD(mon(t0), it.w * 7 + (it.wd + 6) % 7);
    let n = (it.wd - t0.getDay() + 7) % 7;
    if (!n && time && now.getHours() * 60 + now.getMinutes() >= time) n = 7;
    return addD(t0, n);
  }
  // 오전·오후를 말하지 않았으면 상황에 맞게 짐작하고 guess로 표시한다
  function hm(t, kind, word) {
    let h = t.h, next = 0, guess = false;
    const ap = t.ap;
    if (ap === 'x' || h > 12) { }
    else if (ap === '새벽' || ap === '아침' || ap === '오전') { if (h === 12) h = 0; }
    else if (ap === '밤') { if (h === 12) { h = 0; next = 1; } else if (h <= 4) next = 1; else h += 12; }
    else if (ap === '낮' || ap === '점심') { if (h < 7) h += 12; }
    else if (ap) { if (h < 12) h += 12; }
    else if (h !== 12) {
      guess = true;
      if (kind === 'alarm') { if (h < 5 && !/깨워|기상/.test(word)) h += 12; }
      else if (h < 7 || (h < 11 && /저녁|회식|술|야식|영화/.test(word)) || (h === 7 && !/아침|조식|출근|비행|공항/.test(word))) h += 12;
    }
    if (h === 24) { h = 0; next = 1; }
    return { min: h * 60 + t.mi, next, guess };
  }

  function build(items, kind, word, now, base, prev) {
    const g = k => items.filter(i => i.k === k), o = {};
    const dates = g('date'), times = g('time'), rec = g('rec')[0], rel = g('rel')[0], week = g('week')[0];
    if (g('lead')[0]) o.lead = g('lead')[0].v;
    if (rel) { o.start = new Date(Math.ceil((+now + rel.v * MIN) / MIN) * MIN); o.timed = true; o.dated = true; return o; }
    let t = times[0] && hm(times[0], kind, word);
    if (!t) {
      const m = word.match(/(새벽|아침|오전|점심|오후|저녁|밤)/);
      const wantsTime = kind === 'alarm' || (m && new RegExp(m[1] + '(에|\\s|$)').test(word));
      if (m && wantsTime && !/전화|통화/.test(m[1])) t = { min: { 새벽: 5, 아침: kind === 'alarm' ? 7 : 9, 오전: 10, 점심: 12, 오후: 14, 저녁: 19, 밤: 21 }[m[1]] * 60, next: 0, guess: true, vague: m[1] };
    }
    let d = dates[0] ? dateOf(dates[0], now, t && t.min) : week ? (week.w ? addD(mon(day0(now)), week.w * 7) : day0(now)) : base || null;
    o.dated = !!(dates[0] || week); o.timed = !!t; o.week = week && !dates[0] ? week.w : null;
    if (rec) {
      o.rec = rec; o.dated = true;
      if (!dates[0]) for (let i = 0; i < 40; i++) { d = addD(day0(now), i); if ((rec.md ? d.getDate() === rec.md : rec.days.includes(d.getDay())) && (!t || +d + t.min * MIN > +now)) break; }
    }
    if (t) {
      o.guess = t.guess;
      if (!d) {
        d = day0(now);
        let at = +d + (t.min + t.next * 1440) * MIN;
        if (at <= +now) {
          const pm = t.min + 720;
          if (t.guess && !t.vague && pm < (kind === 'alarm' ? 1440 : 1260) && +d + pm * MIN > +now && !/깨워|기상/.test(word)) t.min = pm; else d = addD(d, 1);
        } else if (kind === 'alarm' && t.guess && t.min >= 720 && +d + (t.min - 720) * MIN > +now) t.min -= 720;
      }
      if (prev && t.guess && !dates[0] && t.min < 720 && +d + t.min * MIN <= +prev && +d + (t.min + 720) * MIN > +prev) t.min += 720;
      o.start = new Date(d.getFullYear(), d.getMonth(), d.getDate() + t.next, 0, t.min);
      const e = times.length > 1 && (/부터|에서|~|-/.test(times[0].p || '') || times[1].p === '까지') && times[1];
      if (e) { let em = hm(e, kind, word).min; if (!e.ap) while (em <= t.min && em < 1440) em += 720; if (em <= t.min) em += 720; o.end = new Date(d.getFullYear(), d.getMonth(), d.getDate(), 0, em); }
      else if (dates[1] && dates[1].p === '까지') { const d2 = dateOf(dates[1], now); if (d2 > d) o.end = new Date(+d2 + t.min * MIN + 60 * MIN); }
      if (!o.end || o.end <= o.start) o.end = new Date(+o.start + (g('dur')[0]?.v || 60) * MIN);
    } else if (d) {
      o.allDay = true; o.start = d; let l = d;
      if (dates[1]) { const d2 = dateOf(dates[1], d > now ? d : now); if (d2 > d) l = d2; }
      o.end = addD(l, 1);
    }
    return o;
  }

  const CMD = [/(?:알람|캘린더|달력)\s*(?:은|는|에)?\s*(?:말고|빼고|없이)(?=\s)/g, /(?:시계|알람|캘린더)\s*(?:앱|어플)(?:에다가?|에도|에|이랑|랑|으로)?(?=\s)/g, /시계에(?=\s)/g,
    /(?:삼성\s*)?(?:캘린더|달력|일정표|스케줄표)(?:에다가?|에도|에|이랑|랑)?(?=\s)/g, /(?:등록|추가|저장|기록|입력|설정|세팅)\s*(?:좀\s*)?(?:해\s*(?:줘|놔|둬|주세요|줄래)?요?|하고|시켜\s*줘)?(?=\s)/g,
    /(?:넣고|잡고|넣어|잡아|맞춰|맞쳐|걸어|적어|만들어|울려|켜|깨워|알려|말해|보여|읽어|확인해|챙겨)\s*(?:놔\s*)?(?:줘|놔|둬|주세요|줄래|주라)?요?(?=\s)/g,
    /알람(?:도|이랑|을|으로|로|이|은|하고)?(?=\s)/g, /(?:일정|스케줄)(?:으로|로|을|를|도|이|에|은|이랑)?(?=\s)/g];
  const VERB = /(?:가|오|나|보|사|내|하|자|타|만나|보내|챙기|마시|들르|주|쓰|끄|켜|서|치|떠나|일어나|기다리|부르|배우|빌리|맡기|올리|내리|바꾸|고치|돌리|시키)$/;
  const gi = v => /[가-힣]{2,}하$/.test(v) ? v.slice(0, -1) : v + '기';
  // 받침 k(8=ㄹ)를 떼고, 그 받침이 없으면 빈 값
  const cut = (v, k) => { const n = v.charCodeAt(v.length - 1) - 0xAC00; return n >= 0 && n % 28 === k ? v.slice(0, -1) + String.fromCharCode(0xAC00 + n - k) : ''; };
  function stem(v) {
    if (/[아어]$/.test(v) && v.length > 1) return v.slice(0, -1).replace(/들$/, '듣').replace(/도$/, '돕');
    const l = v.slice(-1), h = v.slice(0, -1); if (l === '해') return h + '하'; if (l === '켜' || l === '서') return v; if (l === '러') return h + '르';
    const n = l.charCodeAt(0) - 0xAC00, j = Math.floor(n % 588 / 28), to = { 6: 20, 9: 8, 14: 13, 4: 18, 10: 11 }[j];
    return n % 28 === 0 && to != null ? h + String.fromCharCode(0xAC00 + n + (to - j) * 28) : v;
  }
  // 말한 문장을 캘린더 칸(제목·장소·메모)으로 나눈다
  function titleOf(s) {
    let loc = '', memo = '';
    s = s.replace(/\s(?:장소는|장소|위치는)\s+(\S+?)(?:이야|이고|야|고|입니다|로\s*해\S*)?(?=\s)/, (_, a) => { loc = a; return ' '; }).replace(/\s(?:메모는|메모로|메모|준비물은|준비물)\s+(.+)$/, (m, a) => { memo = (/준비물/.test(m) ? '준비물: ' : '') + a.replace(/[\uE000-\uE0FF]/g, ' '); return ' '; });
    const k = s.match(/^(.*?\S)\s*(?:있는데|있고|있어서|있으니까|있거든|인데|이라서|이고)\s+(.+)$/);
    if (k && !memo) { const a = one1(k[1] + ' '), b = one1(' ' + k[2] + ' '); if (a.title && b.title.length > 1) { s = k[1] + ' '; memo = b.title; } }
    const o = one1(s); loc = loc || o.loc; let title = o.title;
    if (loc && !/(?:기|출발|퇴근|도착)$/.test(title)) title = title.replace(new RegExp('(^|\\s)' + loc.replace(/[^가-힣\w]/g, '.') + '에서(\\s|$)'), ' ').trim() || title;
    return { title, loc, memo: memo.replace(/\s+/g, ' ').trim().replace(/(?:이야|야|해\s*줘|이고)$/, '').trim() };
  }
  function one1(s) {
    let loc = '';
    s = s.replace(/[\uE000-\uE0FF]/g, ' ').replace(/[.!?~]+(?=\s)/g, ' ') + ' ';
    for (const r of CMD) s = s.replace(r, ' ');
    s = s.replace(/\s(\S{1,12})에서(?=\s)/, (m, a) => { loc = a; return m; });
    s = s.replace(/([가-힣]+)야\s*(?:만\s*)?(?:돼|되|하|함|한|할|됨|해|될)[가-힣]*/g, (_, v) => gi(stem(v)))
      .replace(/([가-힣]+)\s*(?:거|건|것)(?:니까|라서|라|든|야|예요|에요|임|다|고)?(?=\s)/g, (m, v) => { const k = cut(v, 8); return k ? gi(k) : m; })
      .replace(/([가-힣]+?)(으)?(?:니까|라고)(?=\s)/g, (m, v, u) => /^(?:있|없)$/.test(v) ? v + '어' : u || VERB.test(v) ? gi(v) : v.replace(/(?<=\S)이$/, ''))
      .replace(/\s(?:그때|그\s?시간|그\s?시각|그날|이때)(?:로|에|쯤|까지|맞춰서?)?(?=\s)/g, ' ').replace(/\s(?:그거|그걸|이거|이걸|그렇게|이렇게|그걸로)(?=\s)/g, ' ');
    s = s.replace(/\s+/g, ' ').trim();
    for (let p; p !== s;) {
      p = s;
      s = s.replace(/^(?:음+|어+|아+|그|저기|자|그러니까|그니까|그리고|그담에|나|내가|저|제가|좀|혹시|야|클로드)\s+/, '')
        .replace(/\s*(?:이|(?<!휴|여|평|시|상|참|외|등|단|정|작)가)?\s*(?:있어요?|있음|있다|있는데|있거든|있고|있습니다|있으니까|잡혔어|잡혔는데|잡힘|생겼어|할\s*거야|할게|할거야|간다|갈거야|갈\s*거야)$/, '')
        .replace(/(\S)으?라고$/, '$1기').replace(/기로\s*(?:했어|함|했음|했는데|했다)요?$/, '기').replace(/(?:이야|이에요|입니다|인데|이고|이거든|(?<=\S\S)(?<!분|심)야|예요)$/, '').replace(/\s(?:좀|꼭|다시|한번|도|에|은|는|을|를|거|해줘|해|줘|줘요|주세요)$/, '')
        .replace(/(?<=[가-힣]{2})(?:을|를)$/, '').trim();
    }
    return { title: s, loc };
  }

  function one(src, now, base, prev) {
    const L = lex(normal(src)), { items } = L, plain = L.s.replace(/[\uE000-\uE0FF]/g, ' ').replace(/\s+/g, ' ');
    const T = titleOf(L.s);
    const ask = /뭐\s*(?:있|야|지|였|하|해)|무슨\s*(?:일정|약속)|어떤\s*(?:일정|약속)|(?:일정|스케줄|약속)\S*\s*(?:좀\s*)?(?:알려|보여|읽어|말해|확인|있어\s*\?|있나|있니|뭐)|언제/.test(plain);
    const mv = plain.match(/(옮겨|옮기|미뤄|미루|미룰|당겨|당기|늦춰|바꿔|변경|연기)/);
    if (/취소|삭제|지워|지우|없애|빼\s*줘/.test(plain) && !/취소표|삭제\s*작업/.test(plain)) {
      const o = build(items, 'event', plain, now), q = T.title.replace(/(?:을|를|은|는)?\s*(?:전부|모두|싹|다)?\s*(?:취소|삭제|지워|지우|없애|빼)\S*(?:\s*\S*)?$/, '').replace(/(?:을|를|전부|모두)$/, '').trim();
      return { type: 'delete', q: /^(?:전부|모두|다|거|것)?$/.test(q) ? '' : q, ...when(o, now) };
    }
    if (mv) {
      const back = /당/.test(mv[1]), sh = plain.match(/(?:(\d+)\s*시간\s*(반)?)?\s*(?:(\d+)\s*분)?\s*(?:만\s*)?(?:더\s*)?(?:뒤로\s*|앞으로\s*)?(?:옮겨|옮기|미뤄|미루|당겨|당기|늦춰|앞당)/);
      const chars = [...L.s], last = Math.max(-1, ...chars.map((c, i) => /[가-힣A-Za-z]/.test(c) && i < L.s.indexOf(mv[1]) && !/^(?:로|으로|만|좀|더|뒤로|앞|앞으로)$/.test(L.s.slice(0, i + 1).split(' ').pop() + L.s.slice(i + 1).split(' ')[0]) ? i : -1));
      const a = [], b = []; chars.forEach((c, i) => { const n = L.at(c); if (n >= 0 && items[n]) (i < last ? a : b).push(items[n]); });
      const q = T.title.replace(/(\S*?)(?:을|를|은|는|만)?\s*(?:\d+\s*시간\s*반?)?\s*(?:\d+\s*분)?\s*(?:만|더|으로|로|뒤로|앞으로)?\s*(?:앞)?(?:옮겨|옮기|미뤄|미루|미룰|당겨|당기|늦춰|바꿔|변경|연기)\S*(?:\s*\S*)?$/, '$1').replace(/(?:을|를)$/, '').trim();
      const o = build(a, 'event', plain.slice(0, 0), now), c = { type: 'move', q, ...when(o, now) };
      if (sh && (sh[1] || sh[3])) return { ...c, shift: ((sh[1] | 0) * 60 + (sh[2] ? 30 : 0) + (sh[3] | 0)) * (back ? -1 : 1) };
      const n = build(b.length ? b : a, 'event', '', now);
      if (!b.length) Object.assign(c, { from: null, at: null });
      if (!n.dated && !n.timed) return { type: 'unknown', text: src };
      return { ...c, toDate: n.dated ? day0(n.start) : null, toMin: n.timed ? n.start.getHours() * 60 + n.start.getMinutes() : null, toLen: b.filter(i => i.k === 'time').length > 1 ? (n.end - n.start) / MIN : null, guess: n.guess };
    }
    if (ask) {
      const o = build(items, 'event', '', now), q = T.title.replace(/\s*(?:은|는|이|가)?\s*(?:언제|뭐|무슨|어떤|약속)\S*(?:\s*\S*)?$/, '').replace(/^(?:뭐|무슨|어떤|약속|좀).*$/, '').trim();
      return { type: 'query', q, ...when(o, now) };
    }
    // 어디에 넣을지: 알람이라고 하면 시계 앱, 아니면 캘린더. 둘 다 말했을 때만 양쪽에
    const wake = /깨워|기상/.test(plain), noA = /알람\s*(?:은|는)?\s*(?:말고|빼고|없이)/.test(plain), noC = /(?:캘린더|달력)\s*(?:은|는|에)?\s*(?:말고|빼고)/.test(plain);
    const al = wake || (/알람|시계\s*(?:앱|어플|에)/.test(plain) && !noA), cal = /캘린더|달력|일정|스케줄/.test(plain) && !noC, both = al && (cal || /알람도/.test(plain));
    const lead = items.find(i => i.k === 'lead');
    const kind = al && !both ? 'alarm' : 'event', o = build(items, kind, plain, now, base, prev);
    if (!o.start) return { type: 'unknown', text: src, title: T.title };
    if (kind === 'alarm' && o.allDay) return { type: 'unknown', text: src, need: 'time', title: T.title };
    let title = T.title;
    if (!items.some(i => i.k === 'time')) title = title.replace(/^(?:새벽|아침|오전|오후|밤|저녁|점심)에\s*/, '').replace(/^(?:새벽|오전|오후)\s+/, '');
    title = title.replace(/^(?:새벽|아침|오전|오후|밤|저녁|점심)(?:에)?$/, kind === 'alarm' ? '' : '$&');
    const c = { type: kind, title: title || (kind === 'alarm' ? (wake ? '기상' : '알람') : '일정'), loc: T.loc, memo: T.memo || '', start: o.start, end: o.end, allDay: !!o.allDay, rec: o.rec || null, guess: !!o.guess, lead: lead ? lead.v : null, alarm: both };
    return c;
  }
  // 조회·삭제·변경에서 찾을 범위
  function when(o, now) {
    if (o.week != null) { const m = addD(mon(day0(now)), o.week * 7); return { from: m, to: addD(m, 7), at: null, label: ['이번 주', '다음 주', '다다음 주'][o.week] }; }
    if (!o.start) return { from: null, to: null, at: null };
    const d = day0(o.start), end = o.allDay ? o.end : addD(d, 1);
    return { from: o.dated ? d : null, to: o.dated ? end : null, at: o.timed ? o.start.getHours() * 60 + o.start.getMinutes() : null };
  }
  const has = s => lex(normal(s)).items.some(i => /date|time|rel|rec|week/.test(i.k));
  function parse(text, now = new Date()) {
    const raw = text.trim().split(/(?<=[가-힣]\s?(?:이고|있고|하고|되고|돼고|가고|주고|놓고))\s+|\s*(?:그리고|그담에|그 다음에)\s*|[,.\n;]+\s*/).filter(Boolean), parts = [];
    for (const p of raw) { if (parts.length && !(has(p) && has(parts[parts.length - 1]))) parts[parts.length - 1] += ' ' + p; else parts.push(p); }
    let base = null, prev = null; const out = [];
    for (const p of parts) { const c = one(p, now, base, prev); c.src = p; c.al = /알람|시계\s*(?:앱|어플)/.test(p); if (c.type === 'alarm' && c.lead) { c.start = new Date(+c.start - c.lead * MIN); c.lead = 0; } out.push(c); if (c.start) { base = day0(c.start); prev = c.allDay ? null : c.start; } }
    return out;
  }
  const flat = s => (s || '').replace(/\s+/g, '').toLowerCase();
  // 말한 이름과 비슷한 일정 고르기
  function match(list, c) {
    const q = flat(c.q);
    return list.filter(e => {
      if (c.at != null && !e.allDay) { const m = new Date(e.start), v = m.getHours() * 60 + m.getMinutes(); if (v !== c.at && (v + 720) % 1440 !== c.at) return false; }
      if (!q) return true;
      const t = flat(e.title + (e.loc || ''));
      return t.includes(q) || (t.length > 1 && q.includes(t)) || c.q.split(/\s+/).some(w => w.length > 1 && t.includes(flat(w).replace(/(?:이랑|랑|하고|와|과)$/, '')));
    });
  }
  function rrule(r) { return r.f === 'DAILY' ? 'FREQ=DAILY' : r.f === 'MONTHLY' ? 'FREQ=MONTHLY;BYMONTHDAY=' + r.md : 'FREQ=WEEKLY;BYDAY=' + r.days.map(d => ['SU', 'MO', 'TU', 'WE', 'TH', 'FR', 'SA'][d]).join(','); }
  return { parse, match, rrule, has, day0, addD, mon, MIN, DAY, WD };
})();
if (typeof module !== 'undefined') module.exports = Malil;
