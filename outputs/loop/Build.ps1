param([string]$Sdk,[string]$Ndk,[string]$XrHeaders)
$ErrorActionPreference='Stop'
$w='work\loop'
$src='outputs\loop'
$jar="$Sdk\platforms\android-37.0\android.jar"
$bt="$Sdk\build-tools\36.0.0"
foreach($d in 'prod','tests','dex','testDex','stub'){New-Item -ItemType Directory -Force "$w\$d"|Out-Null}
function check($step){if($LASTEXITCODE){throw $step}}
python "$src\GraphicsLink.py";check 'graphics'
python "$src\Make.py";check 'activity' 
javac --release 8 -encoding UTF-8 -cp $jar -d "$w\stub" outputs\bridge\tests\MainActivity.java;check 'stub'
$all=(ls outputs\bridge\src\*.java|? Name -ne 'XRActivity.java').FullName
javac --release 8 -encoding UTF-8 -cp "$jar;$w\stub" -d "$w\prod" $all "$src\XRActivity.java" "$src\WallLink.java" "$src\FramePort.java" outputs\gpu\Wall.java
check 'javac'
javac --release 8 -encoding UTF-8 -cp "$jar;$w\stub;$w\prod" -d "$w\tests" "$src\tests\StereoTest.java" outputs\bridge\tests\BridgeTest.java
check 'tests'
& "$bt\d8.bat" --min-api 26 --lib $jar --classpath "$w\stub" --output "$w\dex" (ls "$w\prod" -Recurse -Filter *.class).FullName
check 'dex'
& "$bt\d8.bat" --min-api 26 --lib $jar --classpath "$w\prod" --output "$w\testDex" (ls "$w\stub","$w\tests" -Recurse -Filter *.class).FullName
check 'testdex'
$cc="$Ndk\bin\aarch64-linux-android26-clang++.cmd"
$opts=@('-std=c++17','-O2','-fPIC','-shared','-static-libstdc++','-fvisibility=hidden','-s','-Wall','-Wextra','-Werror','-Wl,-z,defs,-z,max-page-size=16384')
& $cc $opts "-I$XrHeaders" -Ioutputs -Ioutputs/xr "$src\WallJNI.cpp" "$src\FrameLoop.cpp" "-L$w" -lopenxr_loader -llog "$src\WallApi.cpp" '-Wl,-soname,libfoliawall.so' -lGLESv3 -lEGL -o "$src\libfoliawall.so";check 'wall'
& $cc $opts "-I$src" "-I$XrHeaders" -Ioutputs/xr "$src\tests\ViewFixture.cpp" "-L$src" -lfoliawall -lGLESv3 -o "$w\libviewfixture.so";check 'view'
cp "$w\dex\classes.dex" "$src\classes2.dex"
cp "$w\testDex\classes.dex" "$w\tests.dex"
