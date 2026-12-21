import { createServer } from 'node:http';
import { readFileSync } from 'node:fs';
import { pathToFileURL } from 'node:url';

const read = file => readFileSync(new URL(file, import.meta.url), 'utf8');

export function clean(input) {
  const rows = [], notes = [], seen = new Map();
  // Prefer canonical lowercase names when two records claim the same slot.
  const mixed = r => Number(r.service !== r.service.toLowerCase());
  for (const item of [...input].sort((a,b) => mixed(a)-mixed(b))) {
    const r = {...item, service:item.service.trim().toLowerCase()};
    const key = [r.date,r.service,r.region].join(' ');
    if (seen.has(key)) {
      const exact = JSON.stringify(r) === seen.get(key);
      notes.push(key + (exact ? ' — duplicate removed' : ' — conflicting row excluded ('+item.service+')'));
      continue;
    }
    seen.set(key, JSON.stringify(r));
    if (r.cost_usd < 0) {
      notes.push(key+' — negative cost excluded from spend');
      r.cost_usd = null;
    }
    if (r.p95_ms == null) notes.push(key+' — missing p95 omitted from peak');
    rows.push(r);
  }
  const dates = new Set(rows.map(r=>r.date));
  for (const name of new Set(rows.map(r=>r.service))) {
    const days = new Set(rows.filter(r=>r.service===name).map(r=>r.date));
    for (const day of dates) if (!days.has(day)) notes.push(day+' '+name+' — no reading, no estimate');
  }
  return {rows, notes:notes.sort()};
}

export function app(input) {
  const data = clean(input);
  const html = read('index.html');
  return createServer((req,res)=>{
    const url = new URL(req.url,'http://localhost');
    if (url.pathname === '/') {
      res.writeHead(200,{'Content-Type':'text/html; charset=utf-8'});
      return res.end(html);
    }
    if (url.pathname !== '/api/usage') return res.writeHead(404).end();
    const {service,from,to} = Object.fromEntries(url.searchParams);
    res.setHeader('Content-Type','application/json');
    const invalid = d => d !== undefined && (!/^\d{4}-\d\d-\d\d$/.test(d) ||
      !Number.isFinite(Date.parse(d)) || new Date(d).toISOString().slice(0,10)!==d);
    if (invalid(from)||invalid(to)||from>to)
      return res.writeHead(400).end(JSON.stringify({error:'Invalid date range'}));
    const rows = data.rows.filter(r=>(!service||r.service===service) &&
      (!from||r.date>=from) && (!to||r.date<=to));
    res.end(JSON.stringify({rows,notes:data.notes}));
  });
}

if (process.argv[1] && import.meta.url===pathToFileURL(process.argv[1]).href) {
  const port = Number(process.env.PORT || 3000);
  app(JSON.parse(read('service-usage.json'))).listen(port,'127.0.0.1',
    ()=>console.log('Open http://127.0.0.1:'+port));
}
