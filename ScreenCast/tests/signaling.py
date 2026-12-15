import json, urllib.request, uuid
URL="https://jasuqnxrskhqfobsazwd.supabase.co/functions/v1/screencast-signal"
def call(action,**kw):
    req=urllib.request.Request(URL,data=json.dumps(dict(action=action,**kw)).encode(),headers={"Content-Type":"application/json","Origin":"https://utilitarios-two.vercel.app"})
    with urllib.request.urlopen(req,timeout=30) as r:
        assert r.headers.get("Access-Control-Allow-Origin")=="https://utilitarios-two.vercel.app"
        return json.load(r)
sdp="v=0\r\nm=video 9 UDP/TLS/RTP/SAVPF 96\r\n"
r=call("create",sdp=sdp)
assert len(r["code"])==6 and r["code"].isdigit()
c,t=r["code"],r["token"]
try:
    j=call("join",code=c)
    assert j["offer"]==sdp
    assert "error" in call("join",code=c)
    assert "error" in call("poll",code=c,token=str(uuid.uuid4()))
    assert call("answer",code=c,token=j["token"],sdp=sdp)["ok"]
    assert call("poll",code=c,token=t)["answer"]==sdp
    print("Signaling integration: create, join, unauthorized rejection, answer, poll passed")
finally:
    assert call("close",code=c,token=t)["ok"]
assert "error" in call("poll",code=c,token=j["token"])
print("Session close verified")