$ErrorActionPreference = "Stop"
$root = Split-Path $PSScriptRoot -Parent
Push-Location $root
try {
    & mvn -q -DskipTests compile dependency:copy-dependencies "-DoutputDirectory=build/dependency"
    if ($LASTEXITCODE -ne 0) { throw "Build failed. Check Java 17+ and Maven are installed." }
    $env:SMARTSPEND_ROOT = $root
    $data = if ($env:SMARTSPEND_DATA_DIR) { $env:SMARTSPEND_DATA_DIR } else { Join-Path $root ".runtime" }
    New-Item -ItemType Directory -Path $data -Force | Out-Null
    Set-Location $data
    & java -cp "$root/build/classes;$root/build/dependency/*" hackathon.web.WebServer
} finally {
    Pop-Location
}
