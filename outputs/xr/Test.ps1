param([string]$adb)
$ErrorActionPreference='Stop'
$csv=(gc work\gpu\geometry.csv -Raw).Trim()
if($csv -notmatch '^[0-9]+(,[0-9]+){77}$'){throw 'geometry'}
$files=@('work\xr\tests.dex','outputs\xr\classes2.dex','work\bridge-build\libsessionfixture.so','work\xr\libviewfixture.so','outputs\xr\libfoliawall.so')
$dir=(& $adb shell mktemp -d /data/local/tmp/folia-stereo.XXXXXXXX).Trim()
if($dir -notmatch '^/data/local/tmp/folia-stereo\.[a-zA-Z0-9]{8}$'){throw 'temp'}
$paths=@($files|%{"$dir/"+(Split-Path $_ -Leaf)})
try{
 & $adb push $files "$dir/"
 if($LASTEXITCODE){throw 'push'}
 & $adb shell chmod 444 $paths
 if($LASTEXITCODE){throw 'mode'}
 foreach($test in 'BridgeTest','StereoTest'){
   $lines=& $adb shell "CLASSPATH=$dir/tests.dex:$dir/classes2.dex app_process -Djava.library.path=$dir /system/bin top.izuna.foliamajor.$test $csv"
   $rc=$LASTEXITCODE
   $lines
   if($rc -ne 0){throw "$test exit $rc"}
   if($test -eq 'StereoTest' -and @($lines -match 'STEREO_PASS').Count -ne 2){throw 'stereo'}
   if($test -eq 'BridgeTest' -and !($lines -match 'hash=d38e9e8bf6e1b27a')){throw 'schedule'}
 }
}finally{
 & $adb shell rm -f $paths
 & $adb shell rmdir $dir
 if($LASTEXITCODE){throw 'cleanup'}
 'TEMP_CLEAN'
}
