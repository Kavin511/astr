import sqlite3, sys, os
src, dst = sys.argv[1], sys.argv[2]
variant = "dmsi"
if os.path.exists(dst): os.remove(dst)
s = sqlite3.connect(src); d = sqlite3.connect(dst)
rows = s.execute("select c0name,c1state,c2lat,c3lon,c4rank,c5search from place_content order by docid").fetchall()
def dedupe(t):
    seen=[]; 
    for w in t.split():
        if w not in seen: seen.append(w)
    return " ".join(seen)
states = sorted({r[1] for r in rows})
opts = "tokenize=simple, notindexed=name, notindexed=state, notindexed=lat, notindexed=lon, notindexed=rank"
if 'm' in variant: opts += ", matchinfo=fts3"
d.execute(f"create virtual table place using fts4(name,state,lat,lon,rank,search,{opts})")
if 's' in variant:
    d.execute("create table state(id integer primary key, name text)")
    d.executemany("insert into state values(?,?)", list(enumerate(states)))
idx = {n:i for i,n in enumerate(states)}
out=[]
for name,state,lat,lon,rank,search in rows:
    se = dedupe(search) if 'd' in variant else search
    st = idx[state] if 's' in variant else state
    if 'i' in variant: lat, lon = round(lat*1e5), round(lon*1e5)
    out.append((name,st,lat,lon,rank,se))
d.executemany("insert into place(name,state,lat,lon,rank,search) values(?,?,?,?,?,?)", out)
d.execute("insert into place(place) values('optimize')"); d.commit(); d.execute("vacuum"); d.close()
