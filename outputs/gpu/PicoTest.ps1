param([Parameter(Mandatory=$true)][string]$adb)
$ErrorActionPreference='Stop'
$csv=(Get-Content work\gpu\geometry.csv -Raw).Trim()
if($csv -notmatch '^[0-9]+(,[0-9]+){77}$'){throw 'unexpected input'}
if((& $adb shell getprop ro.product.cpu.abi).Trim() -ne 'arm64-v8a'){throw 'expected ARM64'}
$dir=(& $adb shell mktemp -d /data/local/tmp/folia-wall.XXXXXXXX).Trim()
if($dir -notmatch '^/data/local/tmp/folia-wall\.[a-zA-Z0-9]{8}$'){throw 'temporary directory'}
try{
 & $adb push outputs\gpu\walltest-arm64 work\gpu\dex\classes.dex work\gpu\aar\jni\arm64-v8a\libfoliawall.so "$dir/"
 if($LASTEXITCODE){throw 'push'}
 & $adb shell chmod 444 "$dir/classes.dex" "$dir/libfoliawall.so"
 if($LASTEXITCODE){throw 'dex permissions'}
 & $adb shell chmod 700 "$dir/walltest-arm64"
 if($LASTEXITCODE){throw 'permissions'}
 & $adb shell "$dir/walltest-arm64"
 if($LASTEXITCODE){throw 'GPU test'}
 foreach($h in 1600,4000){
   & $adb shell "CLASSPATH=$dir/classes.dex app_process -Djava.library.path=$dir /system/bin io.local.foliawall.SurfaceTest $csv $h"
   if($LASTEXITCODE){throw 'surface test'}
 }
}finally{
 & $adb shell rm -f "$dir/classes.dex" "$dir/libfoliawall.so" "$dir/walltest-arm64"
 & $adb shell rmdir $dir
 if($LASTEXITCODE){throw 'temporary directory cleanup'}
}
Write-Output 'TEMP_CLEAN'

