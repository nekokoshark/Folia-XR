param($Ndk,$adb)
$ErrorActionPreference='Stop'
& "$Ndk/bin/aarch64-linux-android26-clang++.cmd" -std=c++17 -O2 -static-libstdc++ -Wall -Wextra -Werror outputs/town/Edge.cpp -lEGL -lGLESv3 -o work/town/edge
if($LASTEXITCODE){throw 'compile'}
$dir=(& $adb shell mktemp -d /data/local/tmp/folia-edge.XXXXXXXX).Trim()
if($dir -notmatch '^/data/local/tmp/folia-edge\.[a-zA-Z0-9]{8}$'){throw 'temp'}
try{
 & $adb push work/town/edge work/town/base.frag work/town/town.frag work/town/town.vert "$dir/"
 if($LASTEXITCODE){throw 'push'}
 & $adb shell "cd $dir && chmod 700 edge && ./edge"
 $rc=$LASTEXITCODE
}finally{
 & $adb shell "cd $dir && rm -f edge base.frag town.frag town.vert && rmdir $dir"
 if($LASTEXITCODE){throw 'cleanup'}
}
exit $rc
