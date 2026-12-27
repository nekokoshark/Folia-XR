param($Ndk,$XrHeaders)
$ErrorActionPreference='Stop'
$w='work/sharp'
$cc="$Ndk/bin/aarch64-linux-android26-clang++.cmd"
python outputs/sharp/Build.py
if($LASTEXITCODE){throw 'base'}
$opts=@('-std=c++17','-O2','-fPIC','-static-libstdc++','-Wall','-Wextra','-Werror','-s','-Wl,-z,defs,-z,max-page-size=16384')
& $cc $opts -shared -fvisibility=hidden "-I$XrHeaders" -Ioutputs -Ioutputs/xr -Ioutputs/loop -Ioutputs/sharp outputs/loop/WallJNI.cpp "$w/Loop.cpp" "-L$w" -lopenxr_loader -llog outputs/loop/WallApi.cpp '-Wl,-soname,libfoliawall.so' -lGLESv3 -lEGL -o "$w/libfoliawall.so"
if($LASTEXITCODE){throw 'wall'}
python outputs/sharp/Build.py package
if($LASTEXITCODE){throw 'package'}
& $cc $opts outputs/sharp/Bench.cpp "-L$w" -lfoliawall -lGLESv3 -lEGL -o "$w/bench"
if($LASTEXITCODE){throw 'bench'}
