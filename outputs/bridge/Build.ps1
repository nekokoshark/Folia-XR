param([string]$Sdk,[string]$Ndk,[string]$Recovery)
$ErrorActionPreference='Stop'
$src='outputs\bridge'
$w='work\bridge-build'
$bt="$Sdk\build-tools\36.0.0"
$jar="$Sdk\platforms\android-37.0\android.jar"
foreach($dir in 'stub','prod','tests','mainDex','testDex'){
 New-Item -ItemType Directory -Force "$w\$dir"|Out-Null
}
function run($tool,[string[]]$params){
 & $tool @params
 if($LASTEXITCODE){throw "$tool exit $LASTEXITCODE"}
}
$jc=@('--release','8','-encoding','UTF-8','-nowarn')
run javac ($jc+@('-cp',$jar,'-d',"$w\stub","$src\tests\MainActivity.java"))
run javac ($jc+@('-cp',"$jar;$w\stub",'-d',"$w\prod")+(ls "$src\src\*.java").FullName)
run javac ($jc+@('-cp',"$jar;$w\stub;$w\prod",'-d',"$w\tests","$src\tests\BridgeTest.java"))
$dx=@('--min-api','26','--lib',$jar)
run "$bt\d8.bat" ($dx+@('--classpath',"$w\stub",'--output',"$w\mainDex")+(ls "$w\prod" -Filter *.class -Recurse).FullName)
run "$bt\d8.bat" ($dx+@('--classpath',"$w\prod",'--output',"$w\testDex")+(ls "$w\tests","$w\stub" -Filter *.class -Recurse).FullName)
run "$Ndk\bin\aarch64-linux-android26-clang.cmd" @('-fPIC','-shared','-O2','-s',"$src\tests\SessionFixture.c",'-o',"$w\libsessionfixture.so")
Copy-Item "$w\mainDex\classes.dex" "$src\classes2.dex"
Copy-Item "$w\testDex\classes.dex" "$w\tests.dex"
Copy-Item "$Recovery\classes2.dex" "$w\baseline.dex"
