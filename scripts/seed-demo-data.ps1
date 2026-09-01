#Requires -Version 5.1
<#
.SYNOPSIS
  Crea usuarios demo (admin + user1..user3) y actividades de ejemplo en CABA.

.DESCRIPTION
  Usa la API HTTP (signup/login + POST /api/activities).
  El rol ADMIN se asigna con mongosh contra MongoDB (no hay endpoint público).

.PARAMETER BaseUrl
  URL base de la API (default: http://localhost:8080).

.PARAMETER Password
  Contraseña compartida para los cuatro usuarios demo.

.PARAMETER MongoUri
  URI de MongoDB para promover admin (default: mongodb://localhost:27017/plancast).

.PARAMETER SkipMongo
  No intenta promover admin vía MongoDB (útil con persistencia en memoria).

.EXAMPLE
  .\scripts\seed-demo-data.ps1

.EXAMPLE
  .\scripts\seed-demo-data.ps1 -BaseUrl http://localhost:8080 -Password password123
#>
param(
  [string] $BaseUrl = "http://localhost:8080",
  [string] $Password = "password123",
  [string] $MongoUri = "mongodb://localhost:27017/plancast",
  [switch] $SkipMongo
)

$ErrorActionPreference = "Stop"

function Write-Step([string] $Message) {
  Write-Host "==> $Message" -ForegroundColor Cyan
}

function Invoke-Api {
  param(
    [ValidateSet("GET", "POST", "PUT", "PATCH", "DELETE")]
    [string] $Method,
    [string] $Path,
    [object] $Body = $null,
    [string] $Token = $null
  )

  $headers = @{ Accept = "application/json" }
  if ($Token) {
    $headers.Authorization = "Bearer $Token"
  }

  $uri = "$BaseUrl$Path"
  try {
    if ($null -ne $Body) {
      return Invoke-RestMethod -Method $Method -Uri $uri -Headers $headers -ContentType "application/json" -Body ($Body | ConvertTo-Json -Depth 10)
    }
    return Invoke-RestMethod -Method $Method -Uri $uri -Headers $headers
  }
  catch {
    if ($_.Exception.Response) {
      $reader = New-Object System.IO.StreamReader($_.Exception.Response.GetResponseStream())
      $detail = $reader.ReadToEnd()
      throw "HTTP $($_.Exception.Response.StatusCode.value__) $Path - $detail"
    }
    throw
  }
}

function Get-OrCreateUser {
  param(
    [string] $Email,
    [string] $Label
  )

  Write-Step "Usuario $Label ($Email)"
  try {
    $auth = Invoke-Api -Method POST -Path "/api/auth/signup" -Body @{
      email    = $Email
      password = $Password
    }
    Write-Host "  Registrado (username: $($auth.user.username))"
    return $auth
  }
  catch {
    $statusCode = $null
    if ($_.Exception.Response) {
      $statusCode = [int]$_.Exception.Response.StatusCode
    }
    if ($statusCode -eq 409 -or $_.Exception.Message -match '409|USER_ALREADY_EXISTS') {
      Write-Host "  Ya existia - login"
      $auth = Invoke-Api -Method POST -Path "/api/auth/login" -Body @{
        email    = $Email
        password = $Password
      }
      return $auth
    }
    throw
  }
}

function New-Activity {
  param(
    [string] $Token,
    [hashtable] $Payload
  )

  $created = Invoke-Api -Method POST -Path "/api/activities" -Body $Payload -Token $Token
  Write-Host "  Actividad: $($created.title) [$($created.externalId)]"
}

function Promote-Admin {
  param([string] $AdminEmail)

  if ($SkipMongo) {
    Write-Host "  SkipMongo: admin queda con rol USER (sin panel admin)." -ForegroundColor Yellow
    return
  }

  $mongosh = Get-Command mongosh -ErrorAction SilentlyContinue
  if (-not $mongosh) {
    Write-Host "  mongosh no encontrado: admin queda con rol USER. Instala MongoDB Shell o usa -SkipMongo." -ForegroundColor Yellow
    return
  }

  $js = "db.users.updateOne({ email: '$AdminEmail' }, { `$set: { role: 'ADMIN' } })"
  & mongosh $MongoUri --quiet --eval $js | Out-Null
  if ($LASTEXITCODE -ne 0) {
    Write-Host "  No se pudo promover admin en MongoDB (API en memoria sin Mongo?)." -ForegroundColor Yellow
    return
  }
  Write-Host "  Rol ADMIN asignado en MongoDB."
}

# Fechas futuras (UTC) - se recalculan en cada ejecucion
$dayOffsets = @(7, 10, 14, 18, 21, 24, 28, 32, 35, 40)
$scheduleIndex = 0
function Next-ScheduleUtc {
  $script:scheduleIndex++
  $days = $dayOffsets[($script:scheduleIndex - 1) % $dayOffsets.Count]
  $hour = 8 + (($script:scheduleIndex * 3) % 12)
  return (Get-Date).ToUniversalTime().Date.AddDays($days).AddHours($hour).ToString("yyyy-MM-ddTHH:mm:ssZ")
}

function Base-ActivityPayload {
  param(
    [string] $Title,
    [string] $Description,
    [string] $ActivityType,
    [string] $LocationName,
    [double] $Latitude,
    [double] $Longitude,
    [int] $MinParticipants = 2,
    [int] $MaxParticipants = 12
  )

  return @{
    title                   = $Title
    description             = $Description
    activityType            = $ActivityType
    locationName            = $LocationName
    latitude                = $Latitude
    longitude               = $Longitude
    scheduledAt             = (Next-ScheduleUtc)
    minParticipants         = $MinParticipants
    maxParticipants         = $MaxParticipants
    warningAnticipation     = "PT24H"
    joinClosesHoursBefore   = 24
    leaveClosesHoursBefore  = 12
    votingClosesHoursBefore = 12
    requiredQuorum          = $MinParticipants
    maxRainProbability      = 40
    minTemperature          = 8
    maxTemperature          = 32
    maxWindSpeed            = 35
    maxDaysAfter            = 7
    allowedFrom             = "09:00:00"
    allowedTo               = "20:00:00"
  }
}

Write-Host ""
Write-Host "PlanCast - seed demo (API: $BaseUrl)" -ForegroundColor Green
Write-Host ""

$users = @(
  @{ Email = "admin@plancast.demo"; Label = "admin" }
  @{ Email = "user1@plancast.demo"; Label = "user1" }
  @{ Email = "user2@plancast.demo"; Label = "user2" }
  @{ Email = "user3@plancast.demo"; Label = "user3" }
)

$tokens = @{}
foreach ($u in $users) {
  $auth = Get-OrCreateUser -Email $u.Email -Label $u.Label
  $tokens[$u.Label] = $auth.token
}

Write-Step "Promover admin@plancast.demo a ADMIN"
Promote-Admin -AdminEmail "admin@plancast.demo"

Write-Step "Actividades de admin"
@(
  (Base-ActivityPayload -Title "Yoga techado en Usina del Arte" -Description "Clase de yoga para principiantes." -ActivityType "TECHADA" -LocationName "Usina del Arte, La Boca" -Latitude -34.6380 -Longitude -58.3645)
  (Base-ActivityPayload -Title "Caminata mixta por Puerto Madero" -Description "Paseo con tramo cubierto si llueve." -ActivityType "MIXTA" -LocationName "Puerto Madero, CABA" -Latitude -34.6118 -Longitude -58.3619)
) | ForEach-Object { New-Activity -Token $tokens.admin -Payload $_ }

Write-Step "Actividades de user1"
@(
  (Base-ActivityPayload -Title "Running matutino en Palermo" -Description "Ritmo moderado por los lagos." -ActivityType "AIRE_LIBRE" -LocationName "Palermo, CABA" -Latitude -34.5711 -Longitude -58.4233)
  (Base-ActivityPayload -Title "Picnic en Parque Centenario" -Description "Trae tu mantita y algo para compartir." -ActivityType "AIRE_LIBRE" -LocationName "Parque Centenario, Caballito" -Latitude -34.6060 -Longitude -58.4370)
) | ForEach-Object { New-Activity -Token $tokens.user1 -Payload $_ }

Write-Step "Actividades de user2"
@(
  (Base-ActivityPayload -Title "Meetup tech en Microcentro" -Description "Charla corta y networking." -ActivityType "TECHADA" -LocationName "Microcentro, CABA" -Latitude -34.6037 -Longitude -58.3816)
  (Base-ActivityPayload -Title "Fotografia al atardecer en Recoleta" -Description "Salida grupal de fotografia urbana." -ActivityType "AIRE_LIBRE" -LocationName "Recoleta, CABA" -Latitude -34.5875 -Longitude -58.3932)
) | ForEach-Object { New-Activity -Token $tokens.user2 -Payload $_ }

Write-Step "Actividades de user3"
@(
  (Base-ActivityPayload -Title "Feria y mate en San Telmo" -Description "Recorrido por la feria de antiguedades." -ActivityType "MIXTA" -LocationName "San Telmo, CABA" -Latitude -34.6205 -Longitude -58.3716)
  (Base-ActivityPayload -Title "Bicicleta en Barrancas de Belgrano" -Description "Pedaleada suave por senderos." -ActivityType "AIRE_LIBRE" -LocationName "Belgrano, CABA" -Latitude -34.5632 -Longitude -58.4567)
) | ForEach-Object { New-Activity -Token $tokens.user3 -Payload $_ }

Write-Host ""
Write-Host "Listo." -ForegroundColor Green
Write-Host ""
Write-Host "Credenciales (misma password para todos):"
foreach ($u in $users) {
  Write-Host "  $($u.Label.PadRight(6))  $($u.Email)  /  $Password"
}
Write-Host ""
Write-Host "Notas:"
Write-Host "  - Usernames derivados del email: admin, user1, user2, user3"
Write-Host "  - Panel admin: requiere MongoDB + promocion ADMIN (docker compose up en spring-boot-app)"
Write-Host "  - Re-ejecutar el script crea actividades adicionales (no es idempotente en actividades)"
Write-Host ""
