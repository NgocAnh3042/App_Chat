$ErrorActionPreference = 'Stop'

$RepoRoot = Split-Path -Parent $PSScriptRoot
Set-Location $RepoRoot

function Resolve-JPackage {
    $cmd = Get-Command 'jpackage' -ErrorAction SilentlyContinue
    if ($cmd) {
        return $cmd.Source
    }
    if ($env:JAVA_HOME) {
        $candidate = Join-Path $env:JAVA_HOME 'bin\jpackage.exe'
        if (Test-Path $candidate) {
            return $candidate
        }
    }
    throw 'Khong tim thay jpackage.exe trong PATH hoac JAVA_HOME. Can JDK 21 co jpackage.'
}

$jpackage = Resolve-JPackage
Write-Host "Using jpackage: $jpackage"

$DistDir = Join-Path $RepoRoot 'dist'
$InputDir = Join-Path $DistDir '_input'
$FxModsDir = Join-Path $InputDir 'fxmods'
$AppStageDir = Join-Path $DistDir '_app'
$AppFinalDir = Join-Path $DistDir 'WaveTalk-Client'
$ZipPath = Join-Path $DistDir 'WaveTalk-Client.zip'

if (Test-Path $DistDir) {
    Remove-Item -Path $DistDir -Recurse -Force
}
New-Item -ItemType Directory -Force -Path $FxModsDir, $AppStageDir | Out-Null

Write-Host 'Building Maven modules (clean package -DskipTests)...'
& "$RepoRoot\mvnw.cmd" clean package -DskipTests -B
if ($LASTEXITCODE -ne 0) {
    throw "Maven package that bai voi exit code $LASTEXITCODE"
}

$ClientTarget = Join-Path $RepoRoot 'client\target'
$ClientJar = Join-Path $ClientTarget 'client-1.0-SNAPSHOT.jar'
$LibsDir = Join-Path $ClientTarget 'libs'

if (-not (Test-Path $ClientJar)) {
    throw "Khong tim thay $ClientJar"
}
if (-not (Test-Path $LibsDir)) {
    throw "Khong tim thay $LibsDir"
}

$libFiles = Get-ChildItem -Path $LibsDir -File
$forbiddenPattern = '^(server|mysql|jakarta\.mail|jakarta\.activation|protobuf)'
foreach ($f in $libFiles) {
    if ($f.Name -match $forbiddenPattern) {
        throw "Phat hien jar cam trong client/target/libs: $($f.Name)"
    }
}

Copy-Item -Path $ClientJar -Destination $InputDir

$commonJars = @($libFiles | Where-Object { $_.Name -match '^common-.*\.jar$' })
$faJars = @($libFiles | Where-Object { $_.Name -match '^fontawesomefx-.*\.jar$' })
$fxWinJars = @($libFiles | Where-Object { $_.Name -match '^javafx-.*-win\.jar$' })

if ($commonJars.Count -ne 1 -or $faJars.Count -ne 1 -or $fxWinJars.Count -lt 4) {
    throw 'Thieu jar phu thuoc bat buoc trong client/target/libs.'
}

foreach ($j in ($commonJars + $faJars)) {
    Copy-Item -Path $j.FullName -Destination $InputDir
}
foreach ($j in $fxWinJars) {
    Copy-Item -Path $j.FullName -Destination $FxModsDir
}

Write-Host 'Running jpackage (--type app-image)...'
& $jpackage `
    --type app-image `
    --name WaveTalk `
    --app-version 1.0.0 `
    --input $InputDir `
    --main-jar client-1.0-SNAPSHOT.jar `
    --main-class com.example.social_network_application.Login.Application.Main_Application `
    --add-modules 'java.base,java.desktop,java.logging,java.rmi,java.scripting,java.xml,jdk.unsupported,jdk.charsets' `
    --java-options '--module-path' `
    --java-options '$APPDIR/fxmods' `
    --java-options '--add-modules' `
    --java-options 'javafx.controls,javafx.fxml' `
    --dest $AppStageDir

if ($LASTEXITCODE -ne 0) {
    throw "jpackage that bai voi exit code $LASTEXITCODE"
}

$GeneratedDir = Join-Path $AppStageDir 'WaveTalk'
if (-not (Test-Path $GeneratedDir)) {
    throw "Khong tim thay thu muc jpackage dau ra: $GeneratedDir"
}

Move-Item -Path $GeneratedDir -Destination $AppFinalDir

Copy-Item -Path (Join-Path $RepoRoot 'client.properties.example') -Destination $AppFinalDir
Copy-Item -Path (Join-Path $PSScriptRoot 'HUONG_DAN.txt') -Destination $AppFinalDir

Remove-Item -Path $InputDir -Recurse -Force
Remove-Item -Path $AppStageDir -Recurse -Force

$allPackaged = Get-ChildItem -Path $AppFinalDir -Recurse -Force
foreach ($item in $allPackaged) {
    $rel = $item.FullName.Substring($AppFinalDir.Length).TrimStart('\', '/') -replace '\\', '/'
    if ($rel -match '(^|/)(client\.properties$|server\.properties$|uploads(/|$))' -or
        $rel -match '(^|/)[^/]*(server-|mysql|jakarta\.mail)[^/]*\.jar$') {
        throw "Phat hien file cam trong goi phat hanh: $rel"
    }
}

Write-Host 'Creating WaveTalk-Client.zip...'
Compress-Archive -Path $AppFinalDir -DestinationPath $ZipPath -Force

$dirBytes = (Get-ChildItem -Path $AppFinalDir -Recurse -File | Measure-Object -Property Length -Sum).Sum
$zipBytes = (Get-Item $ZipPath).Length

Write-Host ''
Write-Host '=== NOI DUNG THU MUC app/ ==='
Get-ChildItem -Path (Join-Path $AppFinalDir 'app') -Recurse -File | ForEach-Object {
    $_.FullName.Substring($AppFinalDir.Length).TrimStart('\')
}
Write-Host ''
Write-Host ("WaveTalk-Client folder size: {0:N2} MB ({1:N0} bytes)" -f ($dirBytes / 1MB), $dirBytes)
Write-Host ("WaveTalk-Client.zip size:    {0:N2} MB ({1:N0} bytes)" -f ($zipBytes / 1MB), $zipBytes)
