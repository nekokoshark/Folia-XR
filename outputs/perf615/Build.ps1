param([string]$Sdk,[string]$Ndk,[string]$XrHeaders)
$ErrorActionPreference='Stop'
$w='work\perf615'
$src='outputs\loop'
$jar="$Sdk\platforms\android-37.0\android.jar"
$bt="$Sdk\build-tools\36.0.0"
foreach($d in 'prod','tests','dex','testDex','stub'){New-Item -ItemType Directory -Force "$w\$d"|Out-Null}
function check($step){if($LASTEXITCODE){throw $step}}
javac --release 8 -encoding UTF-8 -cp $jar -d "$w\stub" outputs\bridge\tests\MainActivity.java;check 'stub'
$all=(ls outputs\bridge\src\*.java|? Name -ne 'XRActivity.java').FullName
javac --release 8 -encoding UTF-8 -cp "$jar;$w\stub" -d "$w\prod" $all outputs/perf615/XRActivity.java "$src\WallLink.java" "$src\FramePort.java" outputs\gpu\Wall.java
check 'javac'
& "$bt\d8.bat" --min-api 26 --lib $jar --classpath "$w\stub" --output "$w\dex" (ls "$w\prod" -Recurse -Filter *.class).FullName
check 'dex'
Copy-Item "$w/dex/classes.dex" "$w/classes2.dex"
python outputs/perf615/Build.py
check 'package'
