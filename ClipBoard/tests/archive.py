from pathlib import Path
import sqlite3,re
src=Path("ClipBoard/app/src/main/java/com/datapublicm/clipboard")
s=(src/"Groups.java").read_text()
ddl=re.findall(r'"(CREATE (?:TABLE|INDEX)[^"]+)"',s)
assert len(ddl)==4
db=sqlite3.connect(":memory:")
db.execute("CREATE TABLE clips (id INTEGER PRIMARY KEY AUTOINCREMENT, copied_at INTEGER NOT NULL, body TEXT NOT NULL)")
db.execute("INSERT INTO clips(copied_at,body) VALUES (1,'existing')")
for stmt in ddl: db.execute(stmt)
assert db.execute("SELECT body FROM clips").fetchone()[0]=="existing"
db.execute("INSERT INTO clip_groups(name,platform) VALUES ('TikTok','TikTok')")
db.execute("INSERT INTO clip_groups(parent,name) VALUES(1,'Ejercicios')")
db.execute("INSERT INTO saved_clips(source_id,copied_at,body,group_id) VALUES (1,1,'existing',1)")
db.execute("UPDATE saved_clips SET group_id=2 WHERE source_id=1")
db.execute("DELETE FROM clips")
assert db.execute("SELECT body,group_id FROM saved_clips").fetchone()==('existing',2)
db.execute("INSERT INTO clips(copied_at,body) VALUES (2,'new')")
assert db.execute("SELECT id FROM clips").fetchone()[0]==2
tree="WITH RECURSIVE tree(id) AS (SELECT ? UNION ALL SELECT g.id FROM clip_groups g JOIN tree t ON g.parent=t.id) "
assert db.execute(tree+"SELECT COUNT(*) FROM saved_clips WHERE group_id IN (SELECT id FROM tree)",(1,)).fetchone()[0]==1
db.execute(tree+"DELETE FROM saved_clips WHERE group_id IN (SELECT id FROM tree)",(2,))
db.execute(tree+"DELETE FROM clip_groups WHERE id IN (SELECT id FROM tree)",(2,))
assert db.execute("SELECT COUNT(*) FROM saved_clips").fetchone()[0]==0
assert db.execute("SELECT COUNT(*) FROM clips").fetchone()[0]==1
print("SQLite schema: migration preservation, independent archive, move, recursive count and delete passed")
