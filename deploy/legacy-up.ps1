# Primera vez: levanta el contenedor y el proceso que completa el login de Google.
# La sesión queda en deploy/legacy-weather-session, no en %AppData%.
# Uso (desde este directorio):
#   powershell -File .\legacy-up.ps1
#   powershell -File .\legacy-up.ps1 -ComposeFile compose.legacy.restart.yml

param(
    [string]$ComposeFile = "compose.legacy.yml"
)

$ErrorActionPreference = "Stop"
Set-Location $PSScriptRoot

docker compose -f $ComposeFile up -d --build
if ($LASTEXITCODE -ne 0) {
    throw "docker compose up falló"
}

python .\legacy-oauth-relay.py $ComposeFile
if ($LASTEXITCODE -ne 0) {
    throw "el reenvío del login falló"
}
