param($adb)
$ErrorActionPreference='Stop'
$w='work/sharp'
$files=@('bench','base.vert','sharp.vert','pack.vert','pack.frag','eq.vert','eq.frag','draw.frag','libfoliawall.so','libopenxr_loader.so')|%{"$w/$_"}
$dir=(& $adb shell mktemp -d /data/local/tmp/folia-bench.XXXXXXXX).Trim()
if($dir -notmatch '^/data/local/tmp/folia-bench\.[a-zA-Z0-9]{8}$'){throw 'temp'}
$paths=@($files|%{"$dir/"+(Split-Path $_ -Leaf)})
try{
 & $adb push $files "$dir/"
 if($LASTEXITCODE){throw 'push'}
 & $adb shell "cd $dir && chmod 700 bench && LD_LIBRARY_PATH=$dir ./bench"
 $rc=$LASTEXITCODE
}finally{
 & $adb shell rm -f $paths
 & $adb shell rmdir $dir
 if($LASTEXITCODE){throw 'cleanup'}
}
exit $rc
