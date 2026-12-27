param([string]$Sdk,[string]$Ndk,[string]$Jdk)
$ErrorActionPreference="Stop"
$jar="$Sdk\platforms\android-37.0\android.jar"
$bt="$Sdk\build-tools\36.0.0"
$w="work\gpu"
$src="outputs\gpu"
& "$Ndk\bin\aarch64-linux-android29-clang++.cmd" -std=c++17 -O2 -Wall -Wextra -static-libstdc++ -s -Ioutputs "$src\GpuTest.cpp" -lEGL -lGLESv3 -o "$src\walltest-arm64"
if($LASTEXITCODE){throw "GpuTest"}
$abi="$w\aar\jni\arm64-v8a"
New-Item -Force -ItemType Directory $abi,"$w\dex","$w\classes","$w\testclasses"|Out-Null
& "$Ndk\bin\aarch64-linux-android29-clang++.cmd" -std=c++17 -O2 -Wall -Wextra -Werror -static-libstdc++ -fPIC -shared -fvisibility=hidden "-Wl,-z,defs,-z,max-page-size=16384,-soname,libfoliawall.so" -s -Ioutputs "$src\WallJNI.cpp" -lEGL -lGLESv3 -o "$abi\libfoliawall.so"
if($LASTEXITCODE){throw "NDK"}
& "$Jdk\bin\javac.exe" --release 8 -cp $jar -d "$w\classes" "$src\Wall.java" "$src\WebPanel.java"
if($LASTEXITCODE){throw "javac"}
& "$Jdk\bin\jar.exe" cf "$w\aar\classes.jar" -C "$w\classes" .
if($LASTEXITCODE){throw "jar"}
'<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="io.local.foliawall"><uses-sdk android:minSdkVersion="29"/></manifest>'|Set-Content "$w\aar\AndroidManifest.xml" -Encoding ascii
'-keep class io.local.foliawall.Wall { *; }'|Set-Content "$w\aar\proguard.txt" -Encoding ascii
New-Item -Force -ItemType Directory "$w\aar\assets"|Out-Null
Copy-Item "$src\WallGeometry.js" "$w\aar\assets"
& "$Jdk\bin\jar.exe" cMf "$src\FoliaWall.aar" -C "$w\aar" .
if($LASTEXITCODE){throw "aar"}
& "$Jdk\bin\javac.exe" --release 8 -cp "$jar;$w\classes" -d "$w\testclasses" "$src\SurfaceTest.java"
if($LASTEXITCODE){throw "test"}
& "$bt\d8.bat" --min-api 29 --lib $jar --output "$w\dex" "$w\aar\classes.jar" "$w\testclasses\io\local\foliawall\SurfaceTest.class"
if($LASTEXITCODE){throw "d8"}
