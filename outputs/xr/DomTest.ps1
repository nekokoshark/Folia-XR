$ErrorActionPreference='Stop'
New-Item -ItemType Directory -Force work\gpu|Out-Null
$js=(gc outputs\xr\Page.js -Raw).Replace("GEOMETRY",(gc outputs\gpu\WallGeometry.js -Raw))
$html=(gc outputs\gpu\GeometryTest.html -Raw).Replace("const api=GEOMETRY;",$js)
$html=$html.Replace("api.collect(nav,2560,1600)","foliaWallRecords({view:'home',xrSource:2},true)").Replace("api.close();","if(foliaWallRecords({view:'player',xrSource:2},true)!==null)throw Error('player');")
$html|Set-Content work\gpu\frame.html -Encoding utf8
'<pre id="result"></pre><script>onmessage=e=>document.getElementById("result").textContent=e.data</script><iframe width="1280" height="800" src="frame.html"></iframe>'|Set-Content work\gpu\test.html -Encoding utf8
$chrome='C:\Program Files\Google\Chrome\Application\chrome.exe'
$url=([uri](Resolve-Path work\gpu\test.html).Path).AbsoluteUri
$profile="$pwd\work\gpu\profile"
$str=& $chrome --headless=new --no-first-run --disable-background-networking --disable-extensions "--user-data-dir=$profile" --window-size=1280,800 --force-device-scale-factor=1 --virtual-time-budget=500 --dump-dom $url 2>work\gpu\chrome.log|Out-String
if($str -notmatch 'id="result">DOM_PASS ([0-9,]+)</pre>'){throw 'DOM test failed'}
$matches[1]|Set-Content work\gpu\geometry.csv -Encoding ascii
"DOM_PASS "+$matches[1]
