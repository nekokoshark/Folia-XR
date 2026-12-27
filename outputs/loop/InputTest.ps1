param($Ndk,$XrHeaders,$adb)
$ErrorActionPreference='Stop'
$exe='work/loop/input-test'
& "$Ndk/bin/aarch64-linux-android26-clang++.cmd" -std=c++17 -O2 -static-libstdc++ -Wall -Wextra -Werror "-I$XrHeaders" -Ioutputs/loop -Ioutputs/xr outputs/loop/tests/InputTest.cpp -o $exe
if($LASTEXITCODE){throw 'compile'}
$dir=(& $adb shell mktemp -d /data/local/tmp/folia-input.XXXXXXXX).Trim()
if($dir -notmatch '^/data/local/tmp/folia-input\.[a-zA-Z0-9]{8}$'){throw 'temp'}
try{
 & $adb push $exe "$dir/" |Out-Null
 if($LASTEXITCODE){throw 'push'}
 & $adb shell "chmod 700 $dir/input-test && $dir/input-test"
 $rc=$LASTEXITCODE
}finally{
 & $adb shell "rm -f $dir/input-test && rmdir $dir"
 if($LASTEXITCODE){throw 'cleanup'}
}
exit $rc
