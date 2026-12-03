# Cree les fichiers .env locaux a partir des modeles .env.example.
# Usage depuis la racine du projet : .\scripts\create-env.ps1

$ErrorActionPreference = "Stop"
$root = Split-Path -Parent $PSScriptRoot
$services = @(
    "simulation-service",
    "user-service",
    "farm-service",
    "water-service",
    "solar-service",
    "weather-service",
    "notification-service",
    "irrigation-service",
    "dashboard-service",
    "api-gateway"
)
$utf8NoBom = New-Object System.Text.UTF8Encoding($false)

function New-RandomSecret {
    param([int]$ByteCount = 32)
    $bytes = New-Object byte[] $ByteCount
    $rng = [System.Security.Cryptography.RandomNumberGenerator]::Create()
    try { $rng.GetBytes($bytes) } finally { $rng.Dispose() }
    return [Convert]::ToBase64String($bytes).TrimEnd('=').Replace('+', '-').Replace('/', '_')
}

function Get-EnvValue {
    param([string]$Content, [string]$Name)
    $match = [regex]::Match($Content, "(?m)^$([regex]::Escape($Name))=(.*)$")
    if ($match.Success) { return $match.Groups[1].Value.Trim() }
    return $null
}

function Set-EnvValue {
    param([string]$Content, [string]$Name, [string]$Value)
    $pattern = "(?m)^$([regex]::Escape($Name))=.*$"
    if ([regex]::IsMatch($Content, $pattern)) {
        return [regex]::Replace($Content, $pattern, [System.Text.RegularExpressions.MatchEvaluator]{ param($m) "$Name=$Value" })
    }
    return $Content.TrimEnd("`r", "`n") + "`r`n$Name=$Value`r`n"
}

function Test-Placeholder {
    param([string]$Name, [string]$Value)
    if ([string]::IsNullOrWhiteSpace($Value)) { return $true }
    if ($Name -eq "JWT_SECRET") { return $Value -match '(?i)change-me|meme-secret' }
    if ($Name -eq "DB_PASSWORD") { return $Value -match '(?i)change-me|choisissez' }
    if ($Name -eq "RABBITMQ_PASSWORD") { return $Value -match '^(?i:change-me|guest)$' }
    return $false
}

# Demander la cle avant de modifier les fichiers. Read-Host masque la saisie.
$weatherPath = Join-Path $root "weather-service\.env"
$weatherKey = $null
if (Test-Path $weatherPath) {
    $weatherKey = Get-EnvValue (Get-Content -Raw $weatherPath) "WEATHER_API_KEY"
}
if ([string]::IsNullOrWhiteSpace($weatherKey)) {
    Write-Host "Collez votre cle WeatherAPI (la saisie restera masquee), puis appuyez sur Entree."
    $secureKey = Read-Host "Cle WeatherAPI" -AsSecureString
    $bstr = [IntPtr]::Zero
    try {
        $bstr = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($secureKey)
        $weatherKey = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr)
    } finally {
        if ($bstr -ne [IntPtr]::Zero) { [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr) }
        if ($secureKey) { $secureKey.Dispose() }
    }
    if ([string]::IsNullOrWhiteSpace($weatherKey)) { throw "La cle WeatherAPI est obligatoire pour demarrer weather-service." }
}

# Reprendre un secret JWT deja configure si possible, sinon en generer un unique.
$knownJwt = @()
foreach ($service in $services) {
    $path = Join-Path $root "$service\.env"
    if (Test-Path $path) {
        $value = Get-EnvValue (Get-Content -Raw $path) "JWT_SECRET"
        if ($value -and -not (Test-Placeholder "JWT_SECRET" $value)) { $knownJwt += $value }
    }
}
$distinctJwt = @($knownJwt | Select-Object -Unique)
if ($distinctJwt.Count -gt 1) {
    throw "Les .env existants contiennent plusieurs JWT_SECRET differents. Harmonisez-les avant de relancer ce script. Aucun fichier n'a encore ete modifie."
}
$jwtSecret = if ($distinctJwt.Count -eq 1) { $distinctJwt[0] } else { New-RandomSecret 48 }

# Le mot de passe RabbitMQ du simulateur est partage par les services connectes.
$simPath = Join-Path $root "simulation-service\.env"
$simContent = if (Test-Path $simPath) { Get-Content -Raw $simPath } else { Get-Content -Raw (Join-Path $root "simulation-service\.env.example") }
$rabbitPassword = Get-EnvValue $simContent "RABBITMQ_PASSWORD"
if (Test-Placeholder "RABBITMQ_PASSWORD" $rabbitPassword) { $rabbitPassword = New-RandomSecret 32 }

$created = @()
foreach ($service in $services) {
    $directory = Join-Path $root $service
    $examplePath = Join-Path $directory ".env.example"
    $envPath = Join-Path $directory ".env"
    if (-not (Test-Path $examplePath)) { throw "Modele manquant : $examplePath" }

    if (Test-Path $envPath) {
        $content = Get-Content -Raw $envPath
    } else {
        $content = Get-Content -Raw $examplePath
        $created += $service
    }

    if ([regex]::IsMatch($content, '(?m)^JWT_SECRET=')) {
        $content = Set-EnvValue $content "JWT_SECRET" $jwtSecret
    }
    if ([regex]::IsMatch($content, '(?m)^DB_PASSWORD=')) {
        $dbPassword = Get-EnvValue $content "DB_PASSWORD"
        if (Test-Placeholder "DB_PASSWORD" $dbPassword) {
            $content = Set-EnvValue $content "DB_PASSWORD" (New-RandomSecret 32)
        }
    }

    $composePath = Join-Path $directory "docker-compose.yml"
    $usesRabbit = (Test-Path $composePath) -and ((Get-Content -Raw $composePath) -match '\$\{RABBITMQ_(USER|PASSWORD)')
    if ($usesRabbit -or [regex]::IsMatch($content, '(?m)^RABBITMQ_USER=')) {
        $content = Set-EnvValue $content "RABBITMQ_USER" "aquasol"
    }
    if ($usesRabbit -or [regex]::IsMatch($content, '(?m)^RABBITMQ_PASSWORD=')) {
        $content = Set-EnvValue $content "RABBITMQ_PASSWORD" $rabbitPassword
    }
    if ($service -eq "weather-service") {
        $content = Set-EnvValue $content "WEATHER_API_KEY" $weatherKey
    }

    [System.IO.File]::WriteAllText($envPath, $content, $utf8NoBom)
}

$weatherKey = $null
if ($created.Count -gt 0) {
    Write-Host (".env cree : " + ($created -join ", ")) -ForegroundColor Green
} else {
    Write-Host "Tous les fichiers .env existaient deja ; les secrets communs ont ete harmonises." -ForegroundColor Green
}
Write-Host "Configuration prete. Les fichiers .env sont locaux et ne doivent pas etre partages ni commites."
