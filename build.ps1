param([string]$Jdk=$env:JAVA_HOME,[string]$Sdk=$env:ANDROID_HOME,[string]$SigningDir="signing")
$ErrorActionPreference='Stop'
if(!$Jdk -or !$Sdk){throw 'Pass -Jdk and -Sdk or set JAVA_HOME and ANDROID_HOME'}
$env:JAVA_HOME=$Jdk
$bt=Join-Path $Sdk 'build-tools\34.0.0'
$api=Join-Path $Sdk 'platforms\android-34\android.jar'
$stubs='lib\openmemories-stubs-f8df350.jar'
function Invoke-BuildTool($exe,[string[]]$params){
    & $exe @params
    if($LASTEXITCODE -ne 0){throw "$exe exited $LASTEXITCODE"}
}
Push-Location $PSScriptRoot
try{
    if((Get-FileHash $stubs).Hash -ne '397a720581b3056d6b3806f217b75b312ff712885e3ca085da7a015897440602'){throw 'Invalid stubs'}
    $b="build\"+[Guid]::NewGuid().ToString('N')
    New-Item -Type Directory -Path "$b\app","$b\test","$b\dex" | Out-Null
    $flags=@('-encoding','UTF-8','-proc:none','-source','8','-target','8')
    $sources=Get-ChildItem src -Filter *.java | Select-Object -ExpandProperty FullName
    Invoke-BuildTool "$Jdk\bin\javac.exe" ($flags+@('-bootclasspath',$api,'-classpath',$stubs,'-d',"$b\app")+$sources)
    Invoke-BuildTool "$Jdk\bin\javac.exe" @('-encoding','UTF-8','-classpath',"$b\app",'-d',"$b\test",'test\Check.java')
    Invoke-BuildTool "$Jdk\bin\java.exe" @('-Djava.awt.headless=true','-cp',"$b\app;$b\test",'dev.dykomenko.flashcatch.Check',$b)
    # Compile a separate JVM simulation. Its fake hardware types never enter the APK.
    $sim=Get-ChildItem test\simulation -Filter *.java | Select-Object -ExpandProperty FullName
    $logic=@('src\Detector.java','src\Run.java','src\RawGate.java','src\RawCamera.java','src\RawSession.java')
    Invoke-BuildTool "$Jdk\bin\javac.exe" (@('-encoding','UTF-8','-proc:none','-d',"$b\simulation")+$logic+$sim)
    Invoke-BuildTool "$Jdk\bin\java.exe" @('-cp',"$b\simulation",'dev.dykomenko.flashcatch.RawTest')
    Invoke-BuildTool "$Jdk\bin\jar.exe" @('cf',"$b\code.jar",'-C',"$b\app",'.')
    Invoke-BuildTool "$bt\d8.bat" @('--release','--min-api','10','--lib',$api,'--classpath',$stubs,'--output',"$b\dex","$b\code.jar")
    Invoke-BuildTool "$bt\aapt.exe" @('package','-f','-M','AndroidManifest.xml','-S','res','-I',$api,'-F',"$b\bundle.apk","$b\dex")
    Invoke-BuildTool "$bt\zipalign.exe" @('-f','4',"$b\bundle.apk","$b\aligned.apk")
    if(!(Test-Path -LiteralPath $SigningDir)){New-Item -ItemType Directory -Path $SigningDir | Out-Null}
    $dir=(Resolve-Path -LiteralPath $SigningDir).ProviderPath
    $store=Join-Path $dir 'app.p12'
    $pass=Join-Path $dir 'pass.txt'
    if(!(Test-Path $store)){
        $env:FLASHCATCH_PASS=[Guid]::NewGuid().ToString('N')
        [IO.File]::WriteAllText($pass,$env:FLASHCATCH_PASS)
        Invoke-BuildTool "$Jdk\bin\keytool.exe" @('-genkeypair','-keystore',$store,'-storetype','PKCS12','-storepass:env','FLASHCATCH_PASS','-alias','flashcatch','-keyalg','RSA','-keysize','2048','-validity','10000','-dname','CN=FlashCatch Local')
    }
    $out='build\FlashCatch-0.3.1.apk'
    Invoke-BuildTool "$bt\apksigner.bat" @('sign','--ks',$store,'--ks-pass',("file:"+$pass),'--min-sdk-version','10','--v1-signing-enabled','true','--v2-signing-enabled','true','--v3-signing-enabled','false','--v4-signing-enabled','false','--out',$out,"$b\aligned.apk")
    Invoke-BuildTool "$bt\apksigner.bat" @('verify','--min-sdk-version','10','--verbose',$out)
    Invoke-BuildTool "$bt\zipalign.exe" @('-c','4',$out)
    Write-Output "APK: $out  Test renders: $b"
}finally{ $env:FLASHCATCH_PASS=$null; Pop-Location }



