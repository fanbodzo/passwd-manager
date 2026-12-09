# Buduje dist\PasswdManager\PasswdManager.exe:
#   frontend (vite) -> api-gateway/static, 4 serwisy + launcher (maven), jpackage z wlasnym JRE.
# Wymaga: JDK 21+ (z jpackage) i Node.js. Docker potrzebny dopiero przy uruchamianiu.
# Uzycie:  powershell -ExecutionPolicy Bypass -File build-exe.ps1
$ErrorActionPreference = 'Stop'
$root = $PSScriptRoot

if (Get-Process PasswdManager -ErrorAction SilentlyContinue) {
    throw 'PasswdManager.exe jest uruchomiony - zamknij jego okno i odpal build jeszcze raz.'
}
$services = 'api-gateway', 'user-service', 'mail-service', 'vault-service'

function Step($text) { Write-Host "`n==> $text" -ForegroundColor Green }
function Check($what) { if ($LASTEXITCODE -ne 0) { throw "$what nie powiodl sie (kod $LASTEXITCODE)" } }

Step 'Frontend: npm ci + vite build (wynik laduje w api-gateway/src/main/resources/static)'
Push-Location "$root\frontend"
try {
    npm ci --no-audit --no-fund; Check 'npm ci'
    npm run build; Check 'npm run build'
} finally {
    Pop-Location
}

Step 'Backend: mvnw package'
# wrapper z user-service (kazdy modul ma swoj), -f buduje caly projekt z glownego pom.xml
& "$root\user-service\mvnw.cmd" -q -DskipTests -f "$root\pom.xml" package; Check 'mvnw package'

Step 'Pakowanie: jpackage'
if ($env:JAVA_HOME -and (Test-Path "$env:JAVA_HOME\bin\jpackage.exe")) {
    $jpackage = "$env:JAVA_HOME\bin\jpackage.exe"
} else {
    $jpackage = (Get-Command jpackage).Source
}
$java = Join-Path (Split-Path $jpackage) 'java.exe'

$stage = "$root\target\jpackage"
if (Test-Path $stage) { Remove-Item -Recurse -Force $stage }
New-Item -ItemType Directory -Force "$stage\input", "$stage\services", "$stage\docker" | Out-Null
Copy-Item "$root\launcher\target\launcher.jar" "$stage\input\"
foreach ($s in $services) { Copy-Item "$root\$s\target\$s-0.0.1-SNAPSHOT.jar" "$stage\services\$s.jar" }
Copy-Item "$root\docker-compose.yml", "$root\init-db.sql" "$stage\docker\"
& $java -cp "$stage\input\launcher.jar" com.fanbo.launcher.LauncherApp --export-icon "$stage\passwd.ico"; Check 'eksport ikony'

# bez --strip-native-commands, bo launcher odpala serwisy przez bin\javaw.exe z dolaczonego JRE
& $jpackage --type app-image --name PasswdManager --app-version 1.0.0 --vendor 'Filip Majewski' `
    --input "$stage\input" --main-jar launcher.jar --main-class com.fanbo.launcher.LauncherApp `
    --app-content "$stage\services,$stage\docker" --icon "$stage\passwd.ico" `
    --jlink-options '--strip-debug --no-man-pages --no-header-files' `
    --dest "$stage\out"
Check 'jpackage'

# podmieniamy zawartosc, a nie caly folder - otwarte okno Eksploratora w dist\PasswdManager nie blokuje builda
$final = "$root\dist\PasswdManager"
if (Test-Path $final) {
    Get-ChildItem $final -Force | Remove-Item -Recurse -Force
} else {
    New-Item -ItemType Directory -Force $final | Out-Null
}
Get-ChildItem "$stage\out\PasswdManager" -Force | Move-Item -Destination $final

Step "Gotowe: $final\PasswdManager.exe"
