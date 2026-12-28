from pathlib import Path
import sys
sys.path.insert(0,str(Path("work/loop/qa").resolve()))
from playwright.sync_api import sync_playwright
p=Path("outputs/bundled619");source=p.joinpath("BundledOffer.js").read_text(encoding="utf-8")
source=source.replace("await import('./useModsStore-C0VfrK42.js')","window.__mods").replace("await import('./main-DrkNAMiY.js')","window.__settings")
with sync_playwright() as pw:
 b=pw.chromium.launch(executable_path=r"C:\Program Files\Google\Chrome\Application\chrome.exe",args=["--disable-background-networking","--mute-audio"])
 for scenario in ("accept","decline","already-enabled","permission-refused","missing"):
  page=b.new_page(service_workers="block")
  page.route("http://127.0.0.1/**",lambda route:route.fulfill(status=200,content_type="text/html",body='<div id="root"><main data-folia-app-shell="true">Fixture</main></div>'))
  page.goto("http://127.0.0.1/")
  page.evaluate("""s=>{
    const mod={id:"folium-netease",enabled:s==="already-enabled"};
    window.Capacitor={Plugins:{FoliaMods:{}}};window.calls={community:0,toggle:0};
    const ss={modCommunityEnabled:false,handleToggleCommunityMods:async()=>{calls.community++;ss.modCommunityEnabled=s!=="permission-refused";return ss.modCommunityEnabled}};
    const ms={mods:s==="missing"?[]:[mod],refresh:async()=>{},toggleMod:async(id,yes)=>{calls.toggle++;if(id==="folium-netease"&&yes)mod.enabled=true;return {ok:true}}};
    window.__settings={r:{getState:()=>ss}};window.__mods={n:{getState:()=>ms}};
  }""",scenario)
  page.evaluate(source)
  if scenario in ("accept","decline","permission-refused"):
   page.locator("#folia360-netease-offer").wait_for()
   assert page.evaluate("calls")=={"community":0,"toggle":0},"no implicit permission"
   page.get_by_text("暂不启用" if scenario=="decline" else "启用网易云",exact=True).click()
   if scenario=="permission-refused":
    page.get_by_text("重试",exact=True).wait_for();assert page.evaluate("calls")=={"community":1,"toggle":0}
   else:
    page.locator("#folia360-netease-offer").wait_for(state="detached")
    assert page.evaluate("calls")==({"community":1,"toggle":1} if scenario=="accept" else {"community":0,"toggle":0})
  else:
   page.wait_for_timeout(300)
   assert page.locator("#folia360-netease-offer").count()==0
   assert page.evaluate("calls")=={"community":0,"toggle":0}
  page.close();print("OFFER_PASS",scenario)
 b.close()
